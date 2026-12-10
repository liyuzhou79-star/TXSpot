package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TimerTest {

    private fun timerAt(
        hour: Int,
        minute: Int,
        repeatDaily: Boolean,
        action: String = TIMER_ACTION_START
    ): MockTimer = MockTimer(
        "id", "Test", 39.9042, 116.4074,
        action, hour, minute, repeatDaily, true, 0L
    )

    /** A fixed "now": 2026-12-04 10:00 local time. */
    private fun nowAt(hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 4, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun hourMinute(millis: Long): Pair<Int, Int> =
        Calendar.getInstance().apply { timeInMillis = millis }.let {
            it.get(Calendar.HOUR_OF_DAY) to it.get(Calendar.MINUTE)
        }

    @Test
    fun nextFire_daily_beforeTime_isToday() {
        val next = nextFireMillis(timerAt(10, 30, true), nowAt(10, 0))
        assertEquals(10 to 30, hourMinute(next))
        assertTrue(next > nowAt(10, 0))
    }

    @Test
    fun nextFire_daily_afterTime_isTomorrow() {
        val next = nextFireMillis(timerAt(9, 0, true), nowAt(10, 0))
        assertEquals(9 to 0, hourMinute(next))
        assertTrue(next > nowAt(10, 0))
    }

    @Test
    fun nextFire_oneOff_afterTime_isMinusOne() {
        assertEquals(-1, nextFireMillis(timerAt(9, 0, false), nowAt(10, 0)))
    }

    @Test
    fun nextFire_oneOff_beforeTime_isToday() {
        val next = nextFireMillis(timerAt(11, 0, false), nowAt(10, 0))
        assertEquals(11 to 0, hourMinute(next))
    }

    @Test
    fun nextFire_midnightRollsOver() {
        // Now 00:05, timer 23:55 -> today; timer 00:01 -> tomorrow.
        val late = nextFireMillis(timerAt(23, 55, true), nowAt(0, 5))
        assertEquals(23 to 55, hourMinute(late))
        val early = nextFireMillis(timerAt(0, 1, true), nowAt(0, 5))
        assertEquals(0 to 1, hourMinute(early))
        assertTrue(early > late)
    }

    @Test
    fun formatTime_zeroPads() {
        assertEquals("08:30", formatTime(8, 30))
        assertEquals("00:05", formatTime(0, 5))
        assertEquals("23:59", formatTime(23, 59))
    }

    @Test
    fun remainingMinutes_roundsUp() {
        val now = 1_000_000L
        assertEquals(2, remainingMinutes(now + 61_000, now))
        assertEquals(1, remainingMinutes(now + 60_000, now))
        assertEquals(1, remainingMinutes(now + 1_000, now))
        assertEquals(0, remainingMinutes(now, now))
        assertEquals(0, remainingMinutes(0L, now))
    }

    @Test
    fun encodeDecode_roundTrip() {
        val timers = listOf(
            timerAt(8, 30, true),
            timerAt(22, 0, false, TIMER_ACTION_STOP).copy(name = "Stop")
        )
        val decoded = decodeMockTimers(encodeMockTimers(timers))
        assertEquals(2, decoded.size)
        assertEquals(8, decoded[0].hour)
        assertEquals(TIMER_ACTION_STOP, decoded[1].action)
        assertEquals("Stop", decoded[1].name)
    }

    @Test
    fun decode_badJson_isEmpty() {
        assertTrue(decodeMockTimers("not json").isEmpty())
        assertTrue(decodeMockTimers("[{\"action\":\"nope\"}]").isEmpty())
        assertTrue(decodeMockTimers("").isEmpty())
    }

    @Test
    fun decode_nonObjectRow_isSkipped() {
        // v1.0.48 F4: a stray value in the array used to throw
        // and wipe the whole timer list.
        val good = encodeMockTimers(listOf(timerAt(8, 30, true)))
        val decoded = decodeMockTimers(good.dropLast(1) + ",42]")
        assertEquals(1, decoded.size)
        assertEquals(8, decoded[0].hour)
    }

    @Test
    fun addTimer_fullAt20_returnsNull() {
        val full = (1..20).map { timerAt(8, 0, true).copy(id = "id$it") }
        assertNull(addMockTimer(full, timerAt(9, 0, true)))
        assertEquals(20, addMockTimer(full.take(19), timerAt(9, 0, true))?.size)
    }

    @Test
    fun replaceAndRemove_work() {
        val one = timerAt(8, 30, true)
        val two = timerAt(9, 0, true).copy(id = "two")
        val list = listOf(one, two)
        val replaced = replaceMockTimer(list, one.copy(hour = 7))
        assertEquals(7, replaced[0].hour)
        assertEquals(1, removeMockTimer(list, "two").size)
    }

    @Test
    fun rearmAfterFire_dailyEnabled_needsRearm() {
        assertTrue(needsRearmAfterFire(timerAt(8, 30, true)))
    }

    @Test
    fun rearmAfterFire_oneOff_needsNoRearm() {
        assertTrue(!needsRearmAfterFire(timerAt(8, 30, false)))
    }

    @Test
    fun rearmAfterFire_dailyDisabled_needsNoRearm() {
        assertTrue(!needsRearmAfterFire(timerAt(8, 30, true).copy(enabled = false)))
    }

    // v1.0.20 F1: a stop timer has no point of its own —
    // it stops whatever is running — so it stores
    // (0.0, 0.0), the value the MockTimer docs promise.
    @Test
    fun storedPoint_stop_isZero() {
        assertEquals(
            LocationPoint(0.0, 0.0),
            timerStoredPoint(TIMER_ACTION_STOP, LocationPoint(31.2, 121.4))
        )
    }

    @Test
    fun storedPoint_start_keepsPoint() {
        val point = LocationPoint(31.2, 121.4)
        assertEquals(point, timerStoredPoint(TIMER_ACTION_START, point))
    }

    @Test
    fun titleName_blankStart_isCoordinates() {
        val point = LocationPoint(31.2, 121.4)
        assertEquals(
            formatPoint(point),
            timerTitleName("", TIMER_ACTION_START, point, "停止模拟")
        )
    }

    @Test
    fun titleName_blankStop_isStopText() {
        val point = LocationPoint(31.2, 121.4)
        assertEquals(
            "停止模拟",
            timerTitleName("", TIMER_ACTION_STOP, point, "停止模拟")
        )
    }

    @Test
    fun titleName_typedName_wins() {
        val point = LocationPoint(31.2, 121.4)
        assertEquals(
            "收工",
            timerTitleName("收工", TIMER_ACTION_STOP, point, "停止模拟")
        )
    }

    // The old save wrote the point's coordinates as the
    // stop timer's name; that writing is recognised and
    // falls back, so old stop timers straighten out
    // without being re-saved.
    @Test
    fun titleName_oldCoordinateNameOnStop_isStopText() {
        val point = LocationPoint(31.2, 121.4)
        val oldName = formatPoint(point).take(20)
        assertEquals(
            "停止模拟",
            timerTitleName(oldName, TIMER_ACTION_STOP, point, "停止模拟")
        )
    }

    @Test
    fun titleName_oldCoordinateNameOnStart_stays() {
        val point = LocationPoint(31.2, 121.4)
        val oldName = formatPoint(point).take(20)
        assertEquals(
            oldName,
            timerTitleName(oldName, TIMER_ACTION_START, point, "停止模拟")
        )
    }

    // v1.0.54 F3: the list switch must refuse a one-off
    // timer whose time today already passed — it has no
    // next fire time, so switching it on would leave the
    // switch on for a timer that can never fire.
    @Test
    fun canEnable_dailyAfterTime_isTrue() {
        assertTrue(canEnableTimer(timerAt(9, 0, true), nowAt(10, 0)))
    }

    @Test
    fun canEnable_oneOffBeforeTime_isTrue() {
        assertTrue(canEnableTimer(timerAt(11, 0, false), nowAt(10, 0)))
    }

    @Test
    fun canEnable_oneOffAfterTime_isFalse() {
        assertTrue(!canEnableTimer(timerAt(9, 0, false), nowAt(10, 0)))
    }

    // v1.1.31 F1: the editor's save guard used to refuse
    // ANY one-off timer with a past time — including one
    // that already fired and was switched off by the
    // receiver, so a spent timer could not even be
    // renamed without also moving its time. A switched-off
    // timer can never fire again, so saving it is
    // harmless; only an enabled one-off with a past time
    // is refused (saving that would resurrect a stale
    // editor snapshot as switched on, v1.0.78).
    @Test
    fun canSave_disabledOneOffAfterTime_isTrue() {
        assertTrue(
            canSaveTimer(timerAt(9, 0, false).copy(enabled = false), nowAt(10, 0))
        )
    }

    @Test
    fun canSave_enabledOneOffAfterTime_isFalse() {
        assertTrue(!canSaveTimer(timerAt(9, 0, false), nowAt(10, 0)))
    }

    @Test
    fun canSave_enabledOneOffBeforeTime_isTrue() {
        assertTrue(canSaveTimer(timerAt(11, 0, false), nowAt(10, 0)))
    }

    @Test
    fun canSave_dailyAfterTime_isTrue() {
        assertTrue(canSaveTimer(timerAt(9, 0, true), nowAt(10, 0)))
    }

    // v1.0.78 F1: only the hour, the minute, the repeat
    // flag and the switch decide whether the alarm has to
    // be cancelled and re-scheduled — the name, the point
    // and the action are read fresh by the receiver when
    // it fires, so saving a rename must leave a pending
    // alarm alone.
    @Test
    fun scheduleChanged_identical_isFalse() {
        assertTrue(!timerScheduleChanged(timerAt(8, 30, true), timerAt(8, 30, true)))
    }

    @Test
    fun scheduleChanged_hourOrMinute_isTrue() {
        assertTrue(timerScheduleChanged(timerAt(8, 30, true), timerAt(9, 30, true)))
        assertTrue(timerScheduleChanged(timerAt(8, 30, true), timerAt(8, 31, true)))
    }

    @Test
    fun scheduleChanged_repeatOrEnabled_isTrue() {
        assertTrue(timerScheduleChanged(timerAt(8, 30, true), timerAt(8, 30, false)))
        assertTrue(
            timerScheduleChanged(
                timerAt(8, 30, true),
                timerAt(8, 30, true).copy(enabled = false)
            )
        )
    }

    @Test
    fun scheduleChanged_namePointActionOnly_isFalse() {
        val base = timerAt(8, 30, true)
        assertTrue(!timerScheduleChanged(base, base.copy(name = "改了名")))
        assertTrue(
            !timerScheduleChanged(
                base, base.copy(latitude = 31.2, longitude = 121.4)
            )
        )
        assertTrue(
            !timerScheduleChanged(
                base, base.copy(action = TIMER_ACTION_STOP)
            )
        )
    }

    @Test
    fun notifyTimerStop_nothingRunning_isFalse() {
        assertTrue(!shouldNotifyTimerStop(false, false, false, false))
    }

    @Test
    fun notifyTimerStop_serviceAlive_isTrue() {
        assertTrue(shouldNotifyTimerStop(true, false, false, false))
    }

    @Test
    fun notifyTimerStop_singlePointRecord_isTrue() {
        assertTrue(shouldNotifyTimerStop(false, true, false, false))
    }

    @Test
    fun notifyTimerStop_routeWalkRecord_isTrue() {
        assertTrue(shouldNotifyTimerStop(false, false, true, false))
    }

    @Test
    fun notifyTimerStop_marksWalkRecord_isTrue() {
        assertTrue(shouldNotifyTimerStop(false, false, false, true))
    }

    // freshAutoStopAtMillis (v1.1.2 F1): a feed that just
    // started gets a fresh default unless the user set the
    // deadline by hand in the home dialog.

    @Test
    fun freshAutoStop_noDeadline_appliesDefault() {
        val now = nowAt(10, 0)
        assertEquals(
            nowAt(11, 0) to true,
            freshAutoStopAtMillis(0L, false, 60, now)
        )
    }

    @Test
    fun freshAutoStop_noDeadline_noDefault_staysClear() {
        val now = nowAt(10, 0)
        assertEquals(0L to true, freshAutoStopAtMillis(0L, true, 0, now))
    }

    @Test
    fun freshAutoStop_staleDefaultDeadline_isReplaced() {
        // Previous feed started 10:00 with default 60
        // (deadline 11:00); a timer tops it at 10:30 —
        // the new feed gets a fresh 60, not the old 11:00.
        val now = nowAt(10, 30)
        assertEquals(
            nowAt(11, 30) to true,
            freshAutoStopAtMillis(nowAt(11, 0), true, 60, now)
        )
    }

    @Test
    fun freshAutoStop_staleDefaultDeadline_defaultNone_isCleared() {
        val now = nowAt(10, 30)
        assertEquals(
            0L to true,
            freshAutoStopAtMillis(nowAt(11, 0), true, 0, now)
        )
    }

    @Test
    fun freshAutoStop_handSetDeadline_isKept() {
        // The user set "stop in 30 minutes" in the home
        // dialog while a feed ran; a timer topping it
        // must not move that deadline to the default.
        val now = nowAt(10, 30)
        assertEquals(
            nowAt(11, 0) to false,
            freshAutoStopAtMillis(nowAt(11, 0), false, 60, now)
        )
    }

    @Test
    fun freshAutoStop_handSetDeadline_defaultNone_isKept() {
        val now = nowAt(10, 30)
        assertEquals(
            nowAt(11, 0) to false,
            freshAutoStopAtMillis(nowAt(11, 0), false, 0, now)
        )
    }
}
