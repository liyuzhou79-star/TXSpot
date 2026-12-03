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
    fun nextRouteDistance_endLoop_wraps() {
        val next = nextRouteDistance(990.0, 5.0, 10.0, 1000.0, true)
        assertEquals(40.0, next!!, 0.001)
    }

    @Test
    fun addRouteStop_full_returnsNull() {
        val full = (1..10).map { LocationPoint(0.0, it * 0.001) }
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
    fun speedConversion_walk_isAbout1_39() {
        assertEquals(1.39, speedToMps(SPEED_WALK_KMH), 0.01)
        assertEquals(16.67, speedToMps(SPEED_CAR_KMH), 0.01)
    }

    @Test
    fun customSpeed_bounds() {
        assertFalse(isValidSpeedKmh(0.0))
        assertFalse(isValidSpeedKmh(201.0))
        assertTrue(isValidSpeedKmh(1.0))
        assertTrue(isValidSpeedKmh(200.0))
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
    fun savedRoute_full_returnsNull() {
        val full = (1..20).map { newSavedRoute("R$it", threeStops, it.toLong()) }
        assertNull(addSavedRoute(full, newSavedRoute("One more", threeStops, 99L)))
    }

    @Test
    fun walkState_encodeDecode_roundTrip() {
        val state = RouteWalkState("id", "Walk", threeStops, 123.5, 1.39, true, 1000L)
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
}
