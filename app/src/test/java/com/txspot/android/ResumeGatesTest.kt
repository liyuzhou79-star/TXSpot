package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResumeGatesTest {

    @Test
    fun bothGatesOpen_returnsNull() {
        assertNull(closedResumeGates(mockSelected = true, locationGranted = true))
    }

    @Test
    fun mockAppMissing_onlyMockFlag() {
        assertEquals(
            ClosedResumeGates(mockMissing = true, locationMissing = false),
            closedResumeGates(mockSelected = false, locationGranted = true)
        )
    }

    @Test
    fun locationMissing_onlyLocationFlag() {
        assertEquals(
            ClosedResumeGates(mockMissing = false, locationMissing = true),
            closedResumeGates(mockSelected = true, locationGranted = false)
        )
    }

    @Test
    fun bothMissing_bothFlags() {
        assertEquals(
            ClosedResumeGates(mockMissing = true, locationMissing = true),
            closedResumeGates(mockSelected = false, locationGranted = false)
        )
    }
}
