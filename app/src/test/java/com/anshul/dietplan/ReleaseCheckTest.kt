package com.anshul.dietplan

import com.anshul.dietplan.data.updates.PROJECT
import com.anshul.dietplan.data.updates.ReleaseCheck
import org.junit.Assert.*
import org.junit.Test

class ReleaseCheckTest {
    private val url = "$PROJECT/releases/download/v1.10.0/Diet-Plan-v1.10.0.apk"
    private val release = """
        {"tag_name":"v1.10.0","body":"New meals","prerelease":false,"draft":false,
         "assets":[{"name":"Diet-Plan-v1.10.0.apk","state":"uploaded","size":50,
         "browser_download_url":"$url","digest":"sha256:${"a".repeat(64)}"}]}
    """.trimIndent()

    @Test fun comparesVersionNumbersInsteadOfStrings() {
        val info = ReleaseCheck.parse(release, "1.9.9")
        assertTrue(info.newer)
        assertEquals(url, info.apk)
        assertEquals("New meals", info.notes)
        assertEquals("a".repeat(64), info.sha256)
        assertFalse(ReleaseCheck.parse(release, "1.10").newer)
        assertFalse(ReleaseCheck.parse(release, "2.0.0").newer)
    }

    @Test fun onlyAcceptsExactProjectAsset() {
        for (bad in listOf("https://example.com/app.apk", "$url/other", "$url?redirect=1")) {
            assertNull(ReleaseCheck.parse(release.replace(url, bad), "1.0.0").apk)
        }
        assertNull(ReleaseCheck.parse(release.replace("uploaded", "starter"), "1.0.0").apk)
        assertNull(ReleaseCheck.parse("""{"tag_name":"v2.0.0","assets":[]}""", "1.0.0").apk)
    }

    @Test fun refusesDraftPreviewAndMalformedVersions() {
        for (invalid in listOf(
            release.replace("false", "true"),
            release.replace("v1.10.0", "v2.0.0-beta"),
            release.replace("v1.10.0", "../x")
        )) assertThrows(IllegalArgumentException::class.java) { ReleaseCheck.parse(invalid, "1.0.0") }
    }
}
