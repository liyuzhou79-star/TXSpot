package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

/**
 * One scheduled timer. A "start" timer feeds a point at the
 * set time; a "stop" timer stops whatever is feeding. The
 * point fields are unused (0.0) for stop timers.
 */
data class MockTimer(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val action: String, // "start" | "stop"
    val hour: Int,
    val minute: Int,
    val repeatDaily: Boolean,
    val enabled: Boolean,
    val createdAt: Long
) {
    val point: LocationPoint get() = LocationPoint(latitude, longitude)
    val isStart: Boolean get() = action == TIMER_ACTION_START
}

const val TIMER_ACTION_START = "start"
const val TIMER_ACTION_STOP = "stop"
const val MAX_TIMERS = 20

fun newMockTimer(
    name: String,
    point: LocationPoint,
    action: String,
    hour: Int,
    minute: Int,
    repeatDaily: Boolean,
    now: Long
): MockTimer = MockTimer(
    UUID.randomUUID().toString(), name, point.latitude, point.longitude,
    action, hour, minute, repeatDaily, true, now
)

/** "08:30", zero-padded. Pure, unit-tested. */
fun formatTime(hour: Int, minute: Int): String =
    String.format(java.util.Locale.US, "%02d:%02d", hour, minute)

/**
 * Next fire time in millis, or -1 when the timer will never
 * fire again (a one-off timer whose time today already
 * passed). Daily timers roll to tomorrow; one-offs do not.
 * Pure, unit-tested.
 */
fun nextFireMillis(timer: MockTimer, now: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, timer.hour)
        set(Calendar.MINUTE, timer.minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (cal.timeInMillis > now) return cal.timeInMillis
    if (!timer.repeatDaily) return -1
    cal.add(Calendar.DAY_OF_YEAR, 1)
    return cal.timeInMillis
}

/**
 * Whole minutes left until [autoStopAt], rounded up: 61
 * seconds left shows 2 minutes, 60 seconds shows 1. Zero
 * or a past time means no auto-stop is set. Pure, unit-tested.
 */
fun remainingMinutes(autoStopAt: Long, now: Long): Int {
    if (autoStopAt <= now) return 0
    return ((autoStopAt - now + 59_999) / 60_000).toInt()
}

fun mockTimerToJson(timer: MockTimer): JSONObject =
    JSONObject().apply {
        put("id", timer.id)
        put("name", timer.name)
        put("lat", timer.latitude)
        put("lon", timer.longitude)
        put("action", timer.action)
        put("hour", timer.hour)
        put("minute", timer.minute)
        put("repeatDaily", timer.repeatDaily)
        put("enabled", timer.enabled)
        put("createdAt", timer.createdAt)
    }

/** A bad row is skipped, never allowed to crash the whole list. */
fun mockTimerFromJson(obj: JSONObject): MockTimer? {
    return try {
        val action = obj.optString("action")
        if (action != TIMER_ACTION_START && action != TIMER_ACTION_STOP) return null
        val hour = obj.optInt("hour", -1)
        val minute = obj.optInt("minute", -1)
        if (hour !in 0..23 || minute !in 0..59) return null
        MockTimer(
            id = obj.optString("id").ifEmpty { UUID.randomUUID().toString() },
            name = obj.optString("name"),
            latitude = obj.optDouble("lat"),
            longitude = obj.optDouble("lon"),
            action = action,
            hour = hour,
            minute = minute,
            repeatDaily = obj.optBoolean("repeatDaily", true),
            enabled = obj.optBoolean("enabled", true),
            createdAt = obj.optLong("createdAt", 0L)
        )
    } catch (_: Exception) {
        null
    }
}

fun encodeMockTimers(timers: List<MockTimer>): String {
    val array = JSONArray()
    timers.forEach { array.put(mockTimerToJson(it)) }
    return array.toString()
}

