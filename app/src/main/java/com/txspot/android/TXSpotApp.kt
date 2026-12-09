package com.txspot.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * App entry (v1.0.8 F9): watches MediaStore for new
 * screenshots and saved screen recordings, and warns with
 * a notification — even when the user is in another app,
 * as long as this process is still alive.
 *
 * Honest limits, written in the UI as well: a recording
 * can only be spotted once its file is saved (Android has
 * no public API that reports a recording while it is
 * running), and a recorder that saves elsewhere or renames
 * its files may go unnoticed. The observer costs nothing
 * when idle — no polling, no foreground service.
 */
class TXSpotApp : Application() {

    companion object {
        const val SCREEN_WATCH_CHANNEL_ID = "protection_watch"
        private const val SCREEN_WATCH_NOTIFICATION_ID = 4002
        /** Only files saved in the last minute count as new. */
        private const val RECENT_MILLIS = 60_000L
    }

    override fun onCreate() {
        super.onCreate()
        createScreenWatchChannel()
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                checkLatestMedia(uri)
            }
        }
        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer
        )
        contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer
        )
    }

    private fun createScreenWatchChannel() {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                SCREEN_WATCH_CHANNEL_ID,
                getString(R.string.protection_watch_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        } catch (_: Exception) {
        }
    }

    private fun checkLatestMedia(uri: Uri?) {
        if (!Prefs(this).screenWatchEnabled) return
        val base = uri ?: return
        // Only media rows: an onChange for something else
        // (a thumbnail, a playlist) is not a screenshot.
        val isImages = base.toString().contains("/images/")
        val isVideo = base.toString().contains("/video/")
        if (!isImages && !isVideo) return
        try {
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.DATE_ADDED
            )
            contentResolver.query(
                base, projection, null, null,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                // Look past the newest row (v1.0.57 F2): the
                // old code only examined moveToFirst, so a
                // screenshot was never warned about when
                // another file landed on top of it before
                // this ran (coalesced observer events, or two
                // files sharing one DATE_ADDED second). Scan
                // the newest few rows inside the window and
                // let the picker decide which one to warn
                // about; rows older than the window end the
                // scan (newest first, so all later rows are
                // older still).
                val rows = mutableListOf<ScreenWatchRow>()
                while (rows.size < 10 && cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: ""
                    val path = cursor.getString(2) ?: ""
                    val addedMillis = cursor.getLong(3) * 1000L
                    if (System.currentTimeMillis() - addedMillis > RECENT_MILLIS) break
                    val key = "${base}_$id"
                    rows.add(
                        ScreenWatchRow(
                            key,
                            isScreenshotName(name, path),
                            isScreenRecordingName(name, path),
                            addedMillis
                        )
                    )
                }
                val row = pickScreenWatchCandidate(
                    rows,
                    Prefs(this).screenWatchLastNotifiedKey,
                    System.currentTimeMillis()
                ) ?: return
                val screenshot = row.isScreenshot
                val recording = !screenshot && row.isRecording
                val key = row.key
                val addedMillis = row.addedMillis
                // One save warns once (v1.0.44 F3): the key
                // lives in prefs, not in memory, so a restart
                // inside the 60-second window cannot warn
                // about the same file twice.
                Prefs(this).screenWatchLastNotifiedKey = key
                // Usage stats (v1.0.33 F3): count the
                // screenshot before warning about it.
                // Recordings are not counted here — a
                // recording is not a screenshot. The
                // counted key is persisted, so a restart
                // inside the 60-second window cannot count
                // the same file twice.
                if (screenshot) {
                    Prefs(this).recordScreenshotIfNew(key, addedMillis)
                }
                postScreenWatchNotification(screenshot, addedMillis)
            }
        } catch (_: Exception) {
            // No media permission, or the provider refused:
            // detection simply does not happen. The settings
            // page shows the permission state instead of
            // pretending otherwise.
        }
    }

    private fun postScreenWatchNotification(screenshot: Boolean, whenMillis: Long) {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val time = SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(Date(whenMillis))
            val openIntent = PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(this, SCREEN_WATCH_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(
                    getString(
                        if (screenshot) {
                            R.string.protection_watch_screenshot_title
                        } else {
                            R.string.protection_watch_recording_title
                        }
                    )
                )
                .setContentText(getString(R.string.protection_watch_body, time))
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .build()
            manager.notify(SCREEN_WATCH_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }
}
