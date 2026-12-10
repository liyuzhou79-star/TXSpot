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
        const val ACTION_REFRESH_BALL = "com.txspot.android.REFRESH_BALL"
        const val ACTION_START_ROUTE = "com.txspot.android.START_ROUTE"
        const val ACTION_START_MARKS = "com.txspot.android.START_MARKS"
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"
        const val EXTRA_ROUTE_ID = "route_id"
        const val EXTRA_ROUTE_NAME = "route_name"
        const val EXTRA_STOPS_JSON = "stops_json"
        const val EXTRA_SPEED_MPS = "speed_mps"
        const val EXTRA_END_MODE = "end_mode"
        /** Pre-v1.0.1 key: read-only fallback when end_mode is missing. */
        const val EXTRA_LOOP = "loop"
        const val EXTRA_REVERSED = "reversed"
        const val EXTRA_DISTANCE_METERS = "distance_meters"
        const val EXTRA_MARKS_ID = "marks_id"
        const val EXTRA_MARKS_NAME = "marks_name"
        const val EXTRA_MARKS_POINTS_JSON = "marks_points_json"
        const val EXTRA_DISGUISE_JSON = "disguise_json"
        const val EXTRA_MARKS_INDEX = "marks_index"
        const val EXTRA_MARKS_DISTANCE = "marks_distance"
        const val EXTRA_MARKS_DWELL_UNTIL = "marks_dwell_until"
        const val EXTRA_STARTED_AT = "started_at"
        /** Name of a single-point feed, when the UI knows one (v1.0.32 F1). */
        const val EXTRA_POINT_NAME = "point_name"

        private const val NOTIFICATION_ID = 1

        /** True while the feed is running; the home screen reads it on return. */
        @Volatile
        var isRunning = false
            private set

        /**
         * True while the running feed is paused from the
         * ball (v1.0.59 F2): the home screen reads it on
         * its tick, so the status line says "paused"
         * instead of pretending the feed is live. Same
         * pattern as isRunning — written only by the
         * service, on its main thread.
         */
        @Volatile
        var isPaused = false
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

        /** True while a ping-pong walk is on its way back. */
        @Volatile
        var routeReversed = false
            private set

        /** Read-only multi-mark walk state for the UI (home + marks page). */
        @Volatile
        var isMarksWalking = false
            private set

        @Volatile
        var marksName: String? = null
            private set

        @Volatile
        var marksStopsSnapshot: List<LocationPoint> = emptyList()
            private set

        @Volatile
        var currentMarksPoint: LocationPoint? = null
            private set

        /** 0-based: the mark being fed, or the one being walked towards. */
        @Volatile
        var marksIndex = 0
            private set

        @Volatile
        var marksCovered = 0.0
            private set

        @Volatile
        var marksTotal = 0.0
            private set

        @Volatile
        var marksSpeedMps = 0.0
            private set

        @Volatile
        var marksMoveMode: String = MOVE_SMOOTH
            private set

        /** True while a ping-pong marks walk is on its way back. */
        @Volatile
        var marksReversed = false
            private set

        /** True while the running marks walk rounds corners with arcs. */
        @Volatile
        var marksCornerArc = false
            private set

        fun start(
            context: Context,
            point: LocationPoint,
            startedAtMillis: Long = System.currentTimeMillis(),
            name: String? = null
        ) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LAT, point.latitude)
                putExtra(EXTRA_LON, point.longitude)
                putExtra(EXTRA_STARTED_AT, startedAtMillis)
                if (name != null) putExtra(EXTRA_POINT_NAME, name)
            }
            context.startForegroundService(intent)
        }

        fun startRoute(
            context: Context,
            routeId: String,
            name: String,
            stops: List<LocationPoint>,
            speedMps: Double,
            endMode: String,
            distanceMeters: Double = 0.0,
            reversed: Boolean = false,
            startedAtMillis: Long = System.currentTimeMillis()
        ) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_START_ROUTE
                putExtra(EXTRA_ROUTE_ID, routeId)
                putExtra(EXTRA_ROUTE_NAME, name)
                putExtra(EXTRA_STOPS_JSON, encodeStops(stops))
                putExtra(EXTRA_SPEED_MPS, speedMps)
                putExtra(EXTRA_END_MODE, endMode)
                putExtra(EXTRA_DISTANCE_METERS, distanceMeters)
                putExtra(EXTRA_REVERSED, reversed)
                putExtra(EXTRA_STARTED_AT, startedAtMillis)
            }
            context.startForegroundService(intent)
        }

        fun startMarks(
            context: Context,
            templateId: String,
            name: String,
            points: List<LocationPoint>,
            disguise: DisguiseSettings,
            distanceMeters: Double = 0.0,
            index: Int = 0,
            dwellUntilMillis: Long = 0L,
            startedAt: Long = System.currentTimeMillis(),
            reversed: Boolean = false
        ) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_START_MARKS
                putExtra(EXTRA_MARKS_ID, templateId)
                putExtra(EXTRA_MARKS_NAME, name)
                putExtra(EXTRA_MARKS_POINTS_JSON, encodeStops(points))
                putExtra(EXTRA_DISGUISE_JSON, encodeDisguise(disguise))
                putExtra(EXTRA_MARKS_DISTANCE, distanceMeters)
                putExtra(EXTRA_MARKS_INDEX, index)
                putExtra(EXTRA_MARKS_DWELL_UNTIL, dwellUntilMillis)
                putExtra(EXTRA_STARTED_AT, startedAt)
                putExtra(EXTRA_REVERSED, reversed)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        /**
         * Poke the running service to show / hide the ball
         * right now (v1.0.43 F1): the ball switch in
         * Settings used to take effect only on the next
         * feed tick — up to 10 s away on the 10 s single
         * point interval. The guard matters: without it
         * this would start a service with no feed in it.
         */
        fun refreshBall(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, MockService::class.java).apply {
                action = ACTION_REFRESH_BALL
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

        /** Called by the UI when a marks walk starts; keeps the statics in step. */
        fun setMarksStatics(
            walking: Boolean,
            name: String?,
            stops: List<LocationPoint>,
            point: LocationPoint?,
            index: Int,
            covered: Double,
            total: Double,
            speed: Double,
            moveMode: String,
            reversed: Boolean = false,
            cornerArc: Boolean = false
        ) {
            isMarksWalking = walking
            marksName = name
            marksStopsSnapshot = stops
            currentMarksPoint = point
            marksIndex = index
            marksCovered = covered
            marksTotal = total
            marksSpeedMps = speed
            marksMoveMode = moveMode
            marksReversed = reversed
            marksCornerArc = cornerArc
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var point = LocationPoint(Prefs.DEFAULT_LATITUDE, Prefs.DEFAULT_LONGITUDE)
    private var intervalSeconds = 10

    // When the current feed started, for the "fed X minutes"
    // line in the notification. Kept across a resume: a
    // resumed feed reports the original start time.
    private var feedStartedAtMillis = 0L
    private var lastNotifiedMinute = -1
    private var tickCount = 0
    private var lastSavedAutoStop = 0L

    // Route-walk state. Null stops means single-point mode.
    private var routeStops: List<LocationPoint>? = null
    private var routeDistance = 0.0
    private var routeTotal = 0.0
    private var routeSpeed = 0.0
    private var routeEndMode = END_STOP
    private var routeGoingBack = false
    private var routeId = ""
    private var routeNameStr = ""
    private var lastTickElapsed = 0L
    private var lastPersistElapsed = 0L
    private var lastHeartbeatElapsed = 0L
    private var lastTimerRearmElapsed = 0L

    // Pause (v1.0.7 F6): the feed is frozen — nothing
    // is fed — but the service stays alive. In-memory
    // only: a killed service resumes unpaused.
    private var paused = false
    private var pausedSinceMillis = 0L
    private var pausedTotalMillis = 0L

    // Multi-mark walk state. Null means no marks walk is
    // running; the walk itself carries its progress, so a
    // resume only has to hand it back.
    private var marksWalk: MarksWalkState? = null
    private var marksNameStr = ""
    // Per-mark distances along the smoothed (corner-arc)
    // path, computed once when a walk starts (see
    // smoothedMarkDistances). The step code measures a
    // rounded walk against this table, not the straight
    // legs, so a corner cannot make the walker jump.
    private var marksTriggerDistances: List<Double>? = null
    private val marksRandom = java.util.Random()

    /** The desktop status ball while a feed is running (v1.0.7 F6). */
    private var floatBallManager: FloatBallManager? = null

    /** Build the ball's current display model from the live feed state. */
    private fun floatBallUi(): FloatBallUi {
        // The station index follows the notification: a
        // ping-pong walk heading back counts down.
        val station = if (routeReversed) {
            stationIndexWhenReversing(routeStopsSnapshot, routeDistanceCovered)
        } else {
            stationIndexAtDistance(routeStopsSnapshot, routeDistanceCovered)
        }
        val line = floatBallLine(
            isMarksWalking, marksIndex, marksStopsSnapshot.size,
            isRouteWalking, station, routeStopsSnapshot.size
        )
        val name = when {
            isMarksWalking -> marksName
            isRouteWalking -> routeName
            else -> null
        }
        val speed = when {
            isMarksWalking -> marksSpeedMps
            isRouteWalking -> routeSpeedMps
            else -> null
        }
        val reversed = if (isMarksWalking) marksReversed else routeReversed
        return FloatBallUi(
            line, name, speed,
            feedStartedAtMillis,
            paused, reversed
        )
    }

    /**
     * Show the desktop status ball if the switch is on and
     * the overlay permission is granted, update it while it
     * is up, or take it down when the feed is off. Called
     * on every start and every feed tick, so toggling the
     * switch in Settings takes effect within a tick and a
     * permission granted mid-feed shows the ball.
     */
    private fun updateFloatBall() {
        try {
            updateFloatBallUnsafe()
        } catch (e: Exception) {
            // The ball must never kill the feed or the app:
            // take it down and write down why. Do not
            // switch it off (see FloatBallManager.failBall).
            // (The manager guards itself too; this catches
            // anything escaping from the model or the
            // service side, e.g. a bad feed state.)
            try {
                hideFloatBall()
            } catch (_: Exception) {
            }
            val prefs = Prefs(this)
            prefs.floatBallLastError =
                e.javaClass.simpleName + ": " + (e.message ?: "")
            prefs.floatBallLastErrorAtMillis = System.currentTimeMillis()
        }
    }

    private fun updateFloatBallUnsafe() {
        if (!isRunning || !Prefs(this).floatBallEnabled) {
            hideFloatBall()
            return
        }
        if (!canDrawOverlays(this)) {
            // v1.0.13 F5: without the overlay permission
            // the ball cannot even try — and the old code
            // hid it here without leaving a reason, so
            // nothing anywhere said why it never showed
            // (no error in Settings, no Meizu button,
            // which only appears on a recorded failure).
            // Record it once: only when it changed, so
            // the feed tick does not churn prefs every
            // second. A successful show clears it again.
            hideFloatBall()
            val reason = getString(R.string.float_ball_error_no_permission)
            val prefs = Prefs(this)
            if (prefs.floatBallLastError != reason) {
                prefs.floatBallLastError = reason
                prefs.floatBallLastErrorAtMillis = System.currentTimeMillis()
            }
            return
        }
        val ui = floatBallUi()
        val manager = floatBallManager
        if (manager == null) {
            floatBallManager = FloatBallManager(
                this,
                onStop = { MockService.stop(this) },
                onTogglePause = { togglePause() },
                onOpenApp = { openApp() }
            ).also { it.update(ui) }
        } else {
            manager.update(ui)
        }
    }

    private fun hideFloatBall() {
        floatBallManager?.hide()
        floatBallManager = null
    }

    /**
     * Pause / resume from the status ball (v1.0.7 F6).
     * Pause stops the test providers, so other apps see
     * the real location again; resume feeds the point
     * again. The service itself never stops.
     */
    fun togglePause() {
        if (!isRunning) return
        if (paused) {
            val now = System.currentTimeMillis()
            val since = pausedSinceMillis
            paused = false
            pausedTotalMillis += now - since
            pausedSinceMillis = 0L
            // A marks dwell is wall-clock time (v1.0.61
            // F2): shift its deadline past the pause, or
            // the rest of the dwell is silently skipped on
            // resume. Save at once, not on the next 5 s
            // persist tick, so a kill in between keeps it.
            marksWalk?.let { walk ->
                val shifted = shiftDwellAfterPause(
                    walk.dwellUntilMillis, since, now
                )
                if (shifted != walk.dwellUntilMillis) {
                    marksWalk = walk.copy(dwellUntilMillis = shifted)
                    Prefs(this).saveActiveMarksWalk(marksWalk)
                }
            }
            // A fresh mock window opens here (v1.0.86 F1):
            // the pause closed the old one, and the mock
            // is live again from this resume.
            Prefs(this).openMockWindow()
            recordMockFeedResult(MockManager.start(this, point))
            lastTickElapsed = SystemClock.elapsedRealtime()
        } else {
            paused = true
            pausedSinceMillis = System.currentTimeMillis()
            // The mock window closes here (v1.0.86 F1):
            // pause removes the test providers, so other
            // apps see real location again — an access
            // during the pause must not be attributed to
            // mock. Resume opens a fresh window below.
            Prefs(this).closeMockWindow()
            MockManager.stop(this)
        }
        isPaused = paused
        updateNotification()
        updateFloatBall()
    }

    private fun clearPauseState() {
        paused = false
        pausedSinceMillis = 0L
        pausedTotalMillis = 0L
        isPaused = false
    }

    /** Open the app from the ball's menu. */
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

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
            // Heartbeat for the feed-died watchdog (v1.0.4
            // F6): the home screen notices a dead service by
            // the age of this stamp. At most every 10 s —
            // writing SharedPreferences on every tick would
            // churn for nothing.
            val nowElapsed = SystemClock.elapsedRealtime()
            if (nowElapsed - lastHeartbeatElapsed >= 10_000) {
                lastHeartbeatElapsed = nowElapsed
                Prefs(this@MockService).lastFeedAliveMillis =
                    System.currentTimeMillis()
            }
            // Timers live in AlarmManager, not in prefs:
            // revoking the exact-alarm grant cancels the
            // scheduled exact alarms, and the system only
            // broadcasts on grant, never on revoke (v1.0.71
            // F1) — so a revoke while a feed is running,
            // with the app never brought back to the
            // foreground, left every timer switched on with
            // no alarm behind it until the next launch
            // (v1.1.12 F1 fixed the return-to-app case in
            // onResume, but a running feed holds the process
            // in the foreground for hours without any
            // resume). The service already ticks while a
            // feed runs, so re-arm the missing ones here
            // too, about once a minute: rearmMissing only
            // fills gaps and never disturbs an alarm already
            // pending delivery, and the expired-one-off
            // switch-off keeps its Doze-pending guard
            // (v1.0.54 F2b). Same pair onCreate / onResume
            // run, same order. Runs before the paused branch
            // below on purpose, so a paused feed is covered
            // too — a stop timer must still stop a paused
            // feed.
            if (nowElapsed - lastTimerRearmElapsed >= 60_000) {
                lastTimerRearmElapsed = nowElapsed
                disableExpiredOneOffTimers(this@MockService)
                TimerScheduler.rearmMissing(this@MockService)
            }
            // Paused (v1.0.7 F6): the feed is frozen — no
            // steps, no points fed, no gate checks. Only
            // the clock is kept honest (lastTickElapsed is
            // refreshed, so resuming does not teleport) and
            // the ball is updated. The auto-stop check
            // above still fires while paused.
            if (paused) {
                lastTickElapsed = nowElapsed
                // The minutes keep wall-clock while paused
                // (v1.0.59): the home status line recomputes
                // them every second, so the notification has
                // to follow — without this it stays frozen at
                // the minute the pause started (v1.0.87 F2).
                // Route and marks walks show no minutes in
                // their notification text, so only the
                // single-point feed needs the update.
                if (routeStops == null && marksWalk == null) {
                    val minutes = feedMinutes(feedStartedAtMillis, System.currentTimeMillis())
                    if (minutes != lastNotifiedMinute) {
                        lastNotifiedMinute = minutes
                        updateNotification()
                    }
                }
                handler.postDelayed(this, 1000L)
                updateFloatBall()
                return
            }
            // Re-read the feed interval every tick in
            // single-point mode, so a change in Settings
            // (5 s / 10 s) takes effect on the next tick,
            // not only on the next start. Route and marks
            // walks tick every second and ignore it.
            if (routeStops == null && marksWalk == null) {
                intervalSeconds = Prefs(this@MockService).intervalSeconds.coerceIn(5, 10)
            }
            // Keep the persisted feed fresh: the home screen
            // can change the auto-stop time while a feed is
            // running. Only rewrite when it actually changed.
            if (routeStops == null && marksWalk == null && stopAt != lastSavedAutoStop) {
                lastSavedAutoStop = stopAt
                Prefs(this@MockService).saveActiveMock(
                    ActiveMock(
                        point.latitude, point.longitude,
                        feedStartedAtMillis, stopAt
                    )
                )
            }
            // Watchdog: the mock-app pick or the location
            // permission can be taken away while a feed is
            // running. MockManager then fails silently per
            // provider, so check the two gates here — about
            // every 30 seconds in either mode — and stop
            // with a plain-language note instead of feeding
            // nothing forever.
            tickCount++
            val checkEvery = if (routeStops != null || marksWalk != null) 30 else 6
            if (tickCount % checkEvery == 0) {
                if (!MockManager.isMockAppSelected(this@MockService)) {
                    stopForLostGates(noMock = true)
                    return
                }
                if (!hasLocationPermission(this@MockService)) {
                    stopForLostGates(noMock = false)
                    return
                }
            }
            val marks = marksWalk
            val stops = routeStops
            if (marks != null) {
                stepMarks(marks)
            } else if (stops != null) {
                stepRoute(stops)
            } else {
                feed(point)
                val minutes = feedMinutes(feedStartedAtMillis, System.currentTimeMillis())
                if (minutes != lastNotifiedMinute) {
                    lastNotifiedMinute = minutes
                    updateNotification()
                }
                handler.postDelayed(this, intervalSeconds * 1000L)
            }
            // The ball follows the feed: content updates
            // every tick. The switch itself no longer waits
            // for a tick — Settings pokes the service
            // directly (v1.0.43 F1, ACTION_REFRESH_BALL);
            // this call is the fallback that refreshes the
            // content and hides the ball when a walk
            // finished above.
            updateFloatBall()
        }
    }

    /**
     * One feed tick, counted (v1.0.33 F3): every point
     * fed goes through here, so the audit page's
     * delivery counts can never drift from what was
     * actually fed. Behaviour is unchanged — a provider
     * that throws is still skipped, never rethrown.
     */
    private fun feed(point: LocationPoint) {
        recordMockFeedResult(MockManager.setLocation(this@MockService, point))
    }

    /** Record one feed outcome in the audit stats. */
    private fun recordMockFeedResult(result: MockFeedResult) {
        Prefs(this).recordMockFeed(result)
    }

    /**
     * A gate closed under a running feed: stop, clear the
     * persisted record so nothing resumes it later, and tell
     * the user why in plain words — a notification (the app
     * may be in the background) plus a Toast.
     */
    private fun stopForLostGates(noMock: Boolean) {
        // The mock window closes here (v1.0.35): accesses after
        // this point are real location again.
        Prefs(this).closeMockWindow()
        // Audit (v1.0.11 F4): a feed that was running died
        // because a gate closed under it in the background.
        Prefs(this).recordPermissionGateEvent(
            if (noMock) AUDIT_GATE_MOCK_MISSING else AUDIT_GATE_LOCATION_MISSING,
            AUDIT_TRIGGER_RESUME
        )
        // Usage stats (v1.0.33 F3): one failure, not one
        // per tick — the watchdog already stopped the feed.
        Prefs(this).recordMockFeedFailure(
            if (noMock) MOCK_FAIL_NOT_SELECTED else MOCK_FAIL_PERMISSION
        )
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        hideFloatBall()
        clearPauseState()
        Prefs(this).feedWasRunning = false
        clearRouteState()
        clearMarksState()
        Prefs(this).saveActiveMock(null)
        Prefs(this).autoStopAtMillis = 0L
        stopForeground(STOP_FOREGROUND_REMOVE)
        val text = if (noMock) {
            getString(R.string.background_stopped_no_mock)
        } else {
            getString(R.string.background_stopped_no_permission)
        }
        postTimerNotification(
            this,
            getString(R.string.background_stopped_title),
            text,
            // No auto-dismiss (v1.0.44 F1): the feed died
            // without being asked to, and the user may be in
            // another app — this notice must still be there
            // when they check the phone minutes later.
            // Own notification id (v1.0.57 F1): a timer
            // firing later must not replace it.
            timeoutAfterMillis = null,
            notificationId = WATCHDOG_NOTIFICATION_ID
        )
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
        stopSelf()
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
        // Nowhere to go (v1.0.68 F1): every stop sits on
        // the same point, so the total is 0 and the step
        // below would return null and finish the walk on
        // the first tick — one second after the user asked
        // to walk. Feed in place until stopped instead,
        // the same shape as a single-mark walk. The clock
        // is refreshed like the dwell branches, so a
        // resume never jumps.
        if (isZeroLengthWalk(routeTotal)) {
            lastTickElapsed = nowElapsed
            point = stops.first()
            feed(point)
            setRouteStatics(true, routeNameStr, stops, point, 0.0, 0.0, routeSpeed)
            persistWalkProgress(nowElapsed)
            updateNotification()
            handler.postDelayed(feedTask, 1000L)
            return
        }
        val dtSeconds = if (lastTickElapsed == 0L) {
            0.0
        } else {
            ((nowElapsed - lastTickElapsed) / 1000.0).coerceIn(0.0, 10.0)
        }
        lastTickElapsed = nowElapsed
        val next: Double? = when (routeEndMode) {
            END_PINGPONG -> {
                val stepped = nextPingPongDistance(
                    routeDistance, routeGoingBack, routeSpeed, dtSeconds, routeTotal
                )
                routeGoingBack = stepped.second
                MockService.routeReversed = routeGoingBack
                stepped.first
            }
            END_LOOP -> nextRouteDistance(routeDistance, routeSpeed, dtSeconds, routeTotal, true)
            else -> nextRouteDistance(routeDistance, routeSpeed, dtSeconds, routeTotal, false)
        }
        if (next == null) {
            // Reached the last stop and not looping: feed
            // the final stop once, then finish with a note.
            point = stops.last()
            feed(point)
            setRouteStatics(true, routeNameStr, stops, point, routeTotal, routeTotal, routeSpeed)
            finishRoute()
            return
        }
        routeDistance = next
        point = pointAlongRoute(stops, routeDistance) ?: stops.last()
        feed(point)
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
                routeSpeed, routeEndMode, routeGoingBack, feedStartedAtMillis
            )
        )
    }

    /**
     * One multi-mark step, once a second. Two ways to move:
     * smooth walks the polyline like a route (same dt clamp
     * and leg-speed math), jump teleports from mark to mark.
     * Both sit on each mark for the dwell seconds, and both
     * jitter the fed coordinate when the disguise says so —
     * the stored true points never move, only what the
     * system is fed.
     */
    /**
     * One step of a marks walk, on the live disguise
     * (v1.0.58 F1): the capsules in Settings write prefs at
     * once, but the walk used to run on the snapshot taken
     * at the start — flipping jitter or speed mid-walk did
     * nothing until the next walk. Re-read prefs every step
     * and run this step on the merged values; when they
     * changed, the persisted walk is updated too, so a
     * killed service resumes on the new settings. Corner
     * arc stays as started (see refreshMarksDisguise).
     */
    private fun stepMarks(state: MarksWalkState) {
        val current = Prefs(this).disguiseSettings()
        if (current != state.disguise) {
            val (merged, legSpeed) = refreshMarksDisguise(
                state.disguise, current, state.legSpeedMps, marksRandom
            )
            if (merged != state.disguise || legSpeed != state.legSpeedMps) {
                val live = state.copy(disguise = merged, legSpeedMps = legSpeed)
                marksWalk = live
                stepMarksLive(live)
                return
            }
        }
        stepMarksLive(state)
    }

    private fun stepMarksLive(state: MarksWalkState) {
        val now = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val points = state.points
        val disguise = state.disguise
        // With corner arcs on, the walk follows the rounded
        // path; it is a little shorter than the straight legs,
        // and the dwell triggers land a few metres past each
        // corner — close enough that the fed point still sits
        // on the mark itself.
        val pathPoints = if (disguise.cornerArc) smoothedMarksPath(points) else points
        val total = routeLengthMeters(pathPoints)
        // On a rounded path the step code measures against
        // the per-mark trigger distances, not the straight
        // legs — see smoothedMarkDistances. Off, this stays
        // null and every helper below uses the legs.
        val markDistances = if (disguise.cornerArc) marksTriggerDistances else null
        val jitterMeters =
            if (disguise.jitterEnabled) jitterMetersFor(disguise.jitterLevel) else 0.0
        fun fed(raw: LocationPoint): LocationPoint =
            if (jitterMeters > 0) jitterPoint(raw, jitterMeters, marksRandom) else raw

        // One mark is not a walk: there is nowhere to go, so
        // keep feeding that mark until the user stops it (or
        // the auto-stop fires). Without this the walk
        // "finishes" after the first dwell — both step rules
        // return null on a zero-length path — and the mock
        // feed stops altogether.
        if (points.size < 2) {
            point = fed(points[0])
            feed(point)
            setMarksStatics(true, state.name, points, point, 0, 0.0, 0.0, state.legSpeedMps, disguise.moveMode, state.reversed, disguise.cornerArc)
            persistMarksProgress(nowElapsed)
            updateNotification()
            handler.postDelayed(feedTask, 1000L)
            return
        }

        if (disguise.moveMode == MOVE_JUMP) {
            if (now < state.dwellUntilMillis) {
                // Sitting on a mark: keep the step clock fresh,
                // or the first step after the dwell jumps up to
                // 10 seconds of travel (the dt clamp).
                lastTickElapsed = nowElapsed
                point = fed(points[state.index])
                feed(point)
                setMarksStatics(true, state.name, points, point, state.index, state.distanceMeters, total, state.legSpeedMps, MOVE_JUMP, state.reversed, disguise.cornerArc)
                updateNotification()
                handler.postDelayed(feedTask, 1000L)
                return
            }
            val nextJump = nextJumpIndex(state.index, points.size, state.reversed, disguise.endMode)
            if (nextJump == null) {
                point = fed(points.last())
                feed(point)
                setMarksStatics(true, state.name, points, point, points.size - 1, total, total, state.legSpeedMps, MOVE_JUMP, state.reversed, disguise.cornerArc)
                finishMarks()
                return
            }
            val (nextIndex, nextReversed) = nextJump
            val dwellUntil =
                if (disguise.dwellSeconds > 0) now + disguise.dwellSeconds * 1000L else 0L
            // The walker stands on the mark it just jumped
            // to, so its distance along the path is that
            // mark's distance — without this, flipping back
            // to smooth mid-walk resumes from wherever the
            // smooth walk last was and the pin teleports
            // (v1.0.87 F1).
            val atMark = markDistanceAlongPath(markDistances, points, nextIndex)
            val next = state.copy(index = nextIndex, dwellUntilMillis = dwellUntil, reversed = nextReversed, distanceMeters = atMark)
            marksWalk = next
            point = fed(points[nextIndex])
            feed(point)
            setMarksStatics(true, state.name, points, point, nextIndex, atMark, total, state.legSpeedMps, MOVE_JUMP, nextReversed, disguise.cornerArc)
            persistMarksProgress(nowElapsed)
            updateNotification()
            handler.postDelayed(feedTask, 1000L)
            return
        }

        // Nowhere to go in smooth mode (v1.0.68 F1): every
        // mark sits on the same point, so the total is 0
        // and the step below would return null and finish
        // the walk on the first tick. Feed in place until
        // stopped, the same shape as a single-mark walk
        // (and the route guard above). Jump mode is left
        // alone: it walks by index and sits on every mark,
        // so it never hits this dead end. The clock is
        // refreshed like the dwell branches.
        if (isZeroLengthWalk(total)) {
            lastTickElapsed = nowElapsed
            point = fed(points.getOrNull(state.index) ?: points.first())
            feed(point)
            setMarksStatics(true, state.name, points, point, state.index, state.distanceMeters, total, state.legSpeedMps, MOVE_SMOOTH, state.reversed, disguise.cornerArc)
            persistMarksProgress(nowElapsed)
            updateNotification()
            handler.postDelayed(feedTask, 1000L)
            return
        }

        // Smooth mode: sitting on a mark until the dwell is up.
        if (now < state.dwellUntilMillis) {
            // Same clock rule as the jump branch: a stale
            // lastTickElapsed makes the restart jump.
            lastTickElapsed = nowElapsed
            point = fed(points[state.index])
            feed(point)
            setMarksStatics(true, state.name, points, point, state.index, state.distanceMeters, total, state.legSpeedMps, MOVE_SMOOTH, state.reversed, disguise.cornerArc)
            updateNotification()
            handler.postDelayed(feedTask, 1000L)
            return
        }
        // A mark on this exact spot (v1.0.91 F1): two marks
        // in a row on the same point share one distance along
        // the path, so the crossed-mark check below — which
        // needs the distance to grow past a mark — never
        // fires for the second one, and its dwell is silently
        // skipped while the station number jumps past it.
        // A dwell just ended here (dwellUntilMillis > 0 means
        // the wait above let this tick through), so the
        // walker is already standing on the next mark: sit
        // on it for its own dwell instead of walking past.
        // A chain of three same-spot marks works the same
        // way, one dwell at a time.
        if (state.dwellUntilMillis > 0 && disguise.dwellSeconds > 0) {
            val sameSpot = nextSameSpotMarkIndex(
                markDistances, points, state.index, state.distanceMeters, state.reversed
            )
            if (sameSpot >= 0) {
                val legSpeed = effectiveSpeedMps(
                    disguise.speedMps,
                    disguise.speedJitterEnabled, marksRandom
                )
                val updated = state.copy(
                    index = sameSpot,
                    dwellUntilMillis = now + disguise.dwellSeconds * 1000L,
                    legSpeedMps = legSpeed
                )
                marksWalk = updated
                point = fed(points[sameSpot])
                feed(point)
                setMarksStatics(true, state.name, points, point, sameSpot, state.distanceMeters, total, legSpeed, MOVE_SMOOTH, state.reversed, disguise.cornerArc)
                persistMarksProgress(nowElapsed)
                updateNotification()
                handler.postDelayed(feedTask, 1000L)
                return
            }
        }
        val dtSeconds = if (lastTickElapsed == 0L) {
            0.0
        } else {
            ((nowElapsed - lastTickElapsed) / 1000.0).coerceIn(0.0, 10.0)
        }
        lastTickElapsed = nowElapsed
        val next: Double?
        var nextReversed = state.reversed
        when (disguise.endMode) {
            END_PINGPONG -> {
                val stepped = nextPingPongDistance(
                    state.distanceMeters, state.reversed, state.legSpeedMps, dtSeconds, total
                )
                next = stepped.first
                nextReversed = stepped.second
            }
            END_LOOP -> next = nextRouteDistance(state.distanceMeters, state.legSpeedMps, dtSeconds, total, true)
            else -> next = nextRouteDistance(state.distanceMeters, state.legSpeedMps, dtSeconds, total, false)
        }
        if (next == null) {
            point = fed(points.last())
            feed(point)
            setMarksStatics(true, state.name, points, point, points.size - 1, total, total, state.legSpeedMps, MOVE_SMOOTH, state.reversed, disguise.cornerArc)
            finishMarks()
            return
        }
        // A ping-pong turn lands exactly on an end mark: sit
        // on it for the dwell seconds, like any other mark.
        // (A tick that jumps the end twice in one step skips
        // the dwell; the fed position is still right.)
        val turnedAtEnd = disguise.endMode == END_PINGPONG && !state.reversed && nextReversed
        val turnedAtStart = disguise.endMode == END_PINGPONG && state.reversed && !nextReversed
        // In loop mode a step that wraps past the end lands
        // back near the start, so the crossed-mark check
        // (which needs new > old) never fires — without this
        // the last mark would never get its dwell, and the
        // first mark would never get one again after the first
        // lap, while jump mode sits on every mark (v1.0.46 F2).
        val wrappedEndpoint = loopWrapArrivalMark(
            disguise.endMode, state.distanceMeters, next, total, points.size
        )
        val crossed = if (markDistances != null) {
            if (state.reversed) {
                crossedMarkIndexReversed(state.distanceMeters, next, markDistances)
            } else {
                crossedMarkIndex(state.distanceMeters, next, markDistances)
            }
        } else if (state.reversed) {
            crossedStopIndexReversed(state.distanceMeters, next, points)
        } else {
            crossedStopIndex(state.distanceMeters, next, points)
        }
        val endpoint = when {
            turnedAtEnd -> points.size - 1
            turnedAtStart -> 0
            wrappedEndpoint >= 0 -> wrappedEndpoint
            else -> -1
        }
        if ((crossed >= 0 || endpoint >= 0) && disguise.dwellSeconds > 0 &&
            // A turn back onto the mark just dwelled on
            // (v1.1.3 F1): the same-spot arrival left the
            // direction untouched, so the bounce at the end
            // would sit on it a second time. Skip this
            // dwell and keep walking — the step below
            // already has the turned-around direction.
            !skipTurnDwellAtSameMark(state.index, endpoint, state.dwellUntilMillis)
        ) {
            // Reached a mark: sit on it for the dwell seconds.
            val stopIndex = if (endpoint >= 0) endpoint else crossed
            val atStop = if (endpoint >= 0) {
                // The last mark sits at the end of the path, the
                // first mark at 0 — ping-pong turns and the loop
                // wrap both land on one of the two ends.
                if (endpoint == points.size - 1) total else 0.0
            } else if (markDistances != null) {
                markDistances[crossed]
            } else {
                cumulativeDistanceToIndex(points, crossed)
            }
            val legSpeed = effectiveSpeedMps(
                disguise.speedMps,
                disguise.speedJitterEnabled, marksRandom
            )
            val updated = state.copy(
                distanceMeters = atStop,
                index = stopIndex,
                dwellUntilMillis = now + disguise.dwellSeconds * 1000L,
                legSpeedMps = legSpeed,
                reversed = nextReversed
            )
            marksWalk = updated
            point = fed(points[stopIndex])
            feed(point)
            setMarksStatics(true, state.name, points, point, stopIndex, atStop, total, legSpeed, MOVE_SMOOTH, nextReversed, disguise.cornerArc)
            persistMarksProgress(nowElapsed)
            updateNotification()
            handler.postDelayed(feedTask, 1000L)
            return
        }
        var legSpeed = state.legSpeedMps
        if (crossed >= 0) {
            // Crossed a mark with no dwell: re-roll the leg speed.
            legSpeed = effectiveSpeedMps(
                disguise.speedMps,
                disguise.speedJitterEnabled, marksRandom
            )
        }
        val headingFor = if (markDistances != null) {
            headingMarkIndex(markDistances, next, nextReversed)
        } else if (nextReversed) {
            (stationIndexWhenReversing(points, next) - 1).coerceIn(0, points.size - 1)
        } else {
            (stationIndexAtDistance(points, next) - 1).coerceIn(0, points.size - 1)
        }
        val updated = state.copy(
            distanceMeters = next,
            index = headingFor,
            dwellUntilMillis = 0L,
            legSpeedMps = legSpeed,
            reversed = nextReversed
        )
        marksWalk = updated
        point = fed(pointAlongRoute(pathPoints, next) ?: points.last())
        feed(point)
        setMarksStatics(true, state.name, points, point, headingFor, next, total, legSpeed, MOVE_SMOOTH, nextReversed, disguise.cornerArc)
        persistMarksProgress(nowElapsed)
        updateNotification()
        handler.postDelayed(feedTask, 1000L)
    }

    /** Keep the persisted marks walk fresh (at most every 5 s). */
    private fun persistMarksProgress(nowElapsed: Long) {
        if (nowElapsed - lastPersistElapsed < 5_000) return
        lastPersistElapsed = nowElapsed
        val state = marksWalk ?: return
        Prefs(this).saveActiveMarksWalk(state)
    }

    private fun clearMarksState() {
        marksWalk = null
        marksTriggerDistances = null
        marksNameStr = ""
        setMarksStatics(false, null, emptyList(), null, 0, 0.0, 0.0, 0.0, MOVE_SMOOTH)
        Prefs(this).saveActiveMarksWalk(null)
    }

    /** The marks walk reached its last mark (not looping). */
    private fun finishMarks() {
        // The mock window closes here (v1.0.35).
        Prefs(this).closeMockWindow()
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        hideFloatBall()
        clearPauseState()
        Prefs(this).feedWasRunning = false
        val name = marksNameStr
        clearMarksState()
        Prefs(this).autoStopAtMillis = 0L
        stopForeground(STOP_FOREGROUND_REMOVE)
        postTimerNotification(
            this,
            getString(R.string.marks_finished_title),
            getString(R.string.marks_finished, name)
        )
        Toast.makeText(
            this,
            getString(R.string.marks_finished, name),
            Toast.LENGTH_SHORT
        ).show()
        stopSelf()
    }

    private fun clearRouteState() {
        routeStops = null
        routeDistance = 0.0
        routeTotal = 0.0
        routeSpeed = 0.0
        routeEndMode = END_STOP
        routeGoingBack = false
        MockService.routeReversed = false
        routeId = ""
        routeNameStr = ""
        lastTickElapsed = 0L
        lastPersistElapsed = 0L
        setRouteStatics(false, null, emptyList(), null, 0.0, 0.0, 0.0)
        Prefs(this).saveActiveRouteWalk(null)
    }

    /**
     * Shared start path for a single point: manual start,
     * timer start, boot resume and a START_STICKY restart all
     * come through here, so the persisted record and the
     * notification can never drift apart.
     */
    private fun startPointInternal(
        newPoint: LocationPoint,
        startedAt: Long,
        name: String? = null
    ) {
        // A mock window opens here (v1.0.35): AppOps accesses
        // inside it are attributed to mock location.
        Prefs(this).openMockWindow()
        // A stale, already-past auto-stop time (left behind
        // by a reboot, see sanitizeAutoStopMillis) must never
        // be carried into a fresh feed: the first feed tick
        // would stop it at once.
        Prefs(this).autoStopAtMillis = sanitizeAutoStopMillis(
            Prefs(this).autoStopAtMillis, System.currentTimeMillis()
        )
        point = newPoint
        feedStartedAtMillis = startedAt
        lastNotifiedMinute = -1
        tickCount = 0
        intervalSeconds = Prefs(this).intervalSeconds.coerceIn(5, 10)
        clearRouteState()
        clearMarksState()
        lastSavedAutoStop = Prefs(this).autoStopAtMillis
        Prefs(this).saveActiveMock(
            ActiveMock(point.latitude, point.longitude, startedAt, lastSavedAutoStop)
        )
        // Last connected (v1.0.32 F1): remember what was
        // connected to, so a feed that dies later can be
        // shown again and restarted with one tap. A restart
        // of the same point keeps the name it was started
        // with; a move to another point takes the new name.
        Prefs(this).saveLastConnected(
            mergeLastConnectedPoint(Prefs(this).lastConnected(), point, name)
        )
        Prefs(this).saveLastPoint(point)
        // startForeground() throws SecurityException without a
        // location permission (Android 12+). The UI asks first,
        // but if it ever gets here without one, fail soft: the
        // outer try/catch stops the service, no crash.
        startForeground(NOTIFICATION_ID, buildNotification())
        recordMockFeedResult(MockManager.start(this, point))
        isRunning = true
        cancelStoppedFeedNotifications(this)
        Prefs(this).feedWasRunning = true
        handler.removeCallbacks(feedTask)
        handler.post(feedTask)
        clearPauseState()
        updateFloatBall()
    }

    /** Shared start path for a route walk, same idea. */
    private fun startRouteInternal(
        stops: List<LocationPoint>,
        speed: Double,
        endMode: String,
        routeId: String,
        name: String,
        distanceMeters: Double,
        reversed: Boolean = false,
        // The feed's true start (v1.0.21 F5): a fresh start
        // passes now; a resume passes the record's startedAt,
        // so "connected for" does not reset on every restart
        // the way the marks path already does it.
        startedAt: Long = System.currentTimeMillis()
    ) {
        // A mock window opens here (v1.0.35): AppOps accesses
        // inside it are attributed to mock location.
        Prefs(this).openMockWindow()
        Prefs(this).autoStopAtMillis = sanitizeAutoStopMillis(
            Prefs(this).autoStopAtMillis, System.currentTimeMillis()
        )
        routeStops = stops
        routeTotal = routeLengthMeters(stops)
        routeDistance = distanceMeters.coerceIn(0.0, routeTotal)
        routeSpeed = speed
        routeEndMode = endMode
        routeGoingBack = reversed
        MockService.routeReversed = reversed
        this.routeId = routeId
        routeNameStr = name
        point = pointAlongRoute(stops, routeDistance) ?: stops.first()
        feedStartedAtMillis = startedAt
        lastNotifiedMinute = -1
        tickCount = 0
        intervalSeconds = Prefs(this).intervalSeconds.coerceIn(5, 10)
        lastTickElapsed = SystemClock.elapsedRealtime()
        lastPersistElapsed = lastTickElapsed
        Prefs(this).saveActiveMock(null)
        clearMarksState()
        Prefs(this).saveActiveRouteWalk(
            RouteWalkState(
                routeId, name, stops, routeDistance,
                speed, endMode, reversed, startedAt
            )
        )
        // Last connected (v1.0.32 F1): same idea as the
        // single point — the record survives the feed
        // dying, so re-entry can show it and restart it.
        Prefs(this).saveLastConnected(
            LastConnectedRecord(
                kind = LAST_CONNECTED_ROUTE,
                name = name.takeIf { it.isNotEmpty() },
                id = routeId,
                points = stops,
                speedMps = speed,
                endMode = endMode,
                disguise = DisguiseSettings()
            )
        )
        Prefs(this).saveLastPoint(stops.first())
        startForeground(NOTIFICATION_ID, buildNotification())
        recordMockFeedResult(MockManager.start(this, point))
        setRouteStatics(true, name, stops, point, routeDistance, routeTotal, speed)
        isRunning = true
        cancelStoppedFeedNotifications(this)
        Prefs(this).feedWasRunning = true
        handler.removeCallbacks(feedTask)
        handler.post(feedTask)
        clearPauseState()
        updateFloatBall()
    }

    /** Shared start path for a multi-mark walk, same idea. */
    private fun startMarksInternal(
        points: List<LocationPoint>,
        disguise: DisguiseSettings,
        templateId: String,
        name: String,
        distanceMeters: Double,
        index: Int,
        dwellUntilMillis: Long,
        startedAt: Long,
        reversed: Boolean = false
    ) {
        // A mock window opens here (v1.0.35): AppOps accesses
        // inside it are attributed to mock location.
        Prefs(this).openMockWindow()
        Prefs(this).autoStopAtMillis = sanitizeAutoStopMillis(
            Prefs(this).autoStopAtMillis, System.currentTimeMillis()
        )
        val pathPoints = if (disguise.cornerArc) smoothedMarksPath(points) else points
        val total = routeLengthMeters(pathPoints)
        // The per-mark trigger distances for a rounded walk;
        // the step code reads this table, never recomputing
        // it mid-walk. A resume comes through here too, so a
        // killed service picks the table back up.
        marksTriggerDistances =
            if (disguise.cornerArc) smoothedMarkDistances(points) else null
        val legSpeed = effectiveSpeedMps(
            disguise.speedMps,
            disguise.speedJitterEnabled, marksRandom
        )
        // Start by sitting on the first mark for the dwell
        // seconds, unless a resume hands back a live dwell.
        val dwellUntil = if (dwellUntilMillis > 0) {
            dwellUntilMillis
        } else if (disguise.dwellSeconds > 0) {
            System.currentTimeMillis() + disguise.dwellSeconds * 1000L
        } else {
            0L
        }
        val state = MarksWalkState(
            templateId, name, points, disguise,
            distanceMeters.coerceIn(0.0, total),
            index.coerceIn(0, points.size - 1),
            dwellUntil, legSpeed, reversed, startedAt
        )
        marksWalk = state
        marksNameStr = name
        point = points[state.index]
        feedStartedAtMillis = startedAt
        lastNotifiedMinute = -1
        tickCount = 0
        intervalSeconds = Prefs(this).intervalSeconds.coerceIn(5, 10)
        lastTickElapsed = SystemClock.elapsedRealtime()
        lastPersistElapsed = lastTickElapsed
        clearRouteState()
        Prefs(this).saveActiveMock(null)
        Prefs(this).saveActiveMarksWalk(state)
        // Last connected (v1.0.32 F1): same idea as the
        // single point — the record survives the feed
        // dying, so re-entry can show it and restart it.
        Prefs(this).saveLastConnected(
            LastConnectedRecord(
                kind = LAST_CONNECTED_MARKS,
                name = name.takeIf { it.isNotEmpty() },
                id = templateId,
                points = points,
                speedMps = disguise.speedMps,
                endMode = disguise.endMode,
                disguise = disguise
            )
        )
        Prefs(this).saveLastPoint(points.first())
        startForeground(NOTIFICATION_ID, buildNotification())
        recordMockFeedResult(MockManager.start(this, point))
        setMarksStatics(
            true, name, points, point, state.index,
            state.distanceMeters, total, legSpeed, disguise.moveMode,
            reversed, disguise.cornerArc
        )
        isRunning = true
        cancelStoppedFeedNotifications(this)
        Prefs(this).feedWasRunning = true
        handler.removeCallbacks(feedTask)
        handler.post(feedTask)
        clearPauseState()
        updateFloatBall()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_START -> {
                    val lat = intent.getDoubleExtra(EXTRA_LAT, Prefs.DEFAULT_LATITUDE)
                    val lon = intent.getDoubleExtra(EXTRA_LON, Prefs.DEFAULT_LONGITUDE)
                    startPointInternal(
                        LocationPoint(lat, lon),
                        intent.getLongExtra(EXTRA_STARTED_AT, System.currentTimeMillis()),
                        intent.getStringExtra(EXTRA_POINT_NAME)
                    )
                }
                ACTION_START_ROUTE -> {
                    val stops = decodeStops(intent.getStringExtra(EXTRA_STOPS_JSON) ?: "[]")
                    val speed = intent.getDoubleExtra(EXTRA_SPEED_MPS, 0.0)
                    if (stops.size < MIN_ROUTE_STOPS || speed <= 0) {
                        stopSelf()
                        return START_STICKY
                    }
                    val endMode = intent.getStringExtra(EXTRA_END_MODE)
                        ?.takeIf { isValidEndMode(it) }
                        ?: if (intent.getBooleanExtra(EXTRA_LOOP, false)) END_LOOP else END_STOP
                    startRouteInternal(
                        stops, speed, endMode,
                        intent.getStringExtra(EXTRA_ROUTE_ID) ?: "",
                        intent.getStringExtra(EXTRA_ROUTE_NAME) ?: "",
                        intent.getDoubleExtra(EXTRA_DISTANCE_METERS, 0.0),
                        intent.getBooleanExtra(EXTRA_REVERSED, false),
                        intent.getLongExtra(EXTRA_STARTED_AT, System.currentTimeMillis())
                    )
                }
                ACTION_START_MARKS -> {
                    val points = decodeStops(
                        intent.getStringExtra(EXTRA_MARKS_POINTS_JSON) ?: "[]"
                    )
                    val disguise = DisguiseSettings.fromJsonString(
                        intent.getStringExtra(EXTRA_DISGUISE_JSON) ?: "{}"
                    )
                    if (points.isEmpty() || !isValidSpeedMps(disguise.speedMps)) {
                        stopSelf()
                        return START_STICKY
                    }
                    startMarksInternal(
                        points, disguise,
                        intent.getStringExtra(EXTRA_MARKS_ID) ?: "draft",
                        intent.getStringExtra(EXTRA_MARKS_NAME) ?: "",
                        intent.getDoubleExtra(EXTRA_MARKS_DISTANCE, 0.0),
                        intent.getIntExtra(EXTRA_MARKS_INDEX, 0),
                        intent.getLongExtra(EXTRA_MARKS_DWELL_UNTIL, 0L),
                        intent.getLongExtra(EXTRA_STARTED_AT, System.currentTimeMillis()),
                        intent.getBooleanExtra(EXTRA_REVERSED, false)
                    )
                }
                ACTION_STOP -> {
                    stopInternal(auto = false)
                }
                ACTION_REFRESH_BALL -> {
                    // v1.0.43 F1: the ball switch in Settings
                    // pokes the running service so the ball
                    // shows / hides at once instead of waiting
                    // for the next feed tick. updateFloatBall
                    // re-reads prefs.floatBallEnabled itself
                    // and hides when the service is not
                    // running, so nothing else is needed here.
                    updateFloatBall()
                }
                // A START_STICKY restart arrives with a null
                // intent. If a feed was in progress — a route
                // walk or a single point — pick it up where it
                // left off; the persisted record is at most a
                // few seconds stale. Nothing persisted means
                // the user stopped it, so stop right away
                // instead of waiting out the foreground-service
                // timeout.
                else -> {
                    val prefs = Prefs(this)
                    val decision = resumeDecision(
                        prefs.activeMock(),
                        prefs.activeRouteWalk(),
                        System.currentTimeMillis(),
                        prefs.autoStopAtMillis,
                        prefs.activeMarksWalk()
                    )
                    when {
                        decision is ResumeDecision.ResumePoint &&
                            MockManager.isMockAppSelected(this) &&
                            hasLocationPermission(this) -> {
                            val startedAt = prefs.activeMock()?.startedAtMillis
                                ?: System.currentTimeMillis()
                            startPointInternal(decision.point, startedAt)
                        }
                        decision is ResumeDecision.ResumeMarks &&
                            MockManager.isMockAppSelected(this) &&
                            hasLocationPermission(this) -> {
                            val walk = decision.walk
                            startMarksInternal(
                                walk.points, walk.disguise, walk.templateId,
                                walk.name, walk.distanceMeters, walk.index,
                                walk.dwellUntilMillis, walk.startedAt, walk.reversed
                            )
                        }
                        decision is ResumeDecision.ResumeRoute &&
                            MockManager.isMockAppSelected(this) &&
                            hasLocationPermission(this) -> {
                            val walk = decision.walk
                            startRouteInternal(
                                walk.stops, walk.speedMps, walk.endMode,
                                walk.routeId, walk.name, walk.distanceMeters, walk.reversed,
                                walk.startedAt
                            )
                        }
                        decision is ResumeDecision.None -> {
                            prefs.saveActiveMock(null)
                            prefs.saveActiveRouteWalk(null)
                            prefs.saveActiveMarksWalk(null)
                            prefs.autoStopAtMillis = 0L
                            prefs.feedWasRunning = false
                            stopSelf()
                        }
                        else -> {
                            // A record exists but a gate closed
                            // under it while the service was
                            // dead: clear it and say why, so
                            // the feed does not die silently.
                            val noMock = !MockManager.isMockAppSelected(this)
                            // Audit (v1.0.11 F4): the resume
                            // the system tried died on a gate.
                            prefs.recordPermissionGateEvent(
                                if (noMock) AUDIT_GATE_MOCK_MISSING
                                else AUDIT_GATE_LOCATION_MISSING,
                                AUDIT_TRIGGER_RESUME
                            )
                            prefs.saveActiveMock(null)
                            prefs.saveActiveRouteWalk(null)
                            prefs.saveActiveMarksWalk(null)
                            prefs.autoStopAtMillis = 0L
                            prefs.feedWasRunning = false
                            postTimerNotification(
                                this,
                                getString(R.string.background_stopped_title),
                                if (noMock) {
                                    getString(R.string.background_stopped_no_mock)
                                } else {
                                    getString(R.string.background_stopped_no_permission)
                                },
                                // No auto-dismiss (v1.0.44 F1):
                                // same event as the watchdog stop
                                // above — the feed died because a
                                // gate closed, not because the user
                                // asked it to. Own notification id
                                // (v1.0.57 F1): a timer firing
                                // later must not replace it.
                                timeoutAfterMillis = null,
                                notificationId = WATCHDOG_NOTIFICATION_ID
                            )
                            stopSelf()
                        }
                    }
                }
            }
        } catch (_: Exception) {
            handler.removeCallbacks(feedTask)
            clearRouteState()
            clearMarksState()
            Prefs(this).saveActiveMock(null)
            // The feed never started: a stop time left behind
            // here would kill the next feed on its first tick.
            Prefs(this).autoStopAtMillis = 0L
            Prefs(this).feedWasRunning = false
            isRunning = false
        hideFloatBall()
        clearPauseState()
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
        // The mock window closes here (v1.0.35); idempotent,
        // so a service killed mid-feed still closes it.
        Prefs(this).closeMockWindow()
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        hideFloatBall()
        clearPauseState()
        routeReversed = false
        marksReversed = false
        marksCornerArc = false
        setRouteStatics(false, null, emptyList(), null, 0.0, 0.0, 0.0)
        setMarksStatics(false, null, emptyList(), null, 0, 0.0, 0.0, 0.0, MOVE_SMOOTH)
        super.onDestroy()
    }

    /**
     * Shared stop path for a manual stop and for the
     * auto-stop timer. The auto path clears the stored stop
     * time and tells the user it fired.
     */
    private fun stopInternal(auto: Boolean) {
        // The mock window closes here (v1.0.35).
        Prefs(this).closeMockWindow()
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        hideFloatBall()
        clearPauseState()
        Prefs(this).feedWasRunning = false
        clearRouteState()
        clearMarksState()
        Prefs(this).saveActiveMock(null)
        // Every stop clears the auto-stop time, not just
        // the auto stop itself: a stale, already-past time
        // would kill the next feed on its first tick.
        Prefs(this).autoStopAtMillis = 0L
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (auto) {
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
        // The mock window closes here (v1.0.35).
        Prefs(this).closeMockWindow()
        handler.removeCallbacks(feedTask)
        MockManager.stop(this)
        isRunning = false
        hideFloatBall()
        clearPauseState()
        Prefs(this).feedWasRunning = false
        val name = routeNameStr
        clearRouteState()
        Prefs(this).autoStopAtMillis = 0L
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
        // New channel (v1.0.59): IMPORTANCE_DEFAULT so the
        // icon shows in the status bar and the notification
        // sits outside the silent section — the old LOW
        // channel hid it after swiping the app away. The old
        // channel cannot be re-graded in place, so it is
        // deleted here, before the new one is created;
        // deleting an already-deleted channel is a no-op,
        // so doing it on every build is safe. setSound
        // (null, null): show the icon, but never ping on
        // the every-second updates.
        manager.deleteNotificationChannel(FEED_CHANNEL_OLD_ID)
        val channel = NotificationChannel(
            FEED_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            FEED_CHANNEL_IMPORTANCE
        ).apply {
            setSound(null, null)
        }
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
        val text = if (marksWalk != null) {
            val walk = marksWalk!!
            getString(R.string.notification_marks, marksNameStr, walk.index + 1, walk.points.size)
        } else if (routeStops != null) {
            val station = if (routeReversed) {
                stationIndexWhenReversing(routeStops!!, routeDistance)
            } else {
                stationIndexAtDistance(routeStops!!, routeDistance)
            }
            getString(R.string.notification_route, routeNameStr, station, routeStops!!.size)
        } else {
            val minutes = feedMinutes(feedStartedAtMillis, System.currentTimeMillis())
            if (minutes > 0) {
                getString(R.string.notification_mocking, formatPoint(point), minutes)
            } else {
                formatPoint(point)
            }
        }
        // Paused (v1.0.7 F6): say so up front, so the
        // notification never pretends the feed is live.
        val displayText = if (paused) {
            getString(R.string.float_ball_paused) + " · " + text
        } else {
            text
        }
        return NotificationCompat.Builder(this, FEED_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(displayText)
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
