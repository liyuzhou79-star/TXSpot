package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Pins the feed notification channel (v1.0.59): a new id
 * at IMPORTANCE_DEFAULT, and the old LOW id retired. If
 * either value drifts, the notification goes back to
 * hiding in the silent section after swiping the app away.
 */
class FeedNotificationChannelTest {

    @Test
    fun newChannelIdIsV2() {
        assertEquals("mocking_v2", FEED_CHANNEL_ID)
    }

    @Test
    fun oldChannelIdIsRetired() {
        assertEquals("mocking", FEED_CHANNEL_OLD_ID)
        assertNotEquals(FEED_CHANNEL_OLD_ID, FEED_CHANNEL_ID)
    }

    @Test
    fun importanceIsDefault() {
        // NotificationManager.IMPORTANCE_DEFAULT = 3
        // (IMPORTANCE_LOW = 2 hid the status-bar icon).
        assertEquals(3, FEED_CHANNEL_IMPORTANCE)
    }
}
