package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject

/**
 * Audit usage stats (v1.0.33 F3). Pure logic, no Android
 * imports. Counts only — nothing here blocks or stops
 * anything, and nothing is backfilled: counting starts
 * with v1.0.33.
 *
 * Two of the three stat kinds are counted from this
 * app's own behaviour:
 *  - screenshots: the same MediaStore watch that posts
 *    the screenshot alert (TXSpotApp), counted only when
 *    the alert switch is on — see the design card for
 *    what it cannot see.
 *  - mock deliveries: every setTestProviderLocation
 *    tick, classified by which providers accepted it.
 *
 * The third kind the design card wanted — other apps'
 * GPS requests — turned out to be unreadable: the
 * AppOps record is gated by GET_APP_OPS_STATS, which a
 * normally installed app cannot hold (signature /
 * privileged / development; only adb `pm grant` or a
 * system app gets it). The audit page therefore shows
 * this app's own delivery count and latest delivery
 * time in that card instead, and says so in plain
 * words. No app names are invented.
 */

/** Mock-feed failure kinds (stored, never shown raw). */
const val MOCK_FAIL_NOT_SELECTED = "not_selected"
const val MOCK_FAIL_PERMISSION = "permission"
const val MOCK_FAIL_EXCEPTION = "exception"

/** Screenshot counts. */
data class ScreenshotStats(
    val count: Int,
    val lastAtMillis: Long
)

fun emptyScreenshotStats(): ScreenshotStats = ScreenshotStats(0, 0L)

/** One more screenshot, at [nowMillis]. */
fun recordScreenshot(stats: ScreenshotStats, nowMillis: Long): ScreenshotStats =
    stats.copy(count = stats.count + 1, lastAtMillis = nowMillis)

fun encodeScreenshotStats(stats: ScreenshotStats): String =
    JSONObject().apply {
        put("count", stats.count)
        put("last", stats.lastAtMillis)
    }.toString()

fun decodeScreenshotStats(json: String): ScreenshotStats {
    return try {
        val o = JSONObject(json)
        ScreenshotStats(
            count = o.optInt("count", 0).coerceAtLeast(0),
            lastAtMillis = o.optLong("last", 0L).coerceAtLeast(0L)
        )
    } catch (_: Exception) {
        emptyScreenshotStats()
    }
}

/**
 * One feed tick's outcome: which providers accepted
 * the point, and which threw (provider name -> the
 * exception class's simple name; no message, no stack,
 * no coordinates — the audit page must never show a
 * user's coordinates).
 */
data class MockFeedResult(
    val okProviders: List<String>,
    val failedProviders: Map<String, String>
)

/** Mock-delivery counts. */
data class MockFeedStats(
    val success: Int,
    val partial: Int,
    val failed: Int,
    val lastFailureKind: String,
    val lastFailureAtMillis: Long,
    /** Last feed attempt of any outcome, 0 = never fed. */
    val lastFeedAtMillis: Long
)

fun emptyMockFeedStats(): MockFeedStats =
    MockFeedStats(0, 0, 0, "", 0L, 0L)

/**
 * Record one feed tick. Success = every provider
 * accepted; partial = at least one accepted and at
 * least one threw; failure = every provider threw.
 * Every attempt refreshes [lastFeedAtMillis].
 */
fun recordMockFeed(
    stats: MockFeedStats,
    result: MockFeedResult,
    nowMillis: Long
): MockFeedStats {
    val base = stats.copy(lastFeedAtMillis = nowMillis)
    return when {
        result.failedProviders.isEmpty() ->
            base.copy(success = base.success + 1)
        result.okProviders.isEmpty() ->
            base.copy(
                failed = base.failed + 1,
                lastFailureKind = MOCK_FAIL_EXCEPTION,
                lastFailureAtMillis = nowMillis
            )
        else -> base.copy(partial = base.partial + 1)
    }
}

/**
 * Record one watchdog failure (v1.0.33 F3): a gate
 * closed under a running feed. Counted once, not per
 * tick, and it is not a feed attempt, so
 * [lastFeedAtMillis] is left alone.
 */
fun recordMockFeedFailure(
    stats: MockFeedStats,
    kind: String,
    nowMillis: Long
): MockFeedStats {
    val safeKind = when (kind) {
        MOCK_FAIL_NOT_SELECTED, MOCK_FAIL_PERMISSION, MOCK_FAIL_EXCEPTION -> kind
        else -> MOCK_FAIL_EXCEPTION
    }
    return stats.copy(
        failed = stats.failed + 1,
        lastFailureKind = safeKind,
        lastFailureAtMillis = nowMillis
    )
}

