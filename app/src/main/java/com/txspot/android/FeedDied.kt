package com.txspot.android

/**
 * The "feed died in the background" notification (v1.0.4).
 * Pure decision helpers; the notification itself is built
 * in TimerAlarm.kt, the heartbeat is written by MockService.
 */

/**
 * Whole minutes since the feed was last seen alive. 0 when
 * the heartbeat is missing or the clock went backwards —
 * the UI shows "just now" for 0.
 */
fun diedMinutesAgo(lastAliveMillis: Long, now: Long): Int {
    if (lastAliveMillis <= 0L || now <= lastAliveMillis) return 0
    return ((now - lastAliveMillis) / 60_000L).toInt()
}

/**
 * Should the home screen post the "feed died" notification
 * right now? True only when a feed record is still on disk
 * (so the feed did not stop or finish cleanly), the service
 * is not running, the UI had previously seen the feed
 * running, the heartbeat is at least 15 seconds old (so a
 * service that is merely restarting does not trigger it),
 * and this exact heartbeat has not been notified already.
 */
fun shouldNotifyFeedDied(
    recordExists: Boolean,
    serviceRunning: Boolean,
    wasRunning: Boolean,
    lastAliveMillis: Long,
    notifiedFor: Long,
    now: Long
): Boolean {
    if (!recordExists) return false
    if (serviceRunning) return false
    if (!wasRunning) return false
    if (lastAliveMillis <= 0L) return false
    if (notifiedFor == lastAliveMillis) return false
    if (now - lastAliveMillis < 15_000L) return false
    return true
}
