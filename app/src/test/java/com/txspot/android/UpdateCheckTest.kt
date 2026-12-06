package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {

    @Test
    fun isNewerVersion_basics() {
        assertTrue(isNewerVersion("v1.0.4", "1.0.3"))
        assertFalse(isNewerVersion("v1.0.4", "1.0.4"))
        assertFalse(isNewerVersion("v1.0.3", "1.0.4"))
        assertTrue(isNewerVersion("1.0.10", "1.0.9"))
        assertTrue(isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(isNewerVersion("v1.0", "1.0.0"))
        assertTrue(isNewerVersion("v1.0.1", "1.0"))
    }

    @Test
    fun isNewerVersion_unparsableTag_isNeverNewer() {
        assertFalse(isNewerVersion("", "1.0.3"))
        assertFalse(isNewerVersion("latest", "1.0.3"))
        assertFalse(isNewerVersion("v", "1.0.3"))
        assertFalse(isNewerVersion("v1.x.2", "1.0.3"))
    }

    @Test
    fun parseLatestRelease_readsFields() {
        val json = "{\"tag_name\":\"v1.0.4\",\"name\":\"TXSpot v1.0.4\"," +
            "\"body\":\"fixes\",\"html_url\":\"https://github.com/x/y/releases/tag/v1.0.4\"}"
        val release = parseLatestRelease(json)
        assertTrue(release != null)
        assertEquals("v1.0.4", release!!.tag)
        assertEquals("TXSpot v1.0.4", release.name)
        assertEquals("fixes", release.body)
        assertTrue(release.htmlUrl.endsWith("v1.0.4"))
    }

    @Test
    fun parseLatestRelease_missingTag_isNull() {
        assertNull(parseLatestRelease("{\"name\":\"no tag\"}"))
        assertNull(parseLatestRelease("not json"))
    }

    @Test
    fun classifyUpdateError_unknownHost_isNoNetwork() {
        assertTrue(classifyUpdateError(java.net.UnknownHostException()) is UpdateCheckFailure.NoNetwork)
    }

    @Test
    fun classifyUpdateError_connectRefused_isNoNetwork() {
        assertTrue(classifyUpdateError(java.net.ConnectException()) is UpdateCheckFailure.NoNetwork)
    }

    @Test
    fun classifyUpdateError_socketTimeout_isTimeout() {
        assertTrue(classifyUpdateError(java.net.SocketTimeoutException()) is UpdateCheckFailure.Timeout)
    }

    @Test
    fun classifyUpdateError_plainIo_isNoNetwork() {
        assertTrue(classifyUpdateError(java.io.IOException("reset")) is UpdateCheckFailure.NoNetwork)
    }

    @Test
    fun parseLatestTagFromLocation_readsTag() {
        assertEquals(
            "v1.0.8",
            parseLatestTagFromLocation(
                "https://github.com/liyuzhou79-star/TXSpot/releases/tag/v1.0.8"
            )
        )
        assertEquals(
            "v1.0.7.1",
            parseLatestTagFromLocation("/x/y/releases/tag/v1.0.7.1")
        )
        assertNull(
            parseLatestTagFromLocation(
                "https://github.com/liyuzhou79-star/TXSpot/releases"
            )
        )
        assertNull(
            parseLatestTagFromLocation(
                "https://github.com/liyuzhou79-star/TXSpot/releases/tag/"
            )
        )
        assertNull(parseLatestTagFromLocation(null))
        assertNull(parseLatestTagFromLocation(""))
    }

    @Test
    fun classifyUpdateError_rateLimited_passesThrough() {
        assertTrue(
            classifyUpdateError(UpdateCheckFailure.RateLimited())
                is UpdateCheckFailure.RateLimited
        )
    }

    @Test
    fun githubErrorMessage_rateLimit_detected() {
        val json = "{\"message\":\"API rate limit exceeded for 1.2.3.4. (But here's the good news: Authenticated requests get a higher rate limit. Check out the documentation for more details.)\",\"documentation_url\":\"https://docs.github.com\"}"
        val message = githubErrorMessage(json)
        assertTrue(message != null && message.startsWith("API rate limit exceeded"))
        assertTrue(isRateLimitMessage(message))
    }

    @Test
    fun githubErrorMessage_plainError_notRateLimit() {
        val json = "{\"message\":\"Not Found\",\"documentation_url\":\"https://docs.github.com\"}"
        assertEquals("Not Found", githubErrorMessage(json))
        assertFalse(isRateLimitMessage(githubErrorMessage(json)))
        assertNull(githubErrorMessage("not json"))
        assertFalse(isRateLimitMessage(null))
    }

    @Test
    fun encodeDecodeLatestRelease_roundTrip_keepsRateLimited() {
        // v1.0.37 F1: the update dialog survives a rotation,
        // and the dialog only renders rate-limited or not.
        val release = LatestRelease(
            tag = "v1.0.37",
            name = "1.0.37",
            body = "",
            htmlUrl = "https://github.com/liyuzhou79-star/TXSpot/releases/tag/v1.0.37",
            notesFailure = UpdateCheckFailure.RateLimited()
        )
        val decoded = decodeLatestRelease(encodeLatestRelease(release))
        assertEquals("v1.0.37", decoded?.tag)
        assertEquals("1.0.37", decoded?.name)
        assertEquals("", decoded?.body)
        assertTrue(decoded?.htmlUrl?.endsWith("/v1.0.37") == true)
        assertTrue(decoded?.notesFailure is UpdateCheckFailure.RateLimited)
    }

    @Test
    fun encodeDecodeLatestRelease_otherFailure_fallsBackToUnavailable() {
        val release = LatestRelease(
            tag = "v1.0.37",
            name = "1.0.37",
            body = "notes",
            htmlUrl = "https://example.invalid/x",
            notesFailure = UpdateCheckFailure.Timeout()
        )
        val decoded = decodeLatestRelease(encodeLatestRelease(release))
        assertEquals("notes", decoded?.body)
        assertTrue(decoded?.notesFailure is UpdateCheckFailure.BadResponse)
    }

    @Test
    fun decodeLatestRelease_broken_returnsNull() {
        assertNull(decodeLatestRelease("not json"))
        assertNull(decodeLatestRelease("{}"))
        assertNull(decodeLatestRelease("{\"name\":\"x\"}"))
    }
}