/** Total feed attempts of any outcome. */
fun mockFeedTotal(stats: MockFeedStats): Int =
    stats.success + stats.partial + stats.failed

fun encodeMockFeedStats(stats: MockFeedStats): String =
    JSONObject().apply {
        put("success", stats.success)
        put("partial", stats.partial)
        put("failed", stats.failed)
        put("lastKind", stats.lastFailureKind)
        put("lastAt", stats.lastFailureAtMillis)
        put("lastFeed", stats.lastFeedAtMillis)
    }.toString()

fun decodeMockFeedStats(json: String): MockFeedStats {
    return try {
        val o = JSONObject(json)
        MockFeedStats(
            success = o.optInt("success", 0).coerceAtLeast(0),
            partial = o.optInt("partial", 0).coerceAtLeast(0),
            failed = o.optInt("failed", 0).coerceAtLeast(0),
            lastFailureKind = o.optString("lastKind", ""),
            lastFailureAtMillis = o.optLong("lastAt", 0L).coerceAtLeast(0L),
            lastFeedAtMillis = o.optLong("lastFeed", 0L).coerceAtLeast(0L)
        )
    } catch (_: Exception) {
        emptyMockFeedStats()
    }
}

/**
 * One GPS request record, from a Shizuku UserService AppOps sample (v1.0.35).
 * [mocked] is one of [GPS_MOCKED], [GPS_REAL], [GPS_UNKNOWN].
 */
data class GpsRequestRecord(
    val packageName: String,
    val appLabel: String?,
    val atMillis: Long,
    val mocked: String
)

const val GPS_MOCKED = "mock"
const val GPS_REAL = "real"
const val GPS_UNKNOWN = "unknown"

fun encodeGpsRequestRecords(records: List<GpsRequestRecord>): String {
    val arr = JSONArray()
    for (r in records) {
        arr.put(
            JSONObject().apply {
                put("package", r.packageName)
                if (r.appLabel != null) put("label", r.appLabel)
                put("at", r.atMillis)
                put("mocked", r.mocked)
            }
        )
    }
    return arr.toString()
}

