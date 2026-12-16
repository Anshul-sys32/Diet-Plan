package com.anshul.dietplan.data.updates

import org.json.JSONObject
import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

const val PROJECT = "https://github.com/Anshul-sys32/Diet-Plan"
private const val LATEST = "https://api.github.com/repos/Anshul-sys32/Diet-Plan/releases/latest"

data class ReleaseInfo(
    val version: String,
    val newer: Boolean,
    val notes: String,
    val apk: String?,
    val size: Long,
    val sha256: String?
)

object ReleaseCheck {
    private val stable = Regex("""v?([0-9]+)\.([0-9]+)(?:\.([0-9]+))?""")

    private fun components(value: String): List<Int> {
        val match = requireNotNull(stable.matchEntire(value))
        return match.groupValues.drop(1).map { it.ifEmpty { "0" }.toInt() }
    }

    fun parse(json: String, installed: String): ReleaseInfo {
        val release = JSONObject(json)
        require(!release.optBoolean("draft") && !release.optBoolean("prerelease"))
        val tag = release.getString("tag_name")
        val latest = components(tag)
        val current = components(installed)
        val newer = latest.indices.firstOrNull { latest[it] != current[it] }
            ?.let { latest[it] > current[it] } ?: false
        val version = tag.removePrefix("v")
        val name = "Diet-Plan-v$version.apk"
        val expected = "$PROJECT/releases/download/$tag/$name"
        val assets = release.getJSONArray("assets")
        // Never navigate to arbitrary links from the release body or API response.
        val asset = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull {
            it.optString("name") == name && it.optString("browser_download_url") == expected &&
                it.optString("state") == "uploaded" && it.optLong("size") > 0
        }
        return ReleaseInfo(
            version, newer, release.optString("body").take(4000).trim(),
            if (asset == null) null else expected,
            asset?.optLong("size") ?: 0L,
            asset?.optString("digest")?.takeIf { it.matches(Regex("sha256:[a-fA-F0-9]{64}")) }
                ?.substringAfter(':')
        )
    }

    fun fetch(installed: String): ReleaseInfo {
        val connection = URI.create(LATEST).toURL().openConnection() as HttpsURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 12_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Diet-Plan/$installed")
            val code = connection.responseCode
            if (code != 200) throw ReleaseFailure(code)
            parse(connection.inputStream.bufferedReader().use { it.readText() }, installed)
        } finally {
            connection.disconnect()
        }
    }
}

class ReleaseFailure(val code: Int) : IOException()
