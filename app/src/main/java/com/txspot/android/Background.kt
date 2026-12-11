package com.txspot.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/** What the app should do about a persisted feed, if anything. */
sealed interface ResumeDecision {
    data object None : ResumeDecision
    data class ResumePoint(val point: LocationPoint) : ResumeDecision
    data class ResumeRoute(val walk: RouteWalkState) : ResumeDecision
    data class ResumeMarks(val walk: MarksWalkState) : ResumeDecision
}

/**
 * Pure: decide whether a persisted feed may resume. The
 * valid record that started most recently wins — a feed
 * switch writes the new record after clearing the old
 * ones, and the writes are separate SharedPreferences
 * apply() calls, so a process killed mid-switch can leave
 * one new record and one stale old record on disk (v1.1.45
 * L3). The newest start is the user's last intent, so it
 * wins; the old kind order (marks > route > point) only
 * breaks ties, for records stamped at the same instant.
 * An expired auto-stop blocks all three. The boot switch
 * (autoResumeOnBoot) is checked at the call site
 * (BootReceiver) only — a service restarted by the system
 * while the phone is on resumes from the record alone,
 * without consulting it.
 */
fun resumeDecision(
    activeMock: ActiveMock?,
    activeWalk: RouteWalkState?,
    now: Long,
    autoStopAtMillis: Long,
    activeMarksWalk: MarksWalkState? = null
): ResumeDecision {
    if (autoStopAtMillis > 0 && now >= autoStopAtMillis) return ResumeDecision.None
    // (startedAt, kind rank, decision): newest wins, ties
    // keep the old kind order.
    val candidates = listOfNotNull(
        activeMarksWalk?.takeIf { it.points.isNotEmpty() }?.let {
            Triple(it.startedAt, 2, ResumeDecision.ResumeMarks(it) as ResumeDecision)
        },
        activeWalk?.takeIf { it.stops.size >= MIN_ROUTE_STOPS }?.let {
            Triple(it.startedAt, 1, ResumeDecision.ResumeRoute(it) as ResumeDecision)
        },
        activeMock?.let {
            Triple(
                it.startedAtMillis, 0,
                ResumeDecision.ResumePoint(
                    LocationPoint(it.latitude, it.longitude)
                ) as ResumeDecision
            )
        }
    )
    return candidates.maxWithOrNull(
        compareBy({ it.first }, { it.second })
    )?.third ?: ResumeDecision.None
}

/** Whole minutes fed so far, rounded down. 0 in the first minute. */
fun feedMinutes(startedAtMillis: Long, now: Long): Int {
    val elapsed = now - startedAtMillis
    if (elapsed <= 0) return 0
    return (elapsed / 60_000).toInt()
}

/**
 * Pure: an auto-stop time that already passed is dead —
 * treat it as "no auto-stop set". A stored time only
 * survives a reboot or a killed service when it is still
 * in the future; without this, a feed started after a
 * reboot would read the stale time and stop itself on its
 * first tick (the v0.7.0 F1 class, one path left open).
 */
fun sanitizeAutoStopMillis(stored: Long, now: Long): Long =
    if (stored > 0 && stored <= now) 0L else stored

/**
 * Pure: has a single-point feed that the home screen still
 * shows as running actually ended on its own (auto-stop,
 * watchdog, a timer stop)? The 3-second grace covers the
 * gap between the Start tap and the service reporting
 * itself running, so a fresh start is never cleared by
 * mistake. A future start time never clears either.
 */
fun shouldClearStaleMocking(isRunning: Boolean, startedAtMillis: Long, now: Long): Boolean {
    if (isRunning) return false
    return now - startedAtMillis > 3_000
}

/** True when the system battery optimization ignores this app. */
fun isBatteryWhitelisted(context: Context): Boolean {
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return power.isIgnoringBatteryOptimizations(context.packageName)
}

/**
 * The system page that lets the user put this app on the
 * battery-optimization whitelist. Falls back to the general
 * whitelist settings page on vendors that do not resolve the
 * direct request.
 */
fun batteryWhitelistIntent(context: Context): Intent {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:${context.packageName}")
    }
    return if (direct.resolveActivity(context.packageManager) != null) {
        direct
    } else {
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    }
}

/** What a resume attempt came back with (v1.0.6). */
sealed interface ResumeOutcome {
    /** A feed is running again; the value is its start time. */
    data class Resumed(val startedAtMillis: Long) : ResumeOutcome

    /** No record, or the auto-stop already passed: nothing to resume. */
    data object NothingToResume : ResumeOutcome

    /** A gate closed after the feed died: the record is kept, */
    data class GatesClosed(val gates: ClosedResumeGates) : ResumeOutcome

    /** Starting the service threw. */
    data object Failed : ResumeOutcome
}

/**
 * Bring a persisted feed back, if the service is not already
 * running. Never throws, never starts a feed the user stopped
 * (a stopped feed leaves no record behind). When a gate is
 * closed the record is left alone — fix the gate and the same
 * feed can still resume — and the caller learns which gate
 * (v1.0.6: the old version only said "failed", so the home
 * screen could only show a toast).
 */
fun resumeFeedDetailed(context: Context): ResumeOutcome {
    if (MockService.isRunning) return ResumeOutcome.NothingToResume
    val prefs = Prefs(context)
    val decision = resumeDecision(
        prefs.activeMock(),
        prefs.activeRouteWalk(),
        System.currentTimeMillis(),
        prefs.autoStopAtMillis,
        prefs.activeMarksWalk()
    )
    val gates = closedResumeGates(
        MockManager.isMockAppSelected(context), hasLocationPermission(context)
    )
    if (gates != null) return ResumeOutcome.GatesClosed(gates)
    return try {
        when (decision) {
            is ResumeDecision.ResumePoint -> {
                val startedAt = prefs.activeMock()?.startedAtMillis
                    ?: System.currentTimeMillis()
                MockService.start(context, decision.point, startedAt)
                val started = prefs.activeMock()?.startedAtMillis
                if (started != null) ResumeOutcome.Resumed(started)
                else ResumeOutcome.Failed
            }
            is ResumeDecision.ResumeRoute -> {
                val walk = decision.walk
                MockService.startRoute(
                    context, walk.routeId, walk.name, walk.stops,
                    walk.speedMps, walk.endMode, walk.distanceMeters,
                    walk.reversed, walk.startedAt
                )
                ResumeOutcome.Resumed(walk.startedAt)
            }
            is ResumeDecision.ResumeMarks -> {
                val walk = decision.walk
                MockService.startMarks(
                    context, walk.templateId, walk.name, walk.points,
                    walk.disguise, walk.distanceMeters, walk.index,
                    walk.dwellUntilMillis, walk.startedAt, walk.reversed
                )
                ResumeOutcome.Resumed(walk.startedAt)
            }
            ResumeDecision.None -> {
                // Nothing to resume: drop the stale records
                // and any expired auto-stop time, so the next
                // manual start does not trip over them.
                prefs.saveActiveMock(null)
                prefs.saveActiveRouteWalk(null)
                prefs.saveActiveMarksWalk(null)
                prefs.autoStopAtMillis = 0L
                ResumeOutcome.NothingToResume
            }
        }
    } catch (_: Exception) {
        ResumeOutcome.Failed
    }
}
