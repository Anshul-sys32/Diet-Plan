package com.anshul.dietplan.data.panchang

import com.anshul.dietplan.data.local.PanchangCacheEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reads the public FreeHoroscopeAPI daily Panchang endpoint.
 * Successful results are returned as Room-ready records; persistence is handled by the DAO.
 */
class OnlinePanchangRepository {
    suspend fun fetch(
        date: LocalDate,
        locationKey: String,
        locationName: String,
        latitude: Double,
        longitude: Double
    ): PanchangCacheEntity = withContext(Dispatchers.IO) {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0) {
            "Invalid location coordinates"
        }
        val url = URL(
            "https://freehoroscopeapi.com/api/v1/panchang" +
                "?lat=${latitude.toString()}&lng=${longitude.toString()}" +
                "&date=${URLEncoder.encode(date.toString(), "UTF-8")}"
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Diet-Plan-Android/1.1")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            check(status in 200..299) { "Panchang service returned HTTP $status" }
            val json = JSONObject(body)
            check(json.optString("date") == date.toString()) { "Panchang date did not match the request" }

            val tithi = json.getJSONObject("tithi").getJSONObject("at_start")
            val tithiNumber = tithi.getInt("number")
            val tithiName = tithi.getString("name")
            val paksha = tithi.getString("paksha")
            val nakshatra = json.getJSONObject("nakshatra")
                .getJSONObject("at_start").getString("name")
            val yoga = json.getJSONObject("yoga").getJSONObject("at_start").getString("name")
            val karana = json.getJSONObject("karana").getJSONObject("at_start").getString("name")
            val sunrise = json.getJSONObject("window").optString("start")

            PanchangCacheEntity(
                date = date.toString(),
                locationKey = locationKey,
                locationName = locationName,
                latitude = latitude,
                longitude = longitude,
                tithiNumber = tithiNumber,
                tithiName = tithiName,
                paksha = paksha,
                nakshatraName = nakshatra,
                yogaName = yoga,
                karanaName = karana,
                sunrise = sunrise,
                fetchedAt = System.currentTimeMillis()
            ).also { it.toPanchangDayInfo() }
        } finally {
            connection.disconnect()
        }
    }
}

fun PanchangCacheEntity.toPanchangDayInfo(): PanchangDayInfo {
    val parsedDate = LocalDate.parse(date)
    val half = Paksha.valueOf(paksha.trim().uppercase(Locale.ROOT))
    // The service may number each fortnight 1–15; the app uses 1–30 throughout.
    val number = if (half == Paksha.KRISHNA && tithiNumber <= 15) tithiNumber + 15 else tithiNumber
    require(number in 1..30) { "Unknown tithi $tithiNumber" }
    val label = "${half.name.lowercase().replaceFirstChar { it.uppercase() }} $tithiName"
    return PanchangDayInfo(
        date = parsedDate,
        dayOfWeek = parsedDate.dayOfWeek,
        tithiNumber = number,
        paksha = half,
        tithiName = label,
        isEkadashi = number == 11 || number == 26,
        isPradosh = number == 13 || number == 28,
        isPurnima = number == 15,
        isAmavasya = number == 30,
        nakshatraName = nakshatraName,
        yogaName = yogaName,
        karanaName = karanaName,
        sunriseLocalTime = runCatching {
            OffsetDateTime.parse(sunrise).format(DateTimeFormatter.ofPattern("hh:mm a"))
        }.getOrNull()
    )
}
