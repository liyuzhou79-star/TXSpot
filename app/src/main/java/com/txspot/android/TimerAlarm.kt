package com.txspot.android

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

private const val TIMER_CHANNEL_ID = "timers"
private const val TIMER_NOTIFICATION_ID = 2
private const val FEED_DIED_NOTIFICATION_ID = 3

/**
 * The watchdog "feed stopped" notice lives on its own id
 * (v1.0.57 F1): it must stay in the shade until the user
 * taps it, but every timer ping used to post to the same
 * id 2 — one timer firing later replaced the persistent
 * notice, and 15 seconds after that even the ping was
 * gone, leaving no trace of why the feed stopped.
 */
const val WATCHDOG_NOTIFICATION_ID = 4

/** MainActivity intent extra: resume the last feed config. */
const val EXTRA_RESUME_LAST = "resume_last"
const val ACTION_FEED_DIED_DISMISS = "com.txspot.android.FEED_DIED_DISMISS"

/**
 * The alarm side of timers: scheduling with AlarmManager,
 * firing from a BroadcastReceiver, and the "timer" notification
 * channel that tells the user a timer went off.
 *
 * Firing works with the app closed: an exact alarm puts the
 * app on the temporary allowlist for starting a foreground
 * service, which is the documented route for alarm-driven
 * foreground services. Every step here is wrapped so a
 * timer can never crash the app — the worst case is a
 * notification that says why it did not start.
 */
object TimerScheduler {

    const val ACTION_TIMER_FIRE = "com.txspot.android.TIMER_FIRE"
    const val EXTRA_TIMER_ID = "timer_id"

    private fun timerIntent(context: Context, timer: MockTimer): Intent =
        Intent(context, TimerReceiver::class.java).apply {
            action = ACTION_TIMER_FIRE
            putExtra(EXTRA_TIMER_ID, timer.id)
        }

    private fun pendingIntent(context: Context, timer: MockTimer): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            timer.id.hashCode(),
            timerIntent(context, timer),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /**
     * True when an alarm for this timer is currently in
     * AlarmManager. FLAG_NO_CREATE only looks it up, never
     * creates one — and extras do not take part in the
     * match, so the lookup intent needs no extra either.
     */
    fun isScheduled(context: Context, timer: MockTimer): Boolean {
        val existing = PendingIntent.getBroadcast(
            context,
            timer.id.hashCode(),
            timerIntent(context, timer),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        return existing != null
    }

    /**
     * Re-arm only the timers whose alarm is missing (v1.0.54
     * F2). A force-stop wipes every alarm and revoking the
     * exact-alarm grant cancels the exact ones, while the
     * switches in the list stay on — without a re-arm the
     * timers would never fire again until the user edits
     * one. Already-scheduled alarms are left alone on
     * purpose: cancelling and re-scheduling them could push
     * an alarm that is already pending (e.g. held back a
     * few seconds by Doze) to its next day.
     */
    fun rearmMissing(context: Context) {
        val prefs = Prefs(context)
        prefs.timers().forEach { timer ->
            if (timer.enabled && !isScheduled(context, timer)) {
                scheduleOne(context, timer)
            }
        }
    }

    fun scheduleOne(context: Context, timer: MockTimer) {
        if (!timer.enabled) return
        val fireAt = nextFireMillis(timer, System.currentTimeMillis())
        if (fireAt <= 0) return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (canScheduleExactAlarms(context)) {
                alarm.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, fireAt, pendingIntent(context, timer)
                )
            } else {
                // No exact-alarm grant: inexact, may be a few
                // minutes late. The settings page says so.
                alarm.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, fireAt, pendingIntent(context, timer)
                )
            }
        } catch (_: Exception) {
            // A timer that cannot be scheduled must not crash.
        }
    }

    fun cancelOne(context: Context, timer: MockTimer) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            alarm.cancel(pendingIntent(context, timer))
        } catch (_: Exception) {
        }
    }

    /** Cancel everything, then re-schedule the enabled timers. */
    fun scheduleAll(context: Context) {
        val prefs = Prefs(context)
        val timers = prefs.timers()
        timers.forEach { cancelOne(context, it) }
        timers.forEach { scheduleOne(context, it) }
    }

    /**
     * Re-schedule one timer only (v1.0.62 F2): cancelling
     * and re-scheduling every alarm, the way scheduleAll
     * does, can push a daily timer whose alarm is already
     * pending delivery (held back a few seconds by Doze)
     * to its next day — its fire time already passed, so
     * scheduleOne rolls it to tomorrow and it never fires
     * today. The timer list only ever changes one timer at
     * a time, so persist() has no reason to touch the
     * others. scheduleAll stays for the callers that
     * genuinely need a full re-arm (boot / timezone /
     * clock-set / backup import).
     */
    fun rescheduleOne(context: Context, timer: MockTimer) {
        cancelOne(context, timer)
        scheduleOne(context, timer)
    }
}

