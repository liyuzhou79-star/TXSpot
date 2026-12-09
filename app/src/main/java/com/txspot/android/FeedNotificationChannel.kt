package com.txspot.android

/**
 * The foreground feed's notification channel (v1.0.59).
 *
 * The first channel ("mocking") was created with
 * IMPORTANCE_LOW, which hides the status-bar icon and
 * parks the notification in the silent section — after
 * swiping the app away the user could not see at all
 * that the feed was still running. Android cannot change
 * an existing channel's importance, so the fix mints a
 * new id at IMPORTANCE_DEFAULT and deletes the old one;
 * reusing the old id would stay silent on phones that
 * already have it.
 *
 * No android.* imports here, on purpose: the values are
 * pinned by FeedNotificationChannelTest in the local
 * harness, and MockService passes them straight to
 * NotificationChannel. The importance is written as the
 * android.app.NotificationManager constant value
 * (IMPORTANCE_DEFAULT = 3, IMPORTANCE_LOW = 2).
 */
const val FEED_CHANNEL_ID = "mocking_v2"

/** The first channel id, deleted once the new one exists. */
const val FEED_CHANNEL_OLD_ID = "mocking"

/** NotificationManager.IMPORTANCE_DEFAULT. */
const val FEED_CHANNEL_IMPORTANCE = 3
