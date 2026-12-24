package com.anshul.dietplan.data.panchang

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor
import kotlin.math.sin

enum class Paksha { SHUKLA, KRISHNA }

data class PanchangDayInfo(
    val date: LocalDate,
    val dayOfWeek: DayOfWeek,
    val tithiNumber: Int,      // 1 to 30
    val paksha: Paksha,
    val tithiName: String,
    val isEkadashi: Boolean,
    val isPradosh: Boolean,
    val isPurnima: Boolean,
    val isAmavasya: Boolean,
    val nakshatraName: String? = null,
    val yogaName: String? = null,
    val karanaName: String? = null,
    val sunriseLocalTime: String? = null
)

object AstronomicalTithiCalculator {

    private val TITHI_NAMES = listOf(
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
        "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami",
        "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Purnima",
        "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
        "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami",
        "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Amavasya"
    )

    /** Approximate tithi at 06:00 local time, not location-specific sunrise. */
    fun getPanchangForDate(
        date: LocalDate,
        utcOffsetHours: Double = date.atTime(6, 0).atZone(ZoneId.systemDefault())
            .offset.totalSeconds / 3600.0
    ): PanchangDayInfo {
        val jd = toJulianDay(date, localHour = 6.0, utcOffsetHours = utcOffsetHours)
        val d = jd - 2451545.0 // Days since J2000.0

        // Sun mean anomaly & ecliptic longitude
        val sunAnomaly = normalizeDegrees(357.5291 + 0.98560028 * d)
        val sunAnomalyRad = Math.toRadians(sunAnomaly)
        val sunCenter = 1.9148 * sin(sunAnomalyRad) +
                0.0200 * sin(2 * sunAnomalyRad) +
                0.0003 * sin(3 * sunAnomalyRad)
        val sunLongitude = normalizeDegrees(280.4665 + 0.98564736 * d + sunCenter)

        // Moon mean longitude & anomaly
        val moonMeanLong = normalizeDegrees(218.3165 + 13.176396 * d)
        val moonAnomaly = normalizeDegrees(134.963 + 13.064993 * d)
        val latitudeArgument = Math.toRadians(normalizeDegrees(93.272 + 13.229350 * d))
        val moonAnomalyRad = Math.toRadians(moonAnomaly)
        val elongationMeanRad = Math.toRadians(normalizeDegrees(moonMeanLong - sunLongitude))

        val moonLongitude = normalizeDegrees(
            moonMeanLong +
                6.289 * sin(moonAnomalyRad) -
                1.274 * sin(moonAnomalyRad - 2 * elongationMeanRad) +
                0.658 * sin(2 * elongationMeanRad) +
                0.214 * sin(2 * moonAnomalyRad) -
                0.186 * sin(sunAnomalyRad) -
                0.114 * sin(2 * latitudeArgument)
        )

        val phaseAngle = normalizeDegrees(moonLongitude - sunLongitude)
        val tithi = floor(phaseAngle / 12.0).toInt() + 1 // 1..30
        val paksha = if (tithi <= 15) Paksha.SHUKLA else Paksha.KRISHNA

        return PanchangDayInfo(
            date = date,
            dayOfWeek = date.dayOfWeek,
            tithiNumber = tithi,
            paksha = paksha,
            tithiName = "${paksha.name.lowercase().replaceFirstChar { it.uppercase() }} ${TITHI_NAMES[tithi - 1]}",
            isEkadashi = (tithi == 11 || tithi == 26),
            isPradosh = (tithi == 13 || tithi == 28),
            isPurnima = (tithi == 15),
            isAmavasya = (tithi == 30)
        )
    }

    private fun toJulianDay(date: LocalDate, localHour: Double, utcOffsetHours: Double): Double {
        var y = date.year
        var m = date.monthValue
        val dayFraction = date.dayOfMonth + (localHour - utcOffsetHours) / 24.0
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + (a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + dayFraction + b - 1524.5
    }

    private fun normalizeDegrees(deg: Double): Double {
        val mod = deg % 360.0
        return if (mod < 0) mod + 360.0 else mod
    }
}
