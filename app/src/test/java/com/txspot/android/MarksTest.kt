package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class MarksTest {

    private val threeMarks = listOf(
        LocationPoint(0.0, 0.0),
        LocationPoint(0.0, 0.01),
        LocationPoint(0.0, 0.02)
    )

    private val disguise = DisguiseSettings(
        moveMode = MOVE_JUMP,
        jitterEnabled = true,
        jitterLevel = JITTER_MEDIUM,
        dwellSeconds = 10,
        speedMps = 4.0,
        speedJitterEnabled = true,
        endMode = END_LOOP
    )

    @Test
    fun jitterMetersFor_levels_are10_30_80() {
        assertEquals(10.0, jitterMetersFor(JITTER_SMALL), 0.0)
        assertEquals(30.0, jitterMetersFor(JITTER_MEDIUM), 0.0)
        assertEquals(80.0, jitterMetersFor(JITTER_LARGE), 0.0)
        assertEquals(10.0, jitterMetersFor("bogus"), 0.0)
    }

    @Test
    fun jitterPoint_zeroMeters_returnsSamePoint() {
        val point = LocationPoint(39.9042, 116.4074)
        assertEquals(point, jitterPoint(point, 0.0, Random(1)))
    }

    @Test
    fun jitterPoint_seeded_staysWithinRadius() {
        val point = LocationPoint(39.9042, 116.4074)
        repeat(50) { seed ->
            val jittered = jitterPoint(point, 30.0, Random(seed.toLong()))
            val drift = haversineMeters(point, jittered)
            assertTrue("drift $drift over 30 m", drift <= 31.0)
            assertTrue(isValidPoint(jittered))
        }
    }

    @Test
    fun jitterPoint_nearPole_staysValid() {
        val point = LocationPoint(89.9, 0.0)
        repeat(20) { seed ->
            assertTrue(isValidPoint(jitterPoint(point, 80.0, Random(seed.toLong()))))
        }
    }

    @Test
    fun effectiveSpeed_noJitter_isExact() {
        assertEquals(5.0, effectiveSpeedMps(5.0, false, Random(1)), 0.0)
    }

    @Test
    fun effectiveSpeed_jitter_staysWithin15Percent() {
        repeat(50) { seed ->
            val speed = effectiveSpeedMps(10.0, true, Random(seed.toLong()))
            assertTrue("speed $speed out of ±15%", speed in 8.5..11.5)
        }
    }

    @Test
    fun addMark_fullAt100_refuses() {
        val full = List(MAX_MARKS) { LocationPoint(0.0, it * 0.001) }
        assertNull(addMark(full, LocationPoint(1.0, 1.0)))
        val almost = full.dropLast(1)
        assertEquals(MAX_MARKS, addMark(almost, LocationPoint(1.0, 1.0))!!.size)
    }

    @Test
    fun cumulativeDistanceToIndex_firstIsZero_restAreLegSums() {
        assertEquals(0.0, cumulativeDistanceToIndex(threeMarks, 0), 0.0)
        val leg = haversineMeters(threeMarks[0], threeMarks[1])
        assertEquals(leg, cumulativeDistanceToIndex(threeMarks, 1), 0.01)
        assertEquals(leg * 2, cumulativeDistanceToIndex(threeMarks, 2), 0.01)
    }

    @Test
    fun markDistanceAlongPath_noTable_usesCumulativeLegs() {
        val leg = haversineMeters(threeMarks[0], threeMarks[1])
        assertEquals(0.0, markDistanceAlongPath(null, threeMarks, 0), 0.0)
        assertEquals(leg, markDistanceAlongPath(null, threeMarks, 1), 0.01)
        assertEquals(leg * 2, markDistanceAlongPath(null, threeMarks, 2), 0.01)
    }

    @Test
    fun markDistanceAlongPath_tableValue_wins() {
        // A rounded walk's trigger distances sit a little
        // past each corner: the table value, not the
        // straight legs, is where the walker stands.
        val table = listOf(0.0, 900.0, 1800.0)
        assertEquals(900.0, markDistanceAlongPath(table, threeMarks, 1), 0.0)
        assertEquals(1800.0, markDistanceAlongPath(table, threeMarks, 2), 0.0)
    }

    @Test
    fun markDistanceAlongPath_shortTable_fallsBackToLegs() {
        val leg = haversineMeters(threeMarks[0], threeMarks[1])
        assertEquals(leg * 2, markDistanceAlongPath(listOf(0.0), threeMarks, 2), 0.01)
    }

    @Test
    fun nextSameSpotMarkIndex_duplicateNext_returnsIt() {
        val a = LocationPoint(39.0, 116.0)
        val b = LocationPoint(39.01, 116.01)
        val points = listOf(a, a, b)
        assertEquals(1, nextSameSpotMarkIndex(null, points, 0, 0.0, false))
    }

    @Test
    fun nextSameSpotMarkIndex_thirdDuplicate_chainsOn() {
        val a = LocationPoint(39.0, 116.0)
        val b = LocationPoint(39.01, 116.01)
        val points = listOf(a, a, a, b)
        assertEquals(2, nextSameSpotMarkIndex(null, points, 1, 0.0, false))
    }

    @Test
    fun nextSameSpotMarkIndex_distinctNext_returnsMinusOne() {
        val a = LocationPoint(39.0, 116.0)
        val b = LocationPoint(39.01, 116.01)
        val points = listOf(a, b)
        assertEquals(-1, nextSameSpotMarkIndex(null, points, 0, 0.0, false))
    }

    @Test
    fun nextSameSpotMarkIndex_reversed_looksBackwards() {
        val a = LocationPoint(39.0, 116.0)
        val b = LocationPoint(39.01, 116.01)
        val points = listOf(a, b, b)
        assertEquals(
            1,
            nextSameSpotMarkIndex(
                null, points, 2, cumulativeDistanceToIndex(points, 2), true
            )
        )
    }

    @Test
    fun nextSameSpotMarkIndex_reversedDistinct_returnsMinusOne() {
        val a = LocationPoint(39.0, 116.0)
        val b = LocationPoint(39.01, 116.01)
        val c = LocationPoint(39.02, 116.02)
        val points = listOf(a, b, c)
        assertEquals(
            -1,
            nextSameSpotMarkIndex(
                null, points, 2, cumulativeDistanceToIndex(points, 2), true
            )
        )
    }

    @Test
    fun nextSameSpotMarkIndex_lastMark_returnsMinusOne() {
        val a = LocationPoint(39.0, 116.0)
        val b = LocationPoint(39.01, 116.01)
        val points = listOf(a, b)
        assertEquals(
            -1,
            nextSameSpotMarkIndex(
                null, points, 1, cumulativeDistanceToIndex(points, 1), false
            )
        )
    }

    @Test
    fun nextSameSpotMarkIndex_roundedTable_usesTableValue() {
        val a = LocationPoint(39.0, 116.0)
        val b = LocationPoint(39.01, 116.01)
        val points = listOf(a, a, b)
        val table = listOf(0.0, 0.0, 1500.0)
        assertEquals(1, nextSameSpotMarkIndex(table, points, 0, 0.0, false))
        assertEquals(-1, nextSameSpotMarkIndex(table, points, 1, 0.0, false))
    }

    @Test
    fun skipTurnDwellAtSameMark_justDwelledEndMark_skips() {
        assertTrue(skipTurnDwellAtSameMark(2, 2, 1_700_000_000_000L))
    }

    @Test
    fun skipTurnDwellAtSameMark_startEndOnWayBack_skips() {
        assertTrue(skipTurnDwellAtSameMark(0, 0, 1_700_000_000_000L))
    }

    @Test
    fun skipTurnDwellAtSameMark_differentMark_doesNotSkip() {
        assertFalse(skipTurnDwellAtSameMark(1, 2, 1_700_000_000_000L))
    }

    @Test
    fun skipTurnDwellAtSameMark_noTurn_doesNotSkip() {
        assertFalse(skipTurnDwellAtSameMark(2, -1, 1_700_000_000_000L))
    }

    @Test
    fun skipTurnDwellAtSameMark_midLeg_doesNotSkip() {
        assertFalse(skipTurnDwellAtSameMark(2, 2, 0L))
    }

    @Test
    fun crossedStopIndex_noCross_isMinusOne() {
        assertEquals(-1, crossedStopIndex(0.0, 100.0, threeMarks))
    }

    @Test
    fun crossedStopIndex_landingExactlyOnStop_hitsIt() {
        val leg = haversineMeters(threeMarks[0], threeMarks[1])
        assertEquals(1, crossedStopIndex(0.0, leg, threeMarks))
        assertEquals(2, crossedStopIndex(leg, leg * 2, threeMarks))
    }

    @Test
    fun crossedStopIndex_jumpOverWholeLeg_hitsItsEnd() {
        val leg = haversineMeters(threeMarks[0], threeMarks[1])
        assertEquals(1, crossedStopIndex(0.0, leg * 1.5, threeMarks))
    }

    @Test
    fun nextJumpIndex_stop_endIsNull_loopWraps() {
        assertEquals(1 to false, nextJumpIndex(0, 3, false, END_STOP))
        assertNull(nextJumpIndex(2, 3, false, END_STOP))
        assertEquals(0 to false, nextJumpIndex(2, 3, false, END_LOOP))
    }

    @Test
    fun nextJumpIndex_singleMark_isNull() {
        // One mark alone has nowhere to jump to: stop and
        // ping-pong return null, which used to end the walk
        // (finishMarks) right after the first dwell. The
        // service now guards a single mark before stepping,
        // so it keeps feeding instead. Loop is the exception:
        // one mark loops to itself, which is also a feed.
        assertNull(nextJumpIndex(0, 1, false, END_STOP))
        assertNull(nextJumpIndex(0, 1, false, END_PINGPONG))
        assertEquals(0 to false, nextJumpIndex(0, 1, false, END_LOOP))
    }

    @Test
    fun nextJumpIndex_pingpong_turnsAtBothEnds() {
        // Forward to the last mark, then turn and walk back.
        assertEquals(1 to true, nextJumpIndex(2, 3, false, END_PINGPONG))
        assertEquals(0 to true, nextJumpIndex(1, 3, true, END_PINGPONG))
        // Back at the first mark, turn and walk forward again.
        assertEquals(1 to false, nextJumpIndex(0, 3, true, END_PINGPONG))
        // One mark alone has nowhere to jump to.
        assertNull(nextJumpIndex(0, 1, false, END_PINGPONG))
        assertNull(nextJumpIndex(0, 1, false, END_STOP))
    }

    @Test
    fun loopWrapArrivalMark_noWrap_returnsMinusOne() {
        // A forward step that stays inside the path arrives
        // at no end mark; a step that goes nowhere does not
        // wrap either.
        assertEquals(-1, loopWrapArrivalMark(END_LOOP, 100.0, 150.0, 300.0, 3))
        assertEquals(-1, loopWrapArrivalMark(END_LOOP, 100.0, 100.0, 300.0, 3))
    }

    @Test
    fun loopWrapArrivalMark_wrap_returnsLastMark() {
        // The step crossed the end of the path and landed
        // back near the start: it arrived at the last mark,
        // so that mark gets its dwell like every other mark.
        assertEquals(2, loopWrapArrivalMark(END_LOOP, 290.0, 10.0, 300.0, 3))
    }

    @Test
    fun loopWrapArrivalMark_alreadySittingOnLastMark_returnsFirstMark() {
        // The walk was already sitting on the last mark
        // (distance == total, left there by that mark's own
        // dwell): the step leaves the last mark and arrives
        // at the first one, not at the last mark again.
        assertEquals(0, loopWrapArrivalMark(END_LOOP, 300.0, 10.0, 300.0, 3))
    }

    @Test
    fun loopWrapArrivalMark_nonLoopOrSingleMark_returnsMinusOne() {
        assertEquals(-1, loopWrapArrivalMark(END_STOP, 290.0, 10.0, 300.0, 3))
        assertEquals(-1, loopWrapArrivalMark(END_PINGPONG, 290.0, 10.0, 300.0, 3))
        assertEquals(-1, loopWrapArrivalMark(END_LOOP, 0.0, 0.0, 0.0, 1))
    }

    @Test
    fun disguise_defaults_areBalanced_notExtreme() {
        val d = DisguiseSettings()
        assertTrue(d.jitterEnabled)
        assertEquals(JITTER_MEDIUM, d.jitterLevel)
        assertEquals(10, d.dwellSeconds)
        assertEquals(SPEED_WALK_MPS, d.speedMps, 0.0)
        assertTrue(d.speedJitterEnabled)
        assertEquals(END_STOP, d.endMode)
        assertFalse(d.cornerArc)
    }

    @Test
    fun disguise_oldKmhAndLoop_migrate() {
        val kmh = DisguiseSettings.fromJsonString("{\"speedKmh\":36}")
        assertEquals(10.0, kmh.speedMps, 0.001)
        val loop = DisguiseSettings.fromJsonString("{\"loop\":true}")
        assertEquals(END_LOOP, loop.endMode)
        val noLoop = DisguiseSettings.fromJsonString("{\"loop\":false}")
        assertEquals(END_STOP, noLoop.endMode)
    }

    @Test
    fun crossedStopIndexReversed_hitsStopsGoingBack() {
        val leg = haversineMeters(threeMarks[0], threeMarks[1])
        assertEquals(1, crossedStopIndexReversed(leg * 2, leg * 0.5, threeMarks))
        assertEquals(-1, crossedStopIndexReversed(leg * 2, leg * 1.5, threeMarks))
        assertEquals(-1, crossedStopIndexReversed(leg * 0.5, leg * 2, threeMarks))
    }

    @Test
    fun cornerArcRadius_capsAt30m_andQuarterOfShortLeg() {
        assertEquals(25.0, cornerArcRadius(100.0, 100.0), 0.001)
        assertEquals(30.0, cornerArcRadius(200.0, 200.0), 0.001)
        assertEquals(10.0, cornerArcRadius(40.0, 200.0), 0.001)
    }

    @Test
    fun arcCornerPoints_rightAngle_ninePointsInsideRadius() {
        val prev = LocationPoint(0.0, 0.0)
        val vertex = LocationPoint(0.0, 0.01)
        val next = LocationPoint(0.01, 0.01)
        val arc = arcCornerPoints(prev, vertex, next)
        assertEquals(9, arc.size)
        assertTrue(haversineMeters(arc.first(), vertex) > 20.0)
        arc.forEach { point ->
            assertTrue(haversineMeters(point, vertex) <= 31.0)
        }
        var arcLen = 0.0
        for (i in 1 until arc.size) arcLen += haversineMeters(arc[i - 1], arc[i])
        assertTrue("arc $arcLen should be shorter than the 60 m corner", arcLen < 60.0)
        assertTrue("arc $arcLen should still cover the turn", arcLen > 40.0)
    }

    @Test
    fun arcCornerPoints_straight_returnsTwoTangents_zeroLegReturnsVertex() {
        val straight = arcCornerPoints(
            LocationPoint(0.0, 0.0),
            LocationPoint(0.0, 0.01),
            LocationPoint(0.0, 0.02)
        )
        assertEquals(2, straight.size)
        val zero = arcCornerPoints(
            LocationPoint(0.0, 0.01),
            LocationPoint(0.0, 0.01),
            LocationPoint(0.01, 0.01)
        )
        assertEquals(listOf(LocationPoint(0.0, 0.01)), zero)
    }

    @Test
    fun smoothedMarksPath_keepsEnds_shortensCorners() {
        val points = listOf(
            LocationPoint(0.0, 0.0),
            LocationPoint(0.0, 0.01),
            LocationPoint(0.01, 0.01)
        )
        val smoothed = smoothedMarksPath(points)
        assertEquals(points.first(), smoothed.first())
        assertEquals(points.last(), smoothed.last())
        assertEquals(11, smoothed.size)
        var smoothedLen = 0.0
        for (i in 1 until smoothed.size) smoothedLen += haversineMeters(smoothed[i - 1], smoothed[i])
        assertTrue(smoothedLen < routeLengthMeters(points))
        assertEquals(points.take(2), smoothedMarksPath(points.take(2)))
    }

    @Test
    fun disguise_roundTrip_keepsEverything() {
        val back = DisguiseSettings.fromJsonString(encodeDisguise(disguise))
        assertEquals(disguise, back)
    }

    @Test
    fun disguise_missingFields_fallBackToDefaults() {
        val back = DisguiseSettings.fromJsonString("{}")
        assertEquals(DisguiseSettings(), back)
    }

    @Test
    fun disguise_badValues_fallBackToDefaults() {
        val back = DisguiseSettings.fromJsonString(
            "{\"moveMode\":\"teleport\",\"jitterLevel\":\"huge\"," +
                "\"dwellSeconds\":9999,\"speedKmh\":9999}"
        )
        assertEquals(MOVE_SMOOTH, back.moveMode)
        assertEquals(JITTER_MEDIUM, back.jitterLevel)
        assertEquals(300, back.dwellSeconds)
        // 9999 km/h migrates to m/s then clamps to the 50 m/s cap.
        assertEquals(50.0, back.speedMps, 0.0)
    }

    @Test
    fun template_roundTrip_keepsPointsAndDisguise() {
        val template = newMarksTemplate("上班路", threeMarks, disguise, 1000L)
        val back = marksTemplateFromJson(marksTemplateToJson(template))!!
        assertEquals(template.id, back.id)
        assertEquals("上班路", back.name)
        assertEquals(threeMarks, back.points)
        assertEquals(disguise, back.disguise)
        assertEquals(1000L, back.createdAt)
    }

    @Test
    fun template_badJson_decodesToEmptyList() {
        assertTrue(decodeMarksTemplates("not json").isEmpty())
        assertTrue(decodeMarksTemplates("[{\"points\":[]}]").isEmpty())
    }

    @Test
    fun template_nonObjectRow_isSkipped() {
        // v1.0.48 F4: a stray value in the array used to throw
        // and wipe the whole marks-template list.
        val template = newMarksTemplate("上班路", threeMarks, disguise, 1000L)
        val good = encodeMarksTemplates(listOf(template))
        val decoded = decodeMarksTemplates(good.dropLast(1) + ",42]")
        assertEquals(1, decoded.size)
        assertEquals("上班路", decoded[0].name)
    }

    @Test
    fun template_add_fullAt20_refuses() {
        val full = List(MAX_TEMPLATES) {
            newMarksTemplate("t$it", threeMarks, disguise, it.toLong())
        }
        assertNull(addMarksTemplate(full, newMarksTemplate("one more", threeMarks, disguise, 99L)))
    }

    @Test
    fun template_renameAndRemove_work() {
        val one = newMarksTemplate("a", threeMarks, disguise, 1L)
        val two = newMarksTemplate("b", threeMarks, disguise, 2L)
        val renamed = renameMarksTemplate(listOf(one, two), one.id, "c")
        assertEquals("c", renamed.first { it.id == one.id }.name)
        assertEquals("b", renamed.first { it.id == two.id }.name)
        assertEquals(listOf(two), removeMarksTemplate(renamed, one.id))
    }

    @Test
    fun walkState_roundTrip_keepsProgress() {
        val state = MarksWalkState(
            templateId = "draft",
            name = "草稿",
            points = threeMarks,
            disguise = disguise,
            distanceMeters = 123.5,
            index = 1,
            dwellUntilMillis = 9999L,
            legSpeedMps = 4.0,
            startedAt = 5000L
        )
        val back = decodeMarksWalkState(encodeMarksWalkState(state))!!
        assertEquals(state, back)
    }

    @Test
    fun effectiveDisguise_presetIndex_returnsSameSettings() {
        assertEquals(disguise, effectiveDisguise(disguise, 0, ""))
        assertEquals(disguise, effectiveDisguise(disguise, 2, "999"))
    }

    @Test
    fun effectiveDisguise_validCustom_returnsCopyWithSpeed() {
        val out = effectiveDisguise(disguise, 3, "25")
        assertEquals(25.0, out!!.speedMps, 0.0)
        assertEquals(MOVE_JUMP, out.moveMode)
        assertEquals(10, out.dwellSeconds)
        assertEquals(25.5, effectiveDisguise(disguise, 3, "25.5")!!.speedMps, 0.0)
    }

    @Test
    fun effectiveDisguise_invalidCustom_returnsNull() {
        assertNull(effectiveDisguise(disguise, 3, "abc"))
        assertNull(effectiveDisguise(disguise, 3, ""))
        assertNull(effectiveDisguise(disguise, 3, "0"))
        assertNull(effectiveDisguise(disguise, 3, "999"))
        assertNull(effectiveDisguise(disguise, 3, "-5"))
    }

    @Test
    fun walkState_badJson_decodesToNull() {
        assertNull(decodeMarksWalkState("not json"))
        assertNull(decodeMarksWalkState("{\"points\":[]}"))
    }

    @Test
    fun smoothedMarkDistances_straightThree_returnsLegDistances() {
        val leg = haversineMeters(threeMarks[0], threeMarks[1])
        val distances = smoothedMarkDistances(threeMarks)
        assertEquals(3, distances.size)
        assertEquals(0.0, distances[0], 0.01)
        // Straight through: the arc is just the two tangent
        // points, and their midpoint is exactly the mark —
        // not 30 m past it.
        assertEquals(leg, distances[1], 0.01)
        assertEquals(2 * leg, distances[2], 0.01)
    }

    @Test
    fun smoothedMarkDistances_rightAngle_triggerIsArcMidpoint() {
        val points = listOf(
            LocationPoint(0.0, 0.0),
            LocationPoint(0.0, 0.01),
            LocationPoint(0.01, 0.01)
        )
        val leg = haversineMeters(points[0], points[1])
        val distances = smoothedMarkDistances(points)
        assertEquals(3, distances.size)
        assertEquals(0.0, distances[0], 0.01)
        // 90-degree corner, radius 30 m: the arc midpoint sits
        // (leg - 30) + half the arc (~23.5 m) along the path —
        // about 6.4 m before the straight-leg cumulative, which
        // is the distance the old code jumped on every corner.
        assertEquals(leg - 30.0 + 23.5, distances[1], 2.0)
        assertTrue(distances[1] < cumulativeDistanceToIndex(points, 1))
        assertEquals(
            routeLengthMeters(smoothedMarksPath(points)),
            distances[2],
            0.01
        )
    }

    @Test
    fun smoothedMarkDistances_twoPoints_fallsBackToLegs() {
        val distances = smoothedMarkDistances(threeMarks.take(2))
        assertEquals(2, distances.size)
        assertEquals(0.0, distances[0], 0.01)
        assertEquals(
            haversineMeters(threeMarks[0], threeMarks[1]),
            distances[1],
            0.01
        )
    }

    @Test
    fun crossedMarkIndex_forwardAndReversed() {
        val points = listOf(
            LocationPoint(0.0, 0.0),
            LocationPoint(0.0, 0.01),
            LocationPoint(0.01, 0.01)
        )
        val distances = smoothedMarkDistances(points)
        assertEquals(-1, crossedMarkIndex(0.0, 50.0, distances))
        assertEquals(1, crossedMarkIndex(0.0, 1120.0, distances))
        assertEquals(2, crossedMarkIndex(1106.0, 2300.0, distances))
        assertEquals(-1, crossedMarkIndexReversed(1120.0, 1120.0, distances))
        assertEquals(1, crossedMarkIndexReversed(1120.0, 50.0, distances))
        assertEquals(2, crossedMarkIndexReversed(2300.0, 1106.0, distances))
    }

    @Test
    fun marksWalkProgress_singleMark_hasNoProgress() {
        // One mark is not a walk: it feeds forever and
        // never finishes, so there is no bar to draw
        // (v1.0.19 F1) — null means "hide the bar".
        assertNull(marksWalkProgress(0, 1))
        assertNull(marksWalkProgress(0, 0))
    }

    @Test
    fun marksWalkProgress_fractionsAndClamp() {
        assertEquals(1f / 3f, marksWalkProgress(0, 3)!!, 0.001f)
        assertEquals(2f / 3f, marksWalkProgress(1, 3)!!, 0.001f)
        assertEquals(1f, marksWalkProgress(2, 3)!!, 0.001f)
        assertEquals(1f, marksWalkProgress(9, 3)!!, 0.001f)
        assertEquals(0f, marksWalkProgress(-2, 3)!!, 0.001f)
    }

    @Test
    fun headingMarkIndex_forwardAndReversed() {
        val points = listOf(
            LocationPoint(0.0, 0.0),
            LocationPoint(0.0, 0.01),
            LocationPoint(0.01, 0.01)
        )
        val distances = smoothedMarkDistances(points)
        assertEquals(1, headingMarkIndex(distances, 50.0, false))
        assertEquals(2, headingMarkIndex(distances, 1150.0, false))
        assertEquals(2, headingMarkIndex(distances, 99999.0, false))
        assertEquals(1, headingMarkIndex(distances, 1150.0, true))
        assertEquals(0, headingMarkIndex(distances, 50.0, true))
        assertEquals(0, headingMarkIndex(distances, 0.0, true))
    }

    // Live disguise (v1.0.58 F1): a running marks walk must
    // pick up Settings changes on the next step.

    @Test
    fun refreshMarksDisguise_speedChange_mergesAndReRollsLegSpeed() {
        val current = disguise.copy(speedMps = 10.0, speedJitterEnabled = false)
        val (merged, legSpeed) = refreshMarksDisguise(disguise, current, 4.0, Random(1))
        assertEquals(10.0, merged.speedMps, 0.0)
        assertEquals(10.0, legSpeed, 0.0)
    }

    @Test
    fun refreshMarksDisguise_jitterToggle_mergesButLegSpeedUnchanged() {
        val started = disguise.copy(jitterEnabled = false)
        val current = started.copy(jitterEnabled = true)
        val (merged, legSpeed) = refreshMarksDisguise(started, current, 4.0, Random(1))
        assertTrue(merged.jitterEnabled)
        assertEquals(4.0, legSpeed, 0.0)
    }

    @Test
    fun refreshMarksDisguise_cornerArcOnly_returnsStartedUnchanged() {
        val current = disguise.copy(cornerArc = true)
        val (merged, legSpeed) = refreshMarksDisguise(disguise, current, 4.0, Random(1))
        assertEquals(disguise, merged)
        assertEquals(4.0, legSpeed, 0.0)
    }

    @Test
    fun refreshMarksDisguise_dwellAndEndMode_merge() {
        val current = disguise.copy(dwellSeconds = 0, endMode = END_STOP)
        val (merged, legSpeed) = refreshMarksDisguise(disguise, current, 4.0, Random(1))
        assertEquals(0, merged.dwellSeconds)
        assertEquals(END_STOP, merged.endMode)
        assertEquals(4.0, legSpeed, 0.0)
    }

    @Test
    fun refreshMarksDisguise_moveModeAndJitterLevel_merge() {
        val current = disguise.copy(moveMode = MOVE_SMOOTH, jitterLevel = JITTER_LARGE)
        val (merged, _) = refreshMarksDisguise(disguise, current, 4.0, Random(1))
        assertEquals(MOVE_SMOOTH, merged.moveMode)
        assertEquals(JITTER_LARGE, merged.jitterLevel)
    }

    @Test
    fun refreshMarksDisguise_noChange_returnsAsWas() {
        val (merged, legSpeed) = refreshMarksDisguise(disguise, disguise, 4.0, Random(1))
        assertEquals(disguise, merged)
        assertEquals(4.0, legSpeed, 0.0)
    }

    @Test
    fun refreshMarksDisguise_speedJitterToggle_reRollsWithinRange() {
        val started = disguise.copy(speedJitterEnabled = false)
        val current = started.copy(speedJitterEnabled = true)
        val (merged, legSpeed) = refreshMarksDisguise(started, current, 4.0, Random(1))
        assertTrue(merged.speedJitterEnabled)
        assertTrue(legSpeed >= 4.0 * 0.85 && legSpeed <= 4.0 * 1.15)
    }

    @Test
    fun shiftDwellAfterPause_runningDwell_movesByPausedTime() {
        // Dwell ends at 10_000, paused at 4_000, resumed
        // at 64_000: the remaining 6 s now end at 70_000.
        assertEquals(70_000L, shiftDwellAfterPause(10_000L, 4_000L, 64_000L))
    }

    @Test
    fun shiftDwellAfterPause_noDwell_returnsAsWas() {
        assertEquals(0L, shiftDwellAfterPause(0L, 4_000L, 64_000L))
    }

    @Test
    fun shiftDwellAfterPause_dwellAlreadyOverAtPause_returnsAsWas() {
        // The dwell ended at 3_000, before the pause at
        // 4_000: nothing to shift, the walk moves on.
        assertEquals(3_000L, shiftDwellAfterPause(3_000L, 4_000L, 64_000L))
    }

    @Test
    fun shiftDwellAfterPause_zeroPause_returnsAsWas() {
        assertEquals(10_000L, shiftDwellAfterPause(10_000L, 4_000L, 4_000L))
    }

    @Test
    fun shiftDwellAfterPause_dwellEndsExactlyAtPause_returnsAsWas() {
        assertEquals(4_000L, shiftDwellAfterPause(4_000L, 4_000L, 64_000L))
    }
}
