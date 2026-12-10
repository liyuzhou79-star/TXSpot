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

    // ---- GPS request records (v1.0.35) ----

    @Test
    fun gpsRecordRoundTrip() {
        val records = listOf(
            GpsRequestRecord("com.maps", "Maps", 1000L, GPS_MOCKED),
            GpsRequestRecord("com.chat", null, 2000L, GPS_REAL),
            GpsRequestRecord("com.web", "Browser", 3000L, GPS_UNKNOWN)
        )
        assertEquals(records, decodeGpsRequestRecords(encodeGpsRequestRecords(records)))
    }

    @Test
    fun gpsRecordBadJsonIsEmpty() {
        assertTrue(decodeGpsRequestRecords("not json").isEmpty())
        assertTrue(decodeGpsRequestRecords("").isEmpty())
    }

    @Test
    fun gpsRecordMissingMockedReadsUnknown() {
        val decoded = decodeGpsRequestRecords(
            """[{"package":"com.maps","label":"Maps","at":1000}]"""
        )
        assertEquals(1, decoded.size)
        assertEquals(GPS_UNKNOWN, decoded[0].mocked)
    }

    @Test
    fun mockWindowRoundTrip() {
        val windows = listOf(
            MockWindow(1000L, 2000L),
            MockWindow(3000L, 0L)
        )
        assertEquals(windows, decodeMockWindows(encodeMockWindows(windows)))
    }

    @Test
    fun mockWindowBadJsonIsEmpty() {
        assertTrue(decodeMockWindows("nope").isEmpty())
    }

    @Test
    fun openMockWindowClosesOpenOneAtLastFeed() {
        val out = openMockWindow(
            listOf(MockWindow(1000L, 0L)), 5000L, 4000L
        )
        assertEquals(2, out.size)
        assertEquals(MockWindow(1000L, 4000L), out[0])
        assertEquals(MockWindow(5000L, 0L), out[1])
    }

    @Test
    fun openMockWindowClampsCloseToWindowStart() {
        // lastFeed older than the window start (clock moved,
        // stale stamp): the close must not predate the open.
        val out = openMockWindow(
            listOf(MockWindow(3000L, 0L)), 5000L, 1000L
        )
        assertEquals(MockWindow(3000L, 3000L), out[0])
    }

    @Test
    fun openMockWindowCapsAtOneHundred() {
        val many = (1..100).map { MockWindow(it * 1000L, it * 1000L + 500L) }
        val out = openMockWindow(many, 200_000L, 199_000L)
        assertEquals(100, out.size)
        // Oldest dropped, newest kept.
        assertEquals(MockWindow(2000L, 2500L), out[0])
        assertEquals(MockWindow(200_000L, 0L), out.last())
    }

    @Test
    fun closeMockWindowClosesOpenOne() {
        val out = closeMockWindow(
            listOf(MockWindow(1000L, 2000L), MockWindow(3000L, 0L)), 9000L
        )
        assertEquals(MockWindow(1000L, 2000L), out[0])
        assertEquals(MockWindow(3000L, 9000L), out[1])
    }

    @Test
    fun closeMockWindowNoopWhenNothingOpen() {
        val windows = listOf(MockWindow(1000L, 2000L))
        assertEquals(windows, closeMockWindow(windows, 9000L))
    }

    @Test
    fun classifyInsideWindowIsMock() {
        assertEquals(
            GPS_MOCKED,
            classifyMockAccess(1500L, listOf(MockWindow(1000L, 2000L)), false, 0L, 9000L)
        )
    }

    @Test
    fun classifyWithinToleranceIsMock() {
        // 4 seconds after the window closed: inside the
        // 5-second tolerance, still attributed to mock.
        assertEquals(
            GPS_MOCKED,
            classifyMockAccess(6000L, listOf(MockWindow(1000L, 2000L)), false, 0L, 9000L)
        )
        // 6 seconds after: outside, real location.
        assertEquals(
            GPS_REAL,
            classifyMockAccess(8000L, listOf(MockWindow(1000L, 2000L)), false, 0L, 9000L)
        )
    }

    @Test
    fun classifyBetweenWindowsIsReal() {
        // Windows far apart: 10000 is outside both windows
        // even with the 5-second tolerance on each side.
        val windows = listOf(MockWindow(1000L, 2000L), MockWindow(20000L, 21000L))
        assertEquals(GPS_REAL, classifyMockAccess(10000L, windows, false, 0L, 30000L))
    }

    @Test
    fun classifyPauseGapIsReal() {
        // Pause sequence (v1.0.86 F1): the window opened
        // at 1000 is closed at the pause (5000), and a
        // fresh one opens at the resume (20000). The gap
        // is 15 seconds — wider than the two 5-second
        // tolerances put together — so an access inside
        // the pause is real location, and one after the
        // resume is mock again.
        val paused = closeMockWindow(listOf(MockWindow(1000L, 0L)), 5000L)
        assertEquals(listOf(MockWindow(1000L, 5000L)), paused)
        val resumed = openMockWindow(paused, 20000L, 4000L)
        assertEquals(
            listOf(MockWindow(1000L, 5000L), MockWindow(20000L, 0L)),
            resumed
        )
        assertEquals(GPS_REAL, classifyMockAccess(12000L, resumed, true, 4000L, 30000L))
        assertEquals(GPS_MOCKED, classifyMockAccess(25000L, resumed, true, 4000L, 30000L))
    }

    @Test
    fun classifyAfterLastWindowIsReal() {
        assertEquals(
            GPS_REAL,
            classifyMockAccess(9000L, listOf(MockWindow(1000L, 2000L)), false, 0L, 10_000L)
        )
    }

    @Test
    fun classifyBeforeFirstWindowIsUnknown() {
        // Well before the first window (outside tolerance):
        // no window to attribute it to, and no earlier
        // window exists — unknown, not a guess.
        assertEquals(
            GPS_UNKNOWN,
            classifyMockAccess(1000L, listOf(MockWindow(10000L, 11000L)), false, 0L, 20000L)
        )
    }

    @Test
    fun classifyOpenWindowWhileRunningIsMock() {
        assertEquals(
            GPS_MOCKED,
            classifyMockAccess(8000L, listOf(MockWindow(1000L, 0L)), true, 2000L, 9000L)
        )
    }

    @Test
    fun classifyOpenWindowNotRunningFoldsAtLastFeed() {
        // Mocking stopped (process died mid-feed): the open
        // window folds at the last real feed, so an access
        // after that is real location, not mock.
        assertEquals(
            GPS_REAL,
            classifyMockAccess(8000L, listOf(MockWindow(1000L, 0L)), false, 2000L, 9000L)
        )
        assertEquals(
            GPS_MOCKED,
            classifyMockAccess(1500L, listOf(MockWindow(1000L, 0L)), false, 2000L, 9000L)
        )
    }

    @Test
    fun mergeGpsSampleAddsNewPackage() {
        val merge = mergeGpsSample(
            records = emptyList(),
            entries = listOf(AppOpsEntry("com.maps", 1500L)),
            labelOf = { "Maps" },
            windows = listOf(MockWindow(1000L, 2000L)),
            mockingNow = false,
            lastFeedAtMillis = 0L,
            nowMillis = 9000L,
            lastSampled = emptyMap()
        )
        assertEquals(1, merge.records.size)
        assertEquals("com.maps", merge.records[0].packageName)
        assertEquals("Maps", merge.records[0].appLabel)
        assertEquals(1500L, merge.records[0].atMillis)
        assertEquals(GPS_MOCKED, merge.records[0].mocked)
        assertEquals(1500L, merge.lastSampled["com.maps"])
    }

    @Test
    fun mergeGpsSampleSamePackageWithinSixtySecondsUpdatesInPlace() {
        val before = listOf(
            GpsRequestRecord("com.maps", "Maps", 1500L, GPS_MOCKED)
        )
        val merge = mergeGpsSample(
            records = before,
            entries = listOf(AppOpsEntry("com.maps", 3000L)),
            labelOf = { "Maps" },
            windows = listOf(MockWindow(1000L, 2000L)),
            mockingNow = false,
            lastFeedAtMillis = 0L,
            nowMillis = 9000L,
            lastSampled = mapOf("com.maps" to 1500L)
        )
        assertEquals(1, merge.records.size)
        assertEquals(3000L, merge.records[0].atMillis)
    }

    @Test
    fun mergeGpsSampleSamePackageAfterSixtySecondsAddsRow() {
        val before = listOf(
            GpsRequestRecord("com.maps", "Maps", 1500L, GPS_MOCKED)
        )
        val merge = mergeGpsSample(
            records = before,
            entries = listOf(AppOpsEntry("com.maps", 100_000L)),
            labelOf = { "Maps" },
            windows = listOf(MockWindow(1000L, 2000L)),
            mockingNow = false,
            lastFeedAtMillis = 0L,
            nowMillis = 120_000L,
            lastSampled = mapOf("com.maps" to 1500L)
        )
        assertEquals(2, merge.records.size)
        assertEquals(100_000L, merge.records[0].atMillis)
        assertEquals(GPS_REAL, merge.records[0].mocked)
    }

    @Test
    fun mergeGpsSampleIgnoresStaleEntries() {
        val before = listOf(
            GpsRequestRecord("com.maps", "Maps", 1500L, GPS_MOCKED)
        )
        val merge = mergeGpsSample(
            records = before,
            entries = listOf(AppOpsEntry("com.maps", 1500L)),
            labelOf = { "Maps" },
            windows = emptyList(),
            mockingNow = false,
            lastFeedAtMillis = 0L,
            nowMillis = 9000L,
            lastSampled = mapOf("com.maps" to 1500L)
        )
        assertEquals(before, merge.records)
    }

    @Test
    fun mergeGpsSampleCapsAtFifty() {
        val before = (1..50).map {
            GpsRequestRecord("com.app$it", null, it * 1000L, GPS_REAL)
        }
        val merge = mergeGpsSample(
            records = before,
            entries = listOf(AppOpsEntry("com.new", 999_000L)),
            labelOf = { null },
            windows = emptyList(),
            mockingNow = false,
            lastFeedAtMillis = 0L,
            nowMillis = 1_000_000L,
            lastSampled = emptyMap()
        )
        assertEquals(50, merge.records.size)
        assertEquals("com.new", merge.records[0].packageName)
        // Label lookup failed: falls back to the package name
        // at display time, the record keeps a null label.
        assertEquals(null, merge.records[0].appLabel)
    }
}
