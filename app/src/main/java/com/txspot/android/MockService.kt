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
import android.os.SystemClock
import android.widget.Toast
import androidx.core.app.NotificationCompat

/**
 * Foreground service that keeps feeding the picked point while
 * the app is in the background, locked, or swiped away. The
 * persistent notification is how the user (and Android) can
 * see it is running and stop it from the notification itself.
 *
 * Two feed modes, one service: a single fixed point (the
 * v0.1.0 behaviour) and a route walk (v0.4.0) that moves
 * along a list of stops at a set speed. Starting one mode
 * always clears the other, so the two can never fight.
 */
class MockService : Service() {

    companion object {
        const val ACTION_START = "com.txspot.android.START_MOCK"
        const val ACTION_STOP = "com.txspot.android.STOP_MOCK"
        const val ACTION_START_ROUTE = "com.txspot.android.START_ROUTE"
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"
        const val EXTRA_ROUTE_ID = "route_id"
        const val EXTRA_ROUTE_NAME = "route_name"
        const val EXTRA_STOPS_JSON = "stops_json"
        const val EXTRA_SPEED_MPS = "speed_mps"
        const val EXTRA_LOOP = "loop"

        private const val CHANNEL_ID = "mocking"
        private const val NOTIFICATION_ID = 1

        /** True while the feed is running; the home screen reads it on return. */
        @Volatile
        var isRunning = false
            private set

        /** Read-only route-walk state for the UI (home + route page). */
        @Volatile
        var isRouteWalking = false
            private set

        @Volatile
        var routeName: String? = null
            private set

        @Volatile
        var routeStopsSnapshot: List<LocationPoint> = emptyList()
            private set

        @Volatile
        var currentRoutePoint: LocationPoint? = null
            private set

        @Volatile
        var routeDistanceCovered = 0.0
            private set

        @Volatile
        var routeTotalLength = 0.0
            private set

        @Volatile
        var routeSpeedMps = 0.0
            private set

        fun start(context: Context, point: LocationPoint) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LAT, point.latitude)
                putExtra(EXTRA_LON, point.longitude)
            }
            context.startForegroundService(intent)
        }

        fun startRoute(
            context: Context,
            routeId: String,
            name: String,
            stops: List<LocationPoint>,
            speedMps: Double,
            loop: Boolean
        ) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_START_ROUTE
                putExtra(EXTRA_ROUTE_ID, routeId)
                putExtra(EXTRA_ROUTE_NAME, name)
                putExtra(EXTRA_STOPS_JSON, encodeStops(stops))
                putExtra(EXTRA_SPEED_MPS, speedMps)
                putExtra(EXTRA_LOOP, loop)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        /** Called by the UI when a walk starts; keeps the statics in step. */
        fun setRouteStatics(
            walking: Boolean,
            name: String?,
            stops: List<LocationPoint>,
            point: LocationPoint?,
            covered: Double,
            total: Double,
            speed: Double
        ) {
            isRouteWalking = walking
            routeName = name
            routeStopsSnapshot = stops
            currentRoutePoint = point
            routeDistanceCovered = covered
            routeTotalLength = total
            routeSpeedMps = speed
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var point = LocationPoint(Prefs.DEFAULT_LATITUDE, Prefs.DEFAULT_LONGITUDE)
    private var intervalSeconds = 10

    // Route-walk state. Null stops means single-point mode.
    private var routeStops: List<LocationPoint>? = null
    private var routeDistance = 0.0
    private var routeTotal = 0.0
    private var routeSpeed = 0.0
    private var routeLoop = false
    private var routeId = ""
    private var routeNameStr = ""
    private var lastTickElapsed = 0L
    private var lastPersistElapsed = 0L

    private val feedTask = object : Runnable {
        override fun run() {
            // Auto-stop: the feed ends itself once the set
            // time is reached, even if the app is in the
            // background. The check runs on every feed tick,
            // so it fires within one tick of the set time.
            val stopAt = Prefs(this@MockService).autoStopAtMillis
            if (stopAt > 0 && System.currentTimeMillis() >= stopAt) {
                stopInternal(auto = true)
                return
            }
            val stops = routeStops
            if (stops != null) {
                stepRoute(stops)
            } else {
                MockManager.setLocation(this@MockService, point)
                handler.postDelayed(this, intervalSeconds * 1000L)
            }
        }
    }

    /**
     * One route step: advance by the real time since the
     * last step (clamped, so a dozing phone does not
     * teleport), feed the new position, and re-arm in one
     * second — a 5/10 second tick would jump 17–167 m per
     * step at driving speed.
     */
    private fun stepRoute(stops: List<LocationPoint>) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val dtSeconds = if (lastTickElapsed == 0L) {
            0.0
        } else {
            ((nowElapsed - lastTickElapsed) / 1000.0).coerceIn(0.0, 10.0)
        }
        lastTickElapsed = nowElapsed
        val next = nextRouteDistance(routeDistance, routeSpeed, dtSeconds, routeTotal, routeLoop)
        if (next == null) {
            // Reached the last stop and not looping: feed
            // the final stop once, then finish with a note.
            point = stops.last()
            MockManager.setLocation(this@MockService, point)
            setRouteStatics(true, routeNameStr, stops, point, routeTotal, routeTotal, routeSpeed)
            finishRoute()
            return
        }
        routeDistance = next
        point = pointAlongRoute(stops, routeDistance) ?: stops.last()
        MockManager.setLocation(this@MockService, point)
        setRouteStatics(true, routeNameStr, stops, point, routeDistance, routeTotal, routeSpeed)
        persistWalkProgress(nowElapsed)
        updateNotification()
        handler.postDelayed(feedTask, 1000L)
    }

    /** Keep the persisted walk fresh (at most every 5 s). */
    private fun persistWalkProgress(nowElapsed: Long) {
        if (nowElapsed - lastPersistElapsed < 5_000) return
        lastPersistElapsed = nowElapsed
        val stops = routeStops ?: return
        Prefs(this).saveActiveRouteWalk(
            RouteWalkState(
                routeId, routeNameStr, stops, routeDistance,
                routeSpeed, routeLoop, System.currentTimeMillis()
            )
        )
    }

    private fun clearRouteState() {
        routeStops = null
        routeDistance = 0.0
        routeTotal = 0.0
        routeSpeed = 0.0
        routeLoop = false
        routeId = ""
        routeNameStr = ""
        lastTickElapsed = 0L
        lastPersistElapsed = 0L
        setRouteStatics(false, null, emptyList(), null, 0.0, 0.0, 0.0)
        Prefs(this).saveActiveRouteWalk(null)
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
                    clearRouteState()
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
                ACTION_START_ROUTE -> {
                    val stops = decodeStops(intent.getStringExtra(EXTRA_STOPS_JSON) ?: "[]")
                    val speed = intent.getDoubleExtra(EXTRA_SPEED_MPS, 0.0)
                    if (stops.size < MIN_ROUTE_STOPS || speed <= 0) {
                        stopSelf()
                        return START_STICKY
                    }
                    routeStops = stops
                    routeDistance = 0.0
                    routeTotal = routeLengthMeters(stops)
                    routeSpeed = speed
                    routeLoop = intent.getBooleanExtra(EXTRA_LOOP, false)
                    routeId = intent.getStringExtra(EXTRA_ROUTE_ID) ?: ""
                    routeNameStr = intent.getStringExtra(EXTRA_ROUTE_NAME) ?: ""
                    point = stops.first()
                    intervalSeconds = Prefs(this).intervalSeconds.coerceIn(5, 10)
                    lastTickElapsed = SystemClock.elapsedRealtime()
                    lastPersistElapsed = lastTickElapsed
                    Prefs(this).saveActiveRouteWalk(
                        RouteWalkState(
                            routeId, routeNameStr, stops, 0.0,
                            speed, routeLoop, System.currentTimeMillis()
                        )
                    )
                    startForeground(NOTIFICATION_ID, buildNotification())
                    MockManager.start(this, point)
                    setRouteStatics(true, routeNameStr, stops, point, 0.0, routeTotal, speed)
                    isRunning = true
                    handler.removeCallbacks(feedTask)
                    handler.post(feedTask)
                }
                ACTION_STOP -> {
                    stopInternal(auto = false)
                }
                // A START_STICKY restart arrives with a null
                // intent. If a route walk was in progress, pick
                // it up where it left off (the persisted
                // progress is at most 5 seconds stale); a
                // single-point feed has nothing to resume, so
                // stop right away instead of waiting out the
                // foreground-service timeout.
                else -> {
                    val walk = Prefs(this).activeRouteWalk()
                    if (walk != null && MockManager.isMockAppSelected(this) &&
                        hasLocationPermission(this)
                    ) {
                        routeStops = walk.stops
                        routeDistance = walk.distanceMeters.coerceIn(0.0, routeLengthMeters(walk.stops))
                        routeTotal = routeLengthMeters(walk.stops)
                        routeSpeed = walk.speedMps
                        routeLoop = walk.loop
                        routeId = walk.routeId
                        routeNameStr = walk.name
                        point = pointAlongRoute(walk.stops, routeDistance) ?: walk.stops.first()
                        lastTickElapsed = SystemClock.elapsedRealtime()
                        lastPersistElapsed = lastTickElapsed
                        startForeground(NOTIFICATION_ID, buildNotification())
                        MockManager.start(this, point)
                        setRouteStatics(
                            true, routeNameStr, walk.stops, point,
                            routeDistance, routeTotal, routeSpeed
                        )
                        isRunning = true
                        handler.removeCallbacks(feedTask)
                        handler.post(feedTask)
                    } else {
                        Prefs(this).saveActiveRouteWalk(null)
                        stopSelf()
                    }
                }
            }
        } catch (_: Exception) {
            handler.removeCallbacks(feedTask)
            clearRouteState()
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
        setRouteStatics(false, null, emptyList(), null, 0.0, 0.0, 0.0)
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
        clearRouteState()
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

    /** The walk reached its last stop (not looping). */
    private fun finishRoute() {
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        val name = routeNameStr
        clearRouteState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        postTimerNotification(
            this,
            getString(R.string.route_finished_title),
            getString(R.string.route_finished, name)
        )
        Toast.makeText(
            this,
            getString(R.string.route_finished, name),
            Toast.LENGTH_SHORT
        ).show()
        stopSelf()
    }

    /** Refresh the persistent notification with the current route progress. */
    private fun updateNotification() {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, buildNotification())
        } catch (_: Exception) {
        }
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
        val text = if (routeStops != null) {
            val station = stationIndexAtDistance(routeStops!!, routeDistance)
            getString(R.string.notification_route, routeNameStr, station, routeStops!!.size)
        } else {
            formatPoint(point)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(text)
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
