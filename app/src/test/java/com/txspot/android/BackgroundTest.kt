package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundTest {

    private val point = LocationPoint(39.9042, 116.4074)
    private val now = 1_700_000_000_000L

    private fun walk(distance: Double = 0.0): RouteWalkState =
        RouteWalkState(
            "route-1", "Test route",
            listOf(
                LocationPoint(39.9042, 116.4074),
                LocationPoint(39.9142, 116.4174)
            ),
            distance, 1.39, END_STOP, false, now
        )

    @Test
    fun activeMock_encodeDecode_roundTrip() {
        val mock = ActiveMock(39.9042, 116.4074, now, now + 600_000L)
        val decoded = ActiveMock.fromJson(mock.toJson())
        assertEquals(mock, decoded)
    }

    @Test
    fun activeMock_badJson_isNull() {
        assertNull(ActiveMock.fromJson("{not json"))
        assertNull(ActiveMock.fromJson(""))
        assertNull(ActiveMock.fromJson("   "))
        assertNull(ActiveMock.fromJson("{\"lat\": 39.9}"))
    }

    @Test
    fun resumeDecision_nothing_isNone() {
        assertEquals(
            ResumeDecision.None,
            resumeDecision(null, null, now, 0L)
        )
    }

    @Test
    fun resumeDecision_point_notExpired_resumes() {
        val decision = resumeDecision(
            ActiveMock(39.9042, 116.4074, now - 60_000L, 0L),
            null, now, 0L
        )
        assertEquals(ResumeDecision.ResumePoint(point), decision)
    }

    @Test
    fun resumeDecision_point_expiredAutoStop_isNone() {
        assertEquals(
            ResumeDecision.None,
            resumeDecision(
                ActiveMock(39.9042, 116.4074, now - 600_000L, now - 1_000L),
                null, now, now - 1_000L
            )
        )
    }

    @Test
    fun resumeDecision_autoStopExpired_blocksRouteToo() {
        assertEquals(
            ResumeDecision.None,
            resumeDecision(null, walk(), now, now - 1_000L)
        )
    }

    @Test
    fun resumeDecision_route_winsOverPoint() {
        val decision = resumeDecision(
            ActiveMock(39.9042, 116.4074, now - 60_000L, 0L),
            walk(100.0), now, 0L
        )
        assertEquals(ResumeDecision.ResumeRoute(walk(100.0)), decision)
    }

    // v1.1.45 L3: the newest-started valid record wins. A
    // stale record left behind by a kill mid-switch must not
    // top the feed that started after it; equal timestamps
    // keep the old kind order (marks > route > point).
    private fun marksWalk(startedAt: Long = now): MarksWalkState =
        MarksWalkState(
            "marks-1", "Test marks",
            listOf(
                LocationPoint(39.9042, 116.4074),
                LocationPoint(39.9142, 116.4174)
            ),
            DisguiseSettings(), 0.0, 0, 0L, 1.39, false, startedAt
        )

    @Test
    fun resumeDecision_newerPointBeatsOlderMarks() {
        val decision = resumeDecision(
            ActiveMock(39.9042, 116.4074, now, 0L),
            null, now, 0L, marksWalk(now - 60_000L)
        )
        assertEquals(ResumeDecision.ResumePoint(point), decision)
    }

    @Test
    fun resumeDecision_newerMarksBeatsOlderRoute() {
        val decision = resumeDecision(
            null, walk().copy(startedAt = now - 60_000L),
            now, 0L, marksWalk(now)
        )
        assertEquals(ResumeDecision.ResumeMarks(marksWalk(now)), decision)
    }

    @Test
    fun resumeDecision_newerRouteBeatsOlderPoint() {
        val decision = resumeDecision(
            ActiveMock(39.9042, 116.4074, now - 3_600_000L, 0L),
            walk(100.0), now, 0L
        )
        assertEquals(ResumeDecision.ResumeRoute(walk(100.0)), decision)
    }

    @Test
    fun resumeDecision_tieBreakMarksWins() {
        val decision = resumeDecision(
            ActiveMock(39.9042, 116.4074, now, 0L),
            walk(), now, 0L, marksWalk(now)
        )
        assertEquals(ResumeDecision.ResumeMarks(marksWalk(now)), decision)
    }

    @Test
    fun resumeDecision_routeTooShort_isIgnored() {
        val shortWalk = walk().copy(
            stops = listOf(LocationPoint(39.9042, 116.4074))
        )
        assertEquals(
            ResumeDecision.None,
            resumeDecision(null, shortWalk, now, 0L)
        )
    }

    @Test
    fun feedMinutes_roundsDown() {
        assertEquals(0, feedMinutes(now, now))
        assertEquals(0, feedMinutes(now, now + 59_000L))
        assertEquals(1, feedMinutes(now, now + 61_000L))
        assertEquals(1, feedMinutes(now, now + 119_000L))
        assertEquals(2, feedMinutes(now, now + 120_000L))
        assertEquals(0, feedMinutes(now, now - 1_000L))
    }

    @Test
    fun resumeDecision_autoStopZero_neverExpires() {
        val decision = resumeDecision(
            ActiveMock(39.9042, 116.4074, now - 3_600_000L, 0L),
            null, now + 3_600_000L, 0L
        )
        assertTrue(decision is ResumeDecision.ResumePoint)
    }

    @Test
    fun staleMocking_running_neverClears() {
        assertEquals(false, shouldClearStaleMocking(true, now - 60_000L, now))
    }

    @Test
    fun staleMocking_justStarted_neverClears() {
        // The service has not reported itself running yet,
        // but the Start tap was a second ago: wait it out.
        assertEquals(false, shouldClearStaleMocking(false, now - 1_000L, now))
        assertEquals(false, shouldClearStaleMocking(false, now - 3_000L, now))
    }

    @Test
    fun staleMocking_stoppedAfterGrace_clears() {
        assertEquals(true, shouldClearStaleMocking(false, now - 3_001L, now))
        assertEquals(true, shouldClearStaleMocking(false, now - 60_000L, now))
    }

    @Test
    fun staleMocking_futureStart_neverClears() {
        assertEquals(false, shouldClearStaleMocking(false, now + 60_000L, now))
    }

    @Test
    fun sanitizeAutoStop_expired_returnsZero() {
        assertEquals(0L, sanitizeAutoStopMillis(now - 1_000L, now))
        assertEquals(0L, sanitizeAutoStopMillis(now, now))
        assertEquals(0L, sanitizeAutoStopMillis(now - 3_600_000L, now))
    }

    @Test
    fun sanitizeAutoStop_future_unchanged() {
        assertEquals(now + 300_000L, sanitizeAutoStopMillis(now + 300_000L, now))
    }

    @Test
    fun sanitizeAutoStop_zero_unchanged() {
        assertEquals(0L, sanitizeAutoStopMillis(0L, now))
    }

    @Test
    fun sanitizeAutoStop_negative_unchanged() {
        assertEquals(-1L, sanitizeAutoStopMillis(-1L, now))
    }
}