/** True on Android 11 and below (no separate grant exists). */
fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return alarm.canScheduleExactAlarms()
}

private fun ensureTimerChannel(context: Context): NotificationManager {
    val manager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = NotificationChannel(
        TIMER_CHANNEL_ID,
        context.getString(R.string.timer_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT
    )
    manager.createNotificationChannel(channel)
    return manager
}

/**
 * One short notification on the "timers" channel.
 * Most callers want the 15-second auto-dismiss (a timer
 * ping is transient). The watchdog stop passes null: a
 * feed that died without being asked to is not transient
 * — the user may be in another app and only check the
 * phone minutes later, and this is the one place that
 * says why it stopped (v1.0.44 F1). The watchdog callers
 * also pass their own notification id (v1.0.57 F1), so a
 * later timer ping cannot replace this notice.
 */
fun postTimerNotification(
    context: Context,
    title: String,
    text: String,
    timeoutAfterMillis: Long? = 15_000L,
    notificationId: Int = TIMER_NOTIFICATION_ID
) {
    try {
        val manager = ensureTimerChannel(context)
        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(context, TIMER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
        if (timeoutAfterMillis != null) {
            builder.setTimeoutAfter(timeoutAfterMillis)
        }
        manager.notify(notificationId, builder.build())
    } catch (_: Exception) {
    }
}

/**
 * Switch off one-off timers whose fire time already passed
 * (v1.0.46 F1b). AlarmManager drops a missed RTC alarm and
 * scheduleOne() will not re-arm it, so the switch would stay
 * on in the list while the timer can never fire again — the
 * same "spent" state the receiver gives a one-off after it
 * fires. Only the boot / timezone / clock-set receiver calls
 * this, and MainActivity on launch (v1.0.54 F2):
 * scheduleAll() itself must not, or a timer switched on in
 * the UI would turn itself off under the "switched on" toast.
 *
 * A timer whose alarm is still pending is left alone
 * (v1.0.54 F2b): its fire time may have passed while the
 * delivery is held back a few seconds by Doze, and
 * switching it off here would make the receiver drop the
 * firing when it arrives. The receiver switches a one-off
 * off when it fires, so the pending one sorts itself out.
 * Daily timers roll to tomorrow and are never expired.
 */
fun disableExpiredOneOffTimers(context: Context) {
    val prefs = Prefs(context)
    val now = System.currentTimeMillis()
    val timers = prefs.timers()
    var changed = false
    val updated = timers.map { timer ->
        if (!timer.repeatDaily && timer.enabled && nextFireMillis(timer, now) < 0 &&
            !TimerScheduler.isScheduled(context, timer)
        ) {
            changed = true
            timer.copy(enabled = false)
        } else {
            timer
        }
    }
    if (changed) prefs.saveTimers(updated)
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        try {
            val id = intent?.getStringExtra(TimerScheduler.EXTRA_TIMER_ID) ?: return
            val prefs = Prefs(context)
            val timer = prefs.timers().firstOrNull { it.id == id } ?: return
            if (!timer.enabled) return

            // A one-off timer is spent after it fires: switch it
            // off and leave it in the list so the user can see
            // what happened and switch it back on.
            if (!timer.repeatDaily) {
                prefs.saveTimers(
                    replaceMockTimer(prefs.timers(), timer.copy(enabled = false))
                )
            }

            // An exact alarm fires once: a daily timer has to
            // be re-armed for tomorrow. Re-arm FIRST, before
            // the gate checks below — the old code only
            // re-armed at the bottom, past the early returns,
            // so a day the gates were closed killed the timer
            // for good (v1.0.6 F4). A one-off timer is spent
            // (switched off above, and repeatDaily is false
            // for it), so this never touches it.
            if (needsRearmAfterFire(timer)) {
                TimerScheduler.scheduleOne(context, timer)
            }

            if (timer.isStart) {
                if (!MockManager.isMockAppSelected(context)) {
                    // Audit (v1.0.11 F4): the timer fired and
                    // died on the mock-app gate.
                    prefs.recordPermissionGateEvent(
                        AUDIT_GATE_MOCK_MISSING, AUDIT_TRIGGER_TIMER
                    )
                    postTimerNotification(
                        context,
                        context.getString(R.string.timer_start_failed_title),
                        context.getString(R.string.timer_start_failed_no_mock)
                    )
                    return
                }
                if (!hasLocationPermission(context)) {
                    // Audit (v1.0.11 F4): the timer fired and
                    // died on the location gate.
                    prefs.recordPermissionGateEvent(
                        AUDIT_GATE_LOCATION_MISSING, AUDIT_TRIGGER_TIMER
                    )
                    postTimerNotification(
                        context,
                        context.getString(R.string.timer_start_failed_title),
                        context.getString(R.string.timer_start_failed_no_permission)
                    )
                    return
                }
                try {
                    // An already-past time left behind by a
                    // reboot is dropped first, or the new
                    // feed would die on its first tick.
                    prefs.autoStopAtMillis = sanitizeAutoStopMillis(
                        prefs.autoStopAtMillis, System.currentTimeMillis()
                    )
                    MockService.start(context, timer.point, name = timer.name)
                    // Same rule as a manual start: no
                    // per-session length set means the
                    // default auto-stop from Settings applies,
                    // so a timer-started feed does not run
                    // forever — but only after the start
                    // succeeded (v1.0.90 F1). The old code
                    // wrote the default before starting, so
                    // a start that failed (no exact-alarm
                    // grant, background start refused) left
                    // a fresh deadline behind: the next feed
                    // kept it instead of the default and
                    // stopped early. The map's begin* paths
                    // already apply the default after the
                    // start for the same reason. And a
                    // deadline the feed being topped got
                    // from the default is replaced with a
                    // fresh one (v1.1.2 F1) — only a
                    // deadline the user set by hand in the
                    // home dialog survives a feed change.
                    val (freshStopAt, freshFromDefault) =
                        freshAutoStopAtMillis(
                            prefs.autoStopAtMillis,
                            prefs.autoStopFromDefault,
                            prefs.defaultAutoStopMinutes,
                            System.currentTimeMillis()
                        )
                    prefs.autoStopAtMillis = freshStopAt
                    prefs.autoStopFromDefault = freshFromDefault
                    // History (v1.0.79 F2): every manual start
                    // records the point it fed, but a timer
                    // firing never did — the most regular use
                    // of all never showed up in history. Same
                    // shape as the map's recordUse: the
                    // timer's name is never blank (a blank
                    // name is stored as the coordinates), and
                    // recordHistory's coordinate guard still
                    // keeps a good name when the timer name
                    // is only the coordinates.
                    val now = System.currentTimeMillis()
                    val entry = newSavedPlace(timer.name, timer.point, now)
                        .copy(lastUsedAt = now)
                    prefs.saveHistory(recordHistory(prefs.history(), entry, now))
                    postTimerNotification(
                        context,
                        context.getString(R.string.timer_fired_start_title),
                        context.getString(R.string.timer_fired_start, timer.name)
                    )
                } catch (_: Exception) {
                    postTimerNotification(
                        context,
                        context.getString(R.string.timer_start_failed_title),
                        context.getString(R.string.mock_start_failed)
                    )
                }
            } else {
                // Stop timer (v1.0.85 F1): only stop — and
                // only say so — when something is actually
                // running. A stop timer that fires after the
                // feed was already stopped by hand, by its
                // auto-stop, by a finished walk, or by the
                // watchdog used to post "timer stopped /
                // already stopped" about a stop that never
                // happened. The four signs match the
                // START_STICKY restore check in Background:
                // the service alive in this process, or a
                // feed record still on disk. A record with
                // a dead service still counts — the stop
                // clears that stale record, so the timer did
                // real work. With nothing running, don't even
                // start the service to stop nothing (the same
                // guard refreshBall uses, v1.0.43).
                val wasRunning = shouldNotifyTimerStop(
                    MockService.isRunning,
                    prefs.activeMock() != null,
                    prefs.activeRouteWalk() != null,
                    prefs.activeMarksWalk() != null
                )
                if (wasRunning) {
                    try {
                        MockService.stop(context)
                    } catch (_: Exception) {
                    }
                    postTimerNotification(
                        context,
                        context.getString(R.string.timer_fired_stop_title),
                        context.getString(R.string.timer_fired_stop)
                    )
                }
            }
        } catch (_: Exception) {
            // A timer firing must never crash the app.
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        // A timezone change or a hand-set clock moves the wall
        // clock under the RTC alarms (v1.0.46 F1): a daily 08:30
        // timer would ring at the wrong local time until the
        // next reboot or edit. Both actions are on Android 8+'s
        // exempt list for manifest receivers, so this wakes the
        // app even when it is not running. Re-arming only — no
        // resume, no notification. (ACTION_TIME_CHANGED is the
        // SDK constant for the "android.intent.action.TIME_SET"
        // broadcast; there is no ACTION_TIME_SET constant.)
        if (intent?.action == Intent.ACTION_TIMEZONE_CHANGED ||
            intent?.action == Intent.ACTION_TIME_CHANGED
        ) {
            try {
                TimerScheduler.scheduleAll(context)
            } catch (_: Exception) {
            }
            try {
                disableExpiredOneOffTimers(context)
            } catch (_: Exception) {
            }
            return
        }
        // v1.0.71 F1: the user just granted the exact-alarm
        // access. The alarms scheduled while it was missing
        // are inexact (setAndAllowWhileIdle) and stay that
        // way — rearmMissing only fills in missing alarms,
        // it cannot upgrade ones that are already scheduled
        // — so re-arm them all as exact now. Same order as
        // the boot branch, and nothing else: granting access
        // is not a reason to resume a feed, and the re-arm
        // is silent. scheduleOne re-checks
        // canScheduleExactAlarms() per timer, as the docs
        // require — the grant may already be revoked again
        // by the time this runs. (The system never sends
        // this broadcast on revoke, so a revoke still
        // relies on the next launch's rearmMissing.)
        if (intent?.action ==
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) {
            try {
                TimerScheduler.scheduleAll(context)
            } catch (_: Exception) {
            }
            try {
                disableExpiredOneOffTimers(context)
            } catch (_: Exception) {
            }
            return
        }
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != "android.intent.action.QUICKBOOT_POWERON"
        ) return
        try {
            TimerScheduler.scheduleAll(context)
        } catch (_: Exception) {
        }
        // A one-off timer whose fire time passed while the phone
        // was off will never fire, but its switch would stay on
        // (v1.0.46 F1b): switch it off, the same "spent" state
        // the receiver gives a one-off after it fires.
        try {
            disableExpiredOneOffTimers(context)
        } catch (_: Exception) {
        }
        // Auto-resume after a reboot: pick the feed back up in
        // the state it was in when the phone turned off, when
        // the user left that switch on. Starting a foreground
        // service from a BOOT_COMPLETED broadcast is on the
        // system's exemption list, and the service calls
        // startForeground at once in onStartCommand. No
        // notification here — a note at boot would startle;
        // the home screen says what is running when opened.
        try {
            val prefs = Prefs(context)
            if (!prefs.autoResumeOnBoot) return
            val decision = resumeDecision(
                prefs.activeMock(),
                prefs.activeRouteWalk(),
                System.currentTimeMillis(),
                prefs.autoStopAtMillis,
                prefs.activeMarksWalk()
            )
            if (!MockManager.isMockAppSelected(context) ||
                !hasLocationPermission(context)
            ) {
                // A gate closed while the phone was off: drop
                // the stale record instead of resuming into a
                // feed that cannot feed — and the auto-stop time
                // with it, or the next manual start would trip
                // over a stop time that belongs to a dead feed.
                if (decision !is ResumeDecision.None) {
                    // Audit (v1.0.11 F4): the boot resume
                    // died on a gate.
                    val noMock = !MockManager.isMockAppSelected(context)
                    prefs.recordPermissionGateEvent(
                        if (noMock) AUDIT_GATE_MOCK_MISSING
                        else AUDIT_GATE_LOCATION_MISSING,
                        AUDIT_TRIGGER_RESUME
                    )
                    prefs.saveActiveMock(null)
                    prefs.saveActiveRouteWalk(null)
                    prefs.saveActiveMarksWalk(null)
                    prefs.autoStopAtMillis = 0L
                }
                return
            }
            when (decision) {
                is ResumeDecision.ResumePoint -> {
                    // Pass the true start time (v1.0.23 F2):
                    // without it startedAtMillis defaults to
                    // now and "connected since" resets to
                    // zero after a reboot — the same miss
                    // v1.0.22 F2 fixed on the route branch.
                    val startedAt = prefs.activeMock()?.startedAtMillis
                        ?: System.currentTimeMillis()
                    MockService.start(context, decision.point, startedAt)
                }
                is ResumeDecision.ResumeMarks -> {
                    val walk = decision.walk
                    MockService.startMarks(
                        context, walk.templateId, walk.name, walk.points,
                        walk.disguise, walk.distanceMeters, walk.index,
                        walk.dwellUntilMillis, walk.startedAt, walk.reversed
                    )
                }
                is ResumeDecision.ResumeRoute -> {
                    val walk = decision.walk
                    // Pass the true start time (v1.0.22 F2):
                    // without it startedAtMillis defaults to
                    // now and "connected since" resets to
                    // zero after a reboot. The marks branch
                    // above, resumeFeedDetailed and the
                    // START_STICKY restore all pass it.
                    MockService.startRoute(
                        context, walk.routeId, walk.name, walk.stops,
                        walk.speedMps, walk.endMode, walk.distanceMeters,
                        walk.reversed, walk.startedAt
                    )
                }
                ResumeDecision.None -> {
                    // Nothing to resume — drop any stale
                    // record and expired auto-stop time, so
                    // the next manual start does not trip
                    // over them.
                    prefs.saveActiveMock(null)
                    prefs.saveActiveRouteWalk(null)
                    prefs.saveActiveMarksWalk(null)
                    prefs.autoStopAtMillis = 0L
                }
            }
        } catch (_: Exception) {
            // A boot resume must never crash the app.
        }
    }
}

/**
 * The "your feed was cleared from the background" notice
 * (v1.0.4 F6). Title carries how long ago the feed died,
 * counted from the service heartbeat; tapping the body or
 * the restart action re-opens the app with resume_last,
 * which replays the last config as it was. "Unimportant"
 * just dismisses it.
 */
fun postFeedDiedNotification(context: Context, minutesAgo: Int) {
    try {
        val manager = ensureTimerChannel(context)
        val whenText = if (minutesAgo <= 0) {
            context.getString(R.string.feed_died_just_now)
        } else {
            context.getString(R.string.feed_died_minutes_ago, minutesAgo)
        }
        val resumeIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_RESUME_LAST, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context, 1001, resumeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val restartIntent = PendingIntent.getActivity(
            context, 1002, resumeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val dismissIntent = PendingIntent.getBroadcast(
            context, 1003,
            Intent(context, FeedDiedDismissReceiver::class.java).apply {
                action = ACTION_FEED_DIED_DISMISS
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val body = context.getString(R.string.feed_died_body)
        val notification = NotificationCompat.Builder(context, TIMER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(context.getString(R.string.feed_died_title, whenText))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .addAction(
                0, context.getString(R.string.feed_died_restart), restartIntent
            )
            .addAction(
                0, context.getString(R.string.feed_died_dismiss), dismissIntent
            )
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true)
            .build()
        manager.notify(FEED_DIED_NOTIFICATION_ID, notification)
    } catch (_: Exception) {
    }
}

/** The feed-died notification's "unimportant" action: just close it. */
class FeedDiedDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        try {
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(FEED_DIED_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }
}

/**
 * A feed started again: the two "your feed stopped"
 * notices are now lies, and neither is cancelled
 * anywhere else — the only cancel in the app is the
 * dismiss action above. Both are permanent until swiped
 * (feed-died has no timeout, the watchdog stop passes
 * null), so a restart that does not cancel them leaves a
 * dead-feed notice in the shade over a live feed. Every
 * start path funnels through MockService's three start
 * internals, which all call this (v1.0.67 F1).
 */
fun cancelStoppedFeedNotifications(context: Context) {
    try {
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(FEED_DIED_NOTIFICATION_ID)
        manager.cancel(WATCHDOG_NOTIFICATION_ID)
    } catch (_: Exception) {
    }
}
