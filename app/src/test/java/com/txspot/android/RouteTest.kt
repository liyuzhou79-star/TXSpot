package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTest {

    private val beijing = LocationPoint(39.9042, 116.4074)
    private val shanghai = LocationPoint(31.2304, 121.4737)

    /** Two stops on the equator, 0.02 degrees apart (~2224 m). */
    private val equatorRoute = listOf(
        LocationPoint(0.0, 0.0),
        LocationPoint(0.0, 0.02)
    )

    private val threeStops = listOf(
        LocationPoint(0.0, 0.0),
        LocationPoint(0.0, 0.01),
        LocationPoint(0.0, 0.02)
    )

    @Test
    fun haversine_beijingToShanghai_about1067km() {
        val meters = haversineMeters(beijing, shanghai)
        assertTrue(meters > 1_067_000 * 0.99 && meters < 1_067_000 * 1.01)
    }

    @Test
    fun haversine_samePoint_isZero() {
        assertEquals(0.0, haversineMeters(beijing, beijing), 0.001)
    }

    @Test
    fun routeLength_twoLegs_addUp() {
        val total = routeLengthMeters(threeStops)
        val leg = haversineMeters(threeStops[0], threeStops[1])
        assertEquals(leg * 2, total, 0.01)
    }

    @Test
    fun pointAlongRoute_zero_isFirstStop() {
        assertEquals(equatorRoute[0], pointAlongRoute(equatorRoute, 0.0))
    }

    @Test
    fun pointAlongRoute_halfway_isMiddle() {
        val total = routeLengthMeters(equatorRoute)
        val mid = pointAlongRoute(equatorRoute, total / 2)
        assertEquals(0.0, mid!!.latitude, 0.000001)
        assertEquals(0.01, mid.longitude, 0.000001)
    }

    @Test
    fun pointAlongRoute_exactlyOnStop_isThatStop() {
        val leg = haversineMeters(threeStops[0], threeStops[1])
        val at = pointAlongRoute(threeStops, leg)
        assertEquals(0.0, at!!.latitude, 0.000001)
        assertEquals(0.01, at.longitude, 0.000001)
    }

    @Test
    fun pointAlongRoute_pastEnd_isLastStop() {
        assertEquals(equatorRoute[1], pointAlongRoute(equatorRoute, 999_999.0))
    }

    @Test
    fun pointAlongRoute_oneStop_isThatStop() {
        assertEquals(beijing, pointAlongRoute(listOf(beijing), 500.0))
    }

    @Test
    fun pointAlongRoute_empty_isNull() {
        assertNull(pointAlongRoute(emptyList(), 0.0))
    }

    @Test
    fun subRoutePoints_halfway_endsAtCurrentPosition() {
        val total = routeLengthMeters(equatorRoute)
        val points = subRoutePoints(equatorRoute, total / 2)
        assertEquals(2, points.size)
        assertEquals(equatorRoute[0], points[0])
        assertEquals(0.01, points[1].longitude, 0.000001)
    }

    @Test
    fun subRoutePoints_pastEnd_endsAtLastStop() {
        val points = subRoutePoints(threeStops, 999_999.0)
        assertEquals(3, points.size)
        assertEquals(threeStops[2], points[2])
    }

    @Test
    fun stationIndex_beforeSecondStop_isTwo() {
        assertEquals(2, stationIndexAtDistance(threeStops, 10.0))
    }

    @Test
    fun stationIndex_atEnd_isStopCount() {
        assertEquals(3, stationIndexAtDistance(threeStops, 999_999.0))
    }

    @Test
    fun nextRouteDistance_midRoute_advances() {
        val next = nextRouteDistance(100.0, 5.0, 10.0, 1000.0, false)
        assertEquals(150.0, next!!, 0.001)
    }

    @Test
    fun nextRouteDistance_endNoLoop_isNull() {
        assertNull(nextRouteDistance(990.0, 5.0, 10.0, 1000.0, false))
    }

    @Test
    fun nextRouteDistance_zeroLengthTotal_isNull() {
        // A one-mark walk has nowhere to go: the smooth step
        // rule returns null on a zero-length path. That null
        // used to end the walk (finishMarks) a few seconds
        // after the first dwell; the service now guards a
        // single mark before stepping, so it keeps feeding.
        assertNull(nextRouteDistance(0.0, 1.4, 1.0, 0.0, false))
        assertNull(nextRouteDistance(0.0, 1.4, 1.0, 0.0, true))
    }

    @Test
    fun isZeroLengthWalk_zeroTotal_isTrue() {
        // v1.0.68 F1: a route or smooth marks walk whose
        // stops all sit on the same point has total 0 —
        // nowhere to go, so the step code feeds in place
        // instead of taking the null "finished" branch.
        assertTrue(isZeroLengthWalk(0.0))
    }

    @Test
    fun isZeroLengthWalk_negativeTotal_isTrue() {
        // A negative total cannot come out of haversine
        // math; it still counts as nowhere to go, so a
        // bad value can never slip into "finished".
        assertTrue(isZeroLengthWalk(-1.0))
    }

    @Test
    fun isZeroLengthWalk_positiveTotal_isFalse() {
        assertFalse(isZeroLengthWalk(0.001))
        assertFalse(isZeroLengthWalk(1000.0))
    }

    @Test
    fun nextRouteDistance_endLoop_wraps() {
        val next = nextRouteDistance(990.0, 5.0, 10.0, 1000.0, true)
        assertEquals(40.0, next!!, 0.001)
    }

    @Test
    fun addRouteStop_full_returnsNull() {
        val full = (1..100).map { LocationPoint(0.0, it * 0.001) }
        assertNull(addRouteStop(full, LocationPoint(0.0, 0.5)))
    }

    @Test
    fun moveRouteStop_edges_doNotMove() {
        assertEquals(threeStops, moveRouteStop(threeStops, 0, -1))
        assertEquals(threeStops, moveRouteStop(threeStops, 2, 1))
    }

    @Test
    fun moveRouteStop_middle_swaps() {
        val moved = moveRouteStop(threeStops, 1, -1)
        assertEquals(threeStops[1], moved[0])
        assertEquals(threeStops[0], moved[1])
        assertEquals(threeStops[2], moved[2])
    }

    @Test
    fun removeRouteStop_removesOnlyThatIndex() {
        val removed = removeRouteStop(threeStops, 1)
        assertEquals(listOf(threeStops[0], threeStops[2]), removed)
    }

    @Test
    fun speedConversion_kmhToMps_migrationHelper() {
        // speedToMps survives only to migrate old km/h data.
        assertEquals(1.39, speedToMps(5.0), 0.01)
        assertEquals(16.67, speedToMps(60.0), 0.01)
    }

    @Test
    fun customSpeed_bounds_mps() {
        assertFalse(isValidSpeedMps(0.0))
        assertFalse(isValidSpeedMps(0.49))
        assertFalse(isValidSpeedMps(51.0))
        assertTrue(isValidSpeedMps(0.5))
        assertTrue(isValidSpeedMps(50.0))
        assertTrue(isValidSpeedMps(SPEED_WALK_MPS))
        assertTrue(isValidSpeedMps(SPEED_CAR_MPS))
    }

    @Test
    fun nextPingPongDistance_forward_turnsAtEnd() {
        val (distance, reversed) = nextPingPongDistance(990.0, false, 5.0, 10.0, 1000.0)
        assertEquals(960.0, distance, 0.001)
        assertTrue(reversed)
    }

    @Test
    fun nextPingPongDistance_backwards_turnsAtStart() {
        val (distance, reversed) = nextPingPongDistance(10.0, true, 5.0, 10.0, 1000.0)
        assertEquals(40.0, distance, 0.001)
        assertFalse(reversed)
    }

    @Test
    fun nextPingPongDistance_midRoute_keepsDirection_zeroTotalStays() {
        val (mid, revMid) = nextPingPongDistance(100.0, false, 5.0, 10.0, 1000.0)
        assertEquals(150.0, mid, 0.001)
        assertFalse(revMid)
        assertEquals(0.0 to false, nextPingPongDistance(0.0, false, 5.0, 10.0, 0.0))
    }

    @Test
    fun stationIndexWhenReversing_headingForNextStop() {
        val leg = haversineMeters(threeStops[0], threeStops[1])
        assertEquals(1, stationIndexWhenReversing(threeStops, 0.0))
        assertEquals(2, stationIndexWhenReversing(threeStops, leg * 1.5))
        assertEquals(3, stationIndexWhenReversing(threeStops, 999_999.0))
    }

    @Test
    fun routeStationNumber_forward_midRoute_isNextStopAhead() {
        // 1.5 legs in, walking forward: the next stop
        // ahead is the third one.
        val leg = haversineMeters(threeStops[0], threeStops[1])
        assertEquals(3, routeStationNumber(threeStops, leg * 1.5, false))
    }

    @Test
    fun routeStationNumber_reversed_midRoute_isNextStopBehind() {
        // Same folded distance, walking backwards: the
        // next stop behind is the second one — the forward
        // branch would have said the third, a stop already
        // passed (v1.0.17 F1).
        val leg = haversineMeters(threeStops[0], threeStops[1])
        assertEquals(2, routeStationNumber(threeStops, leg * 1.5, true))
    }

    @Test
    fun routeStationNumber_reversed_atStart_isOne() {
        assertEquals(1, routeStationNumber(threeStops, 0.0, true))
    }

    @Test
    fun routeStationNumber_forward_atEnd_isStopCount() {
        assertEquals(3, routeStationNumber(threeStops, 999_999.0, false))
    }

    @Test
    fun subRoutePointsBetween_emptyWhenReversedRange() {
        assertTrue(subRoutePointsBetween(threeStops, 500.0, 100.0).isEmpty())
        val leg = haversineMeters(threeStops[0], threeStops[1])
        val legPoints = subRoutePointsBetween(threeStops, 0.0, leg)
        assertEquals(2, legPoints.size)
        assertEquals(threeStops[0], legPoints.first())
        assertEquals(threeStops[1], legPoints.last())
    }

    @Test
    fun routeWalkState_oldLoopMigrates_newEndModeRoundTrips() {
        val oldJson = "{\"routeId\":\"r1\",\"name\":\"t\",\"stops\":" +
            "[{\"lat\":0.0,\"lon\":0.0},{\"lat\":0.0,\"lon\":0.01}]," +
            "\"distance\":0.0,\"speedMps\":1.4,\"loop\":true,\"startedAt\":1000}"
        val migrated = decodeRouteWalkState(oldJson)!!
        assertEquals(END_LOOP, migrated.endMode)
        assertFalse(migrated.reversed)
        val state = RouteWalkState("r1", "t", threeStops, 100.0, 1.4, END_PINGPONG, true, 1000L)
        val back = decodeRouteWalkState(encodeRouteWalkState(state))!!
        assertEquals(END_PINGPONG, back.endMode)
        assertTrue(back.reversed)
    }

    @Test
    fun savedRoute_encodeDecode_roundTrip() {
        val route = newSavedRoute("Test", threeStops, 1000L)
        val decoded = decodeSavedRoutes(encodeSavedRoutes(listOf(route)))
        assertEquals(1, decoded.size)
        assertEquals("Test", decoded[0].name)
        assertEquals(threeStops, decoded[0].stops)
    }

    @Test
    fun savedRoute_badJson_isEmpty() {
        assertTrue(decodeSavedRoutes("not json").isEmpty())
        assertTrue(decodeSavedRoutes("[{\"stops\":[]}]").isEmpty())
    }

    @Test
    fun savedRoute_nonObjectRow_isSkipped() {
        // v1.0.48 F4: a stray value in the array used to throw
        // and wipe the whole saved-route list.
        val route = newSavedRoute("Test", threeStops, 1000L)
        val good = encodeSavedRoutes(listOf(route))
        val decoded = decodeSavedRoutes(good.dropLast(1) + ",\"oops\"]")
        assertEquals(1, decoded.size)
        assertEquals("Test", decoded[0].name)
    }

    @Test
    fun savedRoute_full_returnsNull() {
        val full = (1..20).map { newSavedRoute("R$it", threeStops, it.toLong()) }
        assertNull(addSavedRoute(full, newSavedRoute("One more", threeStops, 99L)))
    }

    @Test
    fun walkState_encodeDecode_roundTrip() {
        val state = RouteWalkState("id", "Walk", threeStops, 123.5, 1.39, END_STOP, false, 1000L)
        val decoded = decodeRouteWalkState(encodeRouteWalkState(state))
        assertEquals(state, decoded)
    }

    @Test
    fun walkState_badJson_isNull() {
        assertNull(decodeRouteWalkState("not json"))
        assertNull(decodeRouteWalkState("{\"stops\":[]}"))
    }

    @Test
    fun stops_encodeDecode_roundTrip() {
        val decoded = decodeStops(encodeStops(threeStops))
        assertEquals(threeStops, decoded)
        assertTrue(decodeStops("garbage").isEmpty())
    }

    @Test
    fun progressFraction_half() {
        assertEquals(0.5f, routeProgressFraction(500.0, 1000.0))
    }

    @Test
    fun progressFraction_zeroTotal_isZero_notNaN() {
        // A route of identical stops has total 0: covered / 0
        // is NaN, and coerceIn cannot catch NaN — the helper
        // must return 0 instead (v1.0.13 F3).
        val fraction = routeProgressFraction(0.0, 0.0)
        assertEquals(0f, fraction)
        assertFalse(fraction.isNaN())
    }

    @Test
    fun progressFraction_overTotal_clampedToOne() {
        assertEquals(1f, routeProgressFraction(1500.0, 1000.0))
    }

    // v1.0.21 F5: the re-entry display seed takes the running
    // feed from the persisted records, same priority as
    // resumeDecision (marks > route > point).
    private val mock = ActiveMock(1.0, 2.0, 5000L)
    private val routeWalk = RouteWalkState(
        "r1", "route", threeStops, 100.0, 1.4, END_STOP, false, 6000L
    )
    private val marksWalk = MarksWalkState(
        "m1", "marks", threeStops, DisguiseSettings(), 50.0, 1, 0L, 1.4, false, 7000L
    )

    @Test
    fun seed_marksBeatsRoute() {
        val seed = runningDisplaySeed(mock, routeWalk, marksWalk)!!
        assertEquals(RunningDisplayKind.MARKS, seed.kind)
        assertEquals("marks", seed.name)
        assertEquals(7000L, seed.startedAtMillis)
    }

    @Test
    fun seed_routeBeatsPoint() {
        val seed = runningDisplaySeed(mock, routeWalk, null)!!
        assertEquals(RunningDisplayKind.ROUTE, seed.kind)
        assertEquals("route", seed.name)
        assertEquals(100.0, seed.distanceMeters, 0.001)
        assertEquals(6000L, seed.startedAtMillis)
    }

    @Test
    fun seed_pointOnly() {
        val seed = runningDisplaySeed(mock, null, null)!!
        assertEquals(RunningDisplayKind.POINT, seed.kind)
        assertEquals(LocationPoint(1.0, 2.0), seed.currentPoint)
        assertEquals(5000L, seed.startedAtMillis)
    }

    @Test
    fun seed_none_isNull() {
        assertNull(runningDisplaySeed(null, null, null))
    }

    @Test
    fun seed_route_currentPointFollowsDistance() {
        // 100 m along threeStops is a fraction of the first
        // leg (~1112 m), so the current point is the same
        // interpolation pointAlongRoute gives.
        val seed = runningDisplaySeed(null, routeWalk, null)!!
        val expected = pointAlongRoute(threeStops, 100.0)!!
        assertEquals(expected.latitude, seed.currentPoint.latitude, 0.000001)
        assertEquals(expected.longitude, seed.currentPoint.longitude, 0.000001)
    }

    @Test
    fun seed_marksSmooth_currentPointAlongLine() {
        val seed = runningDisplaySeed(null, null, marksWalk)!!
        val expected = pointAlongRoute(threeStops, 50.0)!!
        assertEquals(expected.latitude, seed.currentPoint.latitude, 0.000001)
        assertEquals(expected.longitude, seed.currentPoint.longitude, 0.000001)
    }

    @Test
    fun seed_marksJump_currentPointIsIndexedMark() {
        val jump = marksWalk.copy(disguise = DisguiseSettings(moveMode = MOVE_JUMP))
        val seed = runningDisplaySeed(null, null, jump)!!
        assertEquals(threeStops[1], seed.currentPoint)
    }

    // v1.1.45 L3: the newest-started valid record wins, not
    // the kind. A stale marks record left behind by a
    // kill mid-switch must not top a point feed that
    // started after it.
    @Test
    fun seed_newerPointBeatsOlderMarks() {
        val freshPoint = mock.copy(startedAtMillis = 9000L)
        val seed = runningDisplaySeed(freshPoint, null, marksWalk)!!
        assertEquals(RunningDisplayKind.POINT, seed.kind)
        assertEquals(9000L, seed.startedAtMillis)
    }

    @Test
    fun seed_newerRouteBeatsOlderMarks() {
        val freshRoute = routeWalk.copy(startedAt = 8000L)
        val seed = runningDisplaySeed(mock, freshRoute, marksWalk)!!
        assertEquals(RunningDisplayKind.ROUTE, seed.kind)
        assertEquals(8000L, seed.startedAtMillis)
    }

    @Test
    fun seed_tieBreakMarksWins() {
        val tied = runningDisplaySeed(
            mock.copy(startedAtMillis = 7000L),
            routeWalk.copy(startedAt = 7000L),
            marksWalk
        )!!
        assertEquals(RunningDisplayKind.MARKS, tied.kind)
    }
}
