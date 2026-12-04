package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Step 1 scaffold tests: the point helpers are pure functions. */
class LocationPointTest {

    @Test
    fun formatPointKeepsSixDecimals() {
        assertEquals(
            "1.344676, 103.855900",
            formatPoint(LocationPoint(1.344676, 103.8559))
        )
    }

    @Test
    fun validPointInsideRanges() {
        assertTrue(isValidPoint(LocationPoint(1.344676, 103.8559)))
        assertTrue(isValidPoint(LocationPoint(-90.0, -180.0)))
        assertTrue(isValidPoint(LocationPoint(90.0, 180.0)))
    }

    @Test
    fun invalidPointOutsideRanges() {
        assertFalse(isValidPoint(LocationPoint(91.0, 0.0)))
        assertFalse(isValidPoint(LocationPoint(0.0, 181.0)))
    }

    @Test
    fun encodeDecodePointRoundTrip() {
        val point = LocationPoint(1.344676123, 103.855987654)
        assertEquals(point, decodeLocationPoint(encodeLocationPoint(point)))
    }

    @Test
    fun decodePointBadTextIsNull() {
        assertEquals(null, decodeLocationPoint(""))
        assertEquals(null, decodeLocationPoint("1.0"))
        assertEquals(null, decodeLocationPoint("abc,def"))
        assertEquals(null, decodeLocationPoint("1.0,2.0,3.0"))
    }

    @Test
    fun decodePointOutOfRangeIsNull() {
        assertEquals(null, decodeLocationPoint("91.0,0.0"))
        assertEquals(null, decodeLocationPoint("0.0,181.0"))
    }

    @Test
    fun encodeDecodePointsRoundTrip() {
        val points = listOf(
            LocationPoint(1.1, 103.1),
            LocationPoint(-33.8688, 151.2093),
            LocationPoint(90.0, 180.0)
        )
        assertEquals(points, decodeLocationPoints(encodeLocationPoints(points)))
    }

    @Test
    fun decodePointsSkipsBadSegments() {
        assertEquals(
            listOf(LocationPoint(1.0, 2.0)),
            decodeLocationPoints("1.0,2.0;bad;91.0,0.0")
        )
    }

    @Test
    fun encodeDecodeEmptyPoints() {
        assertEquals("", encodeLocationPoints(emptyList()))
        assertEquals(emptyList<LocationPoint>(), decodeLocationPoints(""))
    }
}
