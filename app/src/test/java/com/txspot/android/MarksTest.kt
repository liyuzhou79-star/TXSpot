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
        speedKmh = 15.0,
        speedJitterEnabled = true,
        loop = true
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
    fun nextJumpIndex_middle_plusOne_endNull_loopWraps() {
        assertEquals(1, nextJumpIndex(0, 3, false))
        assertNull(nextJumpIndex(2, 3, false))
        assertEquals(0, nextJumpIndex(2, 3, true))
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
        assertEquals(JITTER_SMALL, back.jitterLevel)
        assertEquals(300, back.dwellSeconds)
        assertEquals(SPEED_WALK_KMH, back.speedKmh, 0.0)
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
    fun walkState_badJson_decodesToNull() {
        assertNull(decodeMarksWalkState("not json"))
        assertNull(decodeMarksWalkState("{\"points\":[]}"))
    }
}
