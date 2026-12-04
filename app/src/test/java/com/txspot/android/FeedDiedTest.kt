package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedDiedTest {

    @Test
    fun diedMinutesAgo_buckets() {
        assertEquals(0, diedMinutesAgo(0L, 1_000_000L))
        assertEquals(0, diedMinutesAgo(1_000_000L, 1_000_000L))
        assertEquals(0, diedMinutesAgo(1_000_000L, 1_000_030L))
        assertEquals(1, diedMinutesAgo(1_000_000L, 1_000_000L + 90_000L))
        assertEquals(12, diedMinutesAgo(1_000_000L, 1_000_000L + 12 * 60_000L + 30_000L))
    }

    @Test
    fun shouldNotifyFeedDied_onlyWhenRecordSurvivesAndServiceGone() {
        val lastAlive = 1_000_000L
        val now = lastAlive + 60_000L
        assertTrue(shouldNotifyFeedDied(true, false, true, lastAlive, -1L, now))
        // No record: stopped or finished cleanly.
        assertFalse(shouldNotifyFeedDied(false, false, true, lastAlive, -1L, now))
        // Service still running.
        assertFalse(shouldNotifyFeedDied(true, true, true, lastAlive, -1L, now))
        // UI never saw it running (e.g. fresh launch, no feed).
        assertFalse(shouldNotifyFeedDied(true, false, false, lastAlive, -1L, now))
        // Already notified for this heartbeat.
        assertFalse(shouldNotifyFeedDied(true, false, true, lastAlive, lastAlive, now))
        // Too fresh — the service may just be restarting.
        assertFalse(shouldNotifyFeedDied(true, false, true, lastAlive, -1L, lastAlive + 5_000L))
        // No heartbeat at all.
        assertFalse(shouldNotifyFeedDied(true, false, true, 0L, -1L, now))
    }

    @Test
    fun shouldNotifyFeedDied_wasRunningIsARealGate() {
        val lastAlive = 1_000_000L
        val now = lastAlive + 60_000L
        // Every other gate passes; only wasRunning=false blocks it —
        // a feed that never started must not notify (v1.0.5: the
        // flag is written by MockService on start, cleared on
        // every clean stop, never hardcoded).
        assertFalse(shouldNotifyFeedDied(true, false, false, lastAlive, -1L, now))
        // Same situation, feed really was running: notify.
        assertTrue(shouldNotifyFeedDied(true, false, true, lastAlive, -1L, now))
    }
}
