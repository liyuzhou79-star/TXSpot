package com.txspot.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationCompat

/**
 * Foreground service that keeps feeding the picked point while
 * the app is in the background, locked, or swiped away. The
 * persistent notification is how the user (and Android) can
 * see it is running and stop it from the notification itself.
 */
class MockService : Service() {

    companion object {
        const val ACTION_START = "com.txspot.android.START_MOCK"
        const val ACTION_STOP = "com.txspot.android.STOP_MOCK"
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"

        private const val CHANNEL_ID = "mocking"
        private const val NOTIFICATION_ID = 1

        /** True while the feed is running; the home screen reads it on return. */
        @Volatile
        var isRunning = false
            private set

        fun start(context: Context, point: LocationPoint) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LAT, point.latitude)
                putExtra(EXTRA_LON, point.longitude)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var point = LocationPoint(Prefs.DEFAULT_LATITUDE, Prefs.DEFAULT_LONGITUDE)
    private var intervalSeconds = 10

    private val feedTask = object : Runnable {
        override fun run() {
            // Auto-stop: the feed ends itself once the set
            // time is reached, even if the app is in the
            // background. The check runs on every feed tick
            // (every 5/10 seconds), so it fires within one
            // tick of the set time.
            val stopAt = Prefs(this@MockService).autoStopAtMillis
            if (stopAt > 0 && System.currentTimeMillis() >= stopAt) {
                stopInternal(auto = true)
                return
            }
            MockManager.setLocation(this@MockService, point)
            handler.postDelayed(this, intervalSeconds * 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_START -> {
                    val lat = intent.getDoubleExtra(EXTRA_LAT, Prefs.DEFAULT_LATITUDE)
                    val lon = intent.getDoubleExtra(EXTRA_LON, Prefs.DEFAULT_LONGITUDE)
                    point = LocationPoint(lat, lon)
                    intervalSeconds = Prefs(this).intervalSeconds.coerceIn(5, 10)
                    // startForeground() throws SecurityException
                    // without a location permission (Android 12+).
                    // The UI asks first, but if it ever gets here
                    // without one, fail soft: no crash, just stop.
                    startForeground(NOTIFICATION_ID, buildNotification())
                    MockManager.start(this, point)
                    isRunning = true
                    handler.removeCallbacks(feedTask)
                    handler.post(feedTask)
                }
                ACTION_STOP -> {
                    stopInternal(auto = false)
                }
                // A START_STICKY restart arrives with a null
                // intent. It matches no branch, and a service
                // started via startForegroundService that never
                // calls startForeground() is killed with
                // ForegroundServiceDidNotStartInTimeException —
                // so stop right away instead of waiting it out.
                else -> stopSelf()
            }
        } catch (_: Exception) {
            handler.removeCallbacks(feedTask)
            isRunning = false
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (_: Exception) {
            }
            stopSelf()
            Toast.makeText(
                this,
                getString(R.string.mock_start_failed),
                Toast.LENGTH_SHORT
            ).show()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        super.onDestroy()
    }

    /**
     * Shared stop path for a manual stop and for the
     * auto-stop timer. The auto path clears the stored stop
     * time and tells the user it fired.
     */
    private fun stopInternal(auto: Boolean) {
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (auto) {
            Prefs(this).autoStopAtMillis = 0L
            postTimerNotification(
                this,
                getString(R.string.timer_auto_stopped_title),
                getString(R.string.timer_auto_stopped)
            )
            Toast.makeText(
                this,
                getString(R.string.timer_auto_stopped),
                Toast.LENGTH_SHORT
            ).show()
        }
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, MockService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(formatPoint(point))
            .setContentIntent(openIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.stop),
                stopIntent
            )
            .setOngoing(true)
            .build()
    }
}
