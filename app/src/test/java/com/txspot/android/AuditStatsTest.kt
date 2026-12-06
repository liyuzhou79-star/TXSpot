package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit usage stats (v1.0.33 F3). Pure-logic tests. */
class AuditStatsTest {

    @Test
    fun screenshotRoundTrip() {
        val stats = ScreenshotStats(7, 1_700_000_000_000L)
        val back = decodeScreenshotStats(encodeScreenshotStats(stats))
        assertEquals(7, back.count)
        assertEquals(1_700_000_000_000L, back.lastAtMillis)
    }

    @Test
    fun screenshotBadJsonIsZero() {
        val back = decodeScreenshotStats("{not json")
        assertEquals(0, back.count)
        assertEquals(0L, back.lastAtMillis)
    }

    @Test
    fun recordScreenshotCountsAndStamps() {
        val one = recordScreenshot(emptyScreenshotStats(), 1000L)
        assertEquals(1, one.count)
        assertEquals(1000L, one.lastAtMillis)
        val two = recordScreenshot(one, 2000L)
        assertEquals(2, two.count)
        assertEquals(2000L, two.lastAtMillis)
    }

    @Test
    fun mockFeedRoundTrip() {
        val stats = MockFeedStats(10, 2, 3, MOCK_FAIL_PERMISSION, 5000L, 6000L)
        val back = decodeMockFeedStats(encodeMockFeedStats(stats))
        assertEquals(10, back.success)
        assertEquals(2, back.partial)
        assertEquals(3, back.failed)
        assertEquals(MOCK_FAIL_PERMISSION, back.lastFailureKind)
        assertEquals(5000L, back.lastFailureAtMillis)
        assertEquals(6000L, back.lastFeedAtMillis)
    }

    @Test
    fun mockFeedBadJsonIsZero() {
        val back = decodeMockFeedStats("garbage")
        assertEquals(0, back.success)
        assertEquals(0, back.partial)
        assertEquals(0, back.failed)
        assertEquals("", back.lastFailureKind)
        assertEquals(0L, back.lastFeedAtMillis)
    }

    @Test
    fun recordMockFeedAllOkIsSuccess() {
        val result = MockFeedResult(
            okProviders = listOf("gps", "network", "fused"),
            failedProviders = emptyMap()
        )
        val stats = recordMockFeed(emptyMockFeedStats(), result, 1000L)
        assertEquals(1, stats.success)
        assertEquals(0, stats.partial)
        assertEquals(0, stats.failed)
        assertEquals(1000L, stats.lastFeedAtMillis)
    }

    @Test
    fun recordMockFeedPartial() {
        val result = MockFeedResult(
            okProviders = listOf("gps"),
            failedProviders = mapOf("network" to "SecurityException")
        )
        val stats = recordMockFeed(emptyMockFeedStats(), result, 1000L)
        assertEquals(0, stats.success)
        assertEquals(1, stats.partial)
        assertEquals(0, stats.failed)
        assertEquals(1000L, stats.lastFeedAtMillis)
        assertEquals("", stats.lastFailureKind)
    }

    @Test
    fun recordMockFeedAllFailedIsFailure() {
        val result = MockFeedResult(
            okProviders = emptyList(),
            failedProviders = mapOf(
                "gps" to "SecurityException",
                "network" to "SecurityException"
            )
        )
        val stats = recordMockFeed(emptyMockFeedStats(), result, 2000L)
        assertEquals(0, stats.success)
        assertEquals(1, stats.failed)
        assertEquals(MOCK_FAIL_EXCEPTION, stats.lastFailureKind)
        assertEquals(2000L, stats.lastFailureAtMillis)
        assertEquals(2000L, stats.lastFeedAtMillis)
    }

    @Test
    fun recordMockFeedFailureNotSelected() {
        val stats = recordMockFeedFailure(
            emptyMockFeedStats(), MOCK_FAIL_NOT_SELECTED, 3000L
        )
        assertEquals(1, stats.failed)
        assertEquals(MOCK_FAIL_NOT_SELECTED, stats.lastFailureKind)
        assertEquals(3000L, stats.lastFailureAtMillis)
        // A watchdog failure is not a feed attempt: the
        // last-feed stamp is left alone.
        assertEquals(0L, stats.lastFeedAtMillis)
    }

    @Test
    fun recordMockFeedFailurePermission() {
        val stats = recordMockFeedFailure(
            emptyMockFeedStats(), MOCK_FAIL_PERMISSION, 4000L
        )
        assertEquals(1, stats.failed)
        assertEquals(MOCK_FAIL_PERMISSION, stats.lastFailureKind)
    }

    @Test
    fun recordMockFeedFailureUnknownKindFallsBackToException() {
        val stats = recordMockFeedFailure(
            emptyMockFeedStats(), "something_else", 5000L
        )
        assertEquals(MOCK_FAIL_EXCEPTION, stats.lastFailureKind)
    }

    @Test
    fun mockFeedTotalSumsAllOutcomes() {
        val stats = MockFeedStats(5, 2, 1, "", 0L, 9000L)
        assertEquals(8, mockFeedTotal(stats))
        assertTrue(emptyMockFeedStats().let { mockFeedTotal(it) == 0 })
    }
}