/** Damaged JSON decodes to an empty list, not a crash. */
fun decodeMockTimers(json: String): List<MockTimer> {
    return try {
        val array = JSONArray(json)
        val out = ArrayList<MockTimer>()
        for (i in 0 until array.length()) {
            // v1.0.48 F4: a non-object row used to throw here
            // and wipe the whole list; skip it instead.
            val obj = array.optJSONObject(i) ?: continue
            mockTimerFromJson(obj)?.let { out.add(it) }
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Add a timer. Returns null when the list is already full,
 * so the caller can say so instead of silently dropping it.
 */
fun addMockTimer(timers: List<MockTimer>, timer: MockTimer): List<MockTimer>? {
    if (timers.size >= MAX_TIMERS) return null
    return timers + timer
}

fun replaceMockTimer(timers: List<MockTimer>, timer: MockTimer): List<MockTimer> =
    timers.map { if (it.id == timer.id) timer else it }

fun removeMockTimer(timers: List<MockTimer>, id: String): List<MockTimer> =
    timers.filterNot { it.id == id }

/**
 * Pure: does this timer need re-arming after it fires? An
 * exact alarm fires once — a daily timer has to be
 * scheduled again for tomorrow, or it would only ever fire
 * once. A one-off timer is spent (the receiver switches it
 * off before firing), and a disabled timer never fires.
 */
fun needsRearmAfterFire(timer: MockTimer): Boolean =
    timer.repeatDaily && timer.enabled

/**
 * Pure: can this timer be switched on right now? A daily
 * timer always has a next fire time; a one-off timer whose
 * time today already passed has none — scheduleOne() would
 * silently skip it, so the list switch must refuse it
 * instead of leaving the switch on for a timer that can
 * never fire (v1.0.54 F3). The editor's save() already
 * blocks the same case; this is the switch's guard.
 */
fun canEnableTimer(timer: MockTimer, now: Long): Boolean =
    timer.repeatDaily || nextFireMillis(timer, now) >= 0

/**
 * Pure: may this timer be saved as edited? An enabled
 * one-off timer whose time today already passed has no
 * next fire time — saving it would leave the switch on
 * for a timer that can never fire (v1.0.54 F3), and a
 * stale editor snapshot of a timer that already fired
 * would come back as switched on with no alarm behind
 * it (v1.0.78). A switched-off one-off with a past time
 * can never fire again, so saving it — a rename, a new
 * point — is harmless: refusing it made a spent timer
 * un-renameable without also moving its time (v1.1.31
 * F1). Daily timers always have a next fire time.
 */
fun canSaveTimer(timer: MockTimer, now: Long): Boolean =
    !timer.enabled || timer.repeatDaily || nextFireMillis(timer, now) >= 0

/**
 * Pure: did the alarm itself change between two saves of
 * the same timer? The alarm carries only the timer id —
 * the receiver reads the name / point / action fresh from
 * prefs when it fires — so only the hour, the minute, the
 * repeat flag and the switch decide whether the alarm has
 * to be cancelled and re-scheduled (v1.0.78 F1). Saving a
 * rename or a new point must leave a pending alarm alone:
 * cancelling it while Doze is holding it back a few
 * seconds would push its fire time to tomorrow (a daily
 * timer) or drop it entirely (a one-off), and the day's
 * firing would be lost without a word.
 */
fun timerScheduleChanged(old: MockTimer, new: MockTimer): Boolean =
    old.hour != new.hour || old.minute != new.minute ||
        old.repeatDaily != new.repeatDaily || old.enabled != new.enabled

/**
 * Pure: the auto-stop deadline a feed that just started
 * gets, and whether it came from the default (v1.1.2 F1).
 * A deadline the previous feed got from the default must
 * not survive into the new feed — the setting promises
 * the default length on every start — so it is replaced
 * by a fresh default, or cleared when the default is
 * "none". A deadline the user set by hand in the home
 * auto-stop dialog is an explicit instruction to stop at
 * that time, so it survives a feed change untouched.
 * Returns the deadline to store plus its provenance.
 */
fun freshAutoStopAtMillis(
    currentAutoStopAtMillis: Long,
    fromDefault: Boolean,
    defaultMinutes: Int,
    now: Long
): Pair<Long, Boolean> {
    if (currentAutoStopAtMillis != 0L && !fromDefault) {
        return currentAutoStopAtMillis to false
    }
    val fresh = if (defaultMinutes > 0) now + defaultMinutes * 60_000L else 0L
    return fresh to true
}

/**
 * Pure: should a stop timer say anything when it fires?
 * A stop timer that fires while nothing is running would
 * otherwise post "timer stopped / already stopped" about
 * a stop that never happened (v1.0.85 F1) — the feed may
 * have been stopped by hand, by its auto-stop, by a
 * finished walk, or by the watchdog long before the
 * timer's time came. Any one of the four signs counts:
 * the service is alive in this process, or a feed record
 * is still on disk (single point, route walk, or marks
 * walk — a record with a dead service is still a stop
 * the timer performs, clearing the stale record). The
 * receiver reads the four signs before stopping, so a
 * "nothing running" firing stays silent.
 */
fun shouldNotifyTimerStop(
    isRunning: Boolean,
    hasMock: Boolean,
    hasRouteWalk: Boolean,
    hasMarksWalk: Boolean
): Boolean = isRunning || hasMock || hasRouteWalk || hasMarksWalk

/**
 * The point a timer stores. A start timer keeps its
 * point; a stop timer has no point of its own — it stops
 * whatever is running — so it stores (0.0, 0.0), the
 * value the MockTimer docs already promise for stop
 * timers. The old save wrote the map's last point into
 * stop timers, a place they never go to (v1.0.20 F1).
 */
fun timerStoredPoint(action: String, point: LocationPoint): LocationPoint =
    if (action == TIMER_ACTION_STOP) LocationPoint(0.0, 0.0) else point

/**
 * The title a timer shows in the list and the editor bar.
 * A typed name wins. A blank name falls back to the point
 * for a start timer — that is where it will start — and
 * to the stop text for a stop timer, which has no point.
 * A name that is exactly the stored point's coordinates,
 * cut to 20 chars the way the old save wrote it, is the
 * old fallback's writing, not a typed name, so it falls
 * back too: old stop timers titled with coordinates
 * straighten themselves out without being re-saved.
 */
fun timerTitleName(
    name: String,
    action: String,
    point: LocationPoint,
    stopText: String
): String {
    val trimmed = name.trim()
    if (trimmed.isNotEmpty() &&
        (action == TIMER_ACTION_START ||
            trimmed != formatPoint(point).take(20))
    ) {
        return trimmed
    }
    return if (action == TIMER_ACTION_START) formatPoint(point) else stopText
}
