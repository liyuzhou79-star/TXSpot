package com.txspot.android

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
