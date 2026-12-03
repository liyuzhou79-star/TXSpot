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
}