fun decodeGpsRequestRecords(json: String): List<GpsRequestRecord> {
    return try {
        val arr = JSONArray(json)
        val out = ArrayList<GpsRequestRecord>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pkg = o.optString("package", "")
            if (pkg.isEmpty()) continue
            val mocked = o.optString("mocked", GPS_UNKNOWN)
            out.add(
                GpsRequestRecord(
                    packageName = pkg,
                    appLabel = o.optString("label", null),
                    atMillis = o.optLong("at", 0L).coerceAtLeast(0L),
                    mocked = if (mocked == GPS_MOCKED || mocked == GPS_REAL) mocked else GPS_UNKNOWN
                )
            )
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

/** One mock window: mocking ran from [startMillis] until [endMillis] (0 = still open). */
data class MockWindow(
    val startMillis: Long,
    val endMillis: Long
)

fun encodeMockWindows(windows: List<MockWindow>): String {
    val arr = JSONArray()
    for (w in windows) {
        arr.put(
            JSONObject().apply {
                put("start", w.startMillis)
                put("end", w.endMillis)
            }
        )
    }
    return arr.toString()
}

fun decodeMockWindows(json: String): List<MockWindow> {
    return try {
        val arr = JSONArray(json)
        val out = ArrayList<MockWindow>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val start = o.optLong("start", 0L).coerceAtLeast(0L)
            if (start == 0L) continue
            out.add(
                MockWindow(
                    startMillis = start,
                    endMillis = o.optLong("end", 0L).coerceAtLeast(0L)
                )
            )
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

/** Max stored mock windows; older ones are dropped. */
const val MAX_MOCK_WINDOWS = 100

/** Max stored GPS request records; older ones are dropped. */
const val MAX_GPS_REQUEST_RECORDS = 50

/**
 * Close any still-open window at [lastFeedAtMillis] (never later than [nowMillis],
 * never earlier than the window start), then open a fresh window starting at [nowMillis].
 * Pure function; callers persist the returned list.
 */
fun openMockWindow(
    windows: List<MockWindow>,
    nowMillis: Long,
    lastFeedAtMillis: Long
): List<MockWindow> {
    val closed = windows.map { w ->
        if (w.endMillis == 0L) {
            val end = lastFeedAtMillis.coerceAtLeast(w.startMillis).coerceAtMost(nowMillis)
            w.copy(endMillis = end)
        } else {
            w
        }
    }
    val out = closed + MockWindow(startMillis = nowMillis, endMillis = 0L)
    return if (out.size > MAX_MOCK_WINDOWS) out.takeLast(MAX_MOCK_WINDOWS) else out
}

/** Close any still-open window at [nowMillis]; no-op when nothing is open. Pure function. */
fun closeMockWindow(windows: List<MockWindow>, nowMillis: Long): List<MockWindow> =
    windows.map { w ->
        if (w.endMillis == 0L) w.copy(endMillis = nowMillis) else w
    }

/** Tolerance around a mock window when attributing an access to it (v1.0.35). */
const val MOCK_WINDOW_TOLERANCE_MILLIS = 5_000L

/**
 * Decide whether an AppOps access at [atMillis] saw mock location, real location,
 * or cannot be told apart. Still-open windows count until now when mocking is
 * running, until [lastFeedAtMillis] when it is not. Pure function.
 */
fun classifyMockAccess(
    atMillis: Long,
    windows: List<MockWindow>,
    mockingNow: Boolean,
    lastFeedAtMillis: Long,
    nowMillis: Long
): String {
    if (windows.isEmpty()) return GPS_UNKNOWN
    val folded = windows.map { w ->
        if (w.endMillis == 0L) {
            val end = if (mockingNow) nowMillis else lastFeedAtMillis
                .coerceAtLeast(w.startMillis).coerceAtMost(nowMillis)
            w.copy(endMillis = end)
        } else {
            w
        }
    }
    val earliestStart = folded.minOf { it.startMillis }
    if (atMillis < earliestStart - MOCK_WINDOW_TOLERANCE_MILLIS) return GPS_UNKNOWN
    for (w in folded) {
        if (atMillis in (w.startMillis - MOCK_WINDOW_TOLERANCE_MILLIS)..
            (w.endMillis + MOCK_WINDOW_TOLERANCE_MILLIS)
        ) {
            return GPS_MOCKED
        }
    }
    return GPS_REAL
}

/** One sampled AppOps entry: a package and its most recent fine-location access. */
data class AppOpsEntry(
    val packageName: String,
    val lastAtMillis: Long
)

/** Result of merging a fresh sample into the stored GPS records. */
data class GpsSampleMerge(
    val records: List<GpsRequestRecord>,
    val lastSampled: Map<String, Long>
)

/**
 * Merge a fresh AppOps sample into [records]. An entry is only processed when its
 * time is newer than the last sample for that package; a package seen again within
 * 60 seconds only has its time refreshed (no duplicate row). New rows get their
 * mock/real verdict from the mock windows right away. Pure function.
 */
fun mergeGpsSample(
    records: List<GpsRequestRecord>,
    entries: List<AppOpsEntry>,
    labelOf: (String) -> String?,
    windows: List<MockWindow>,
    mockingNow: Boolean,
    lastFeedAtMillis: Long,
    nowMillis: Long,
    lastSampled: Map<String, Long>
): GpsSampleMerge {
    val merged = records.toMutableList()
    val sampled = lastSampled.toMutableMap()
    for (entry in entries) {
        val last = entry.lastAtMillis
        if (last <= 0L) continue
        val prev = sampled[entry.packageName] ?: 0L
        if (last <= prev) continue
        sampled[entry.packageName] = last
        val mocked = classifyMockAccess(last, windows, mockingNow, lastFeedAtMillis, nowMillis)
        val existing = merged.indexOfFirst { it.packageName == entry.packageName }
        if (existing >= 0 && nowMillis - merged[existing].atMillis < 60_000L) {
            merged[existing] = merged[existing].copy(atMillis = last, mocked = mocked)
            merged.add(0, merged.removeAt(existing))
        } else {
            merged.add(
                0,
                GpsRequestRecord(
                    packageName = entry.packageName,
                    appLabel = labelOf(entry.packageName),
                    atMillis = last,
                    mocked = mocked
                )
            )
        }
    }
    val trimmed = if (merged.size > MAX_GPS_REQUEST_RECORDS) {
        merged.take(MAX_GPS_REQUEST_RECORDS)
    } else {
        merged
    }
    return GpsSampleMerge(records = trimmed, lastSampled = sampled)
}
