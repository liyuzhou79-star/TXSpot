package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which mode the merged dynamic-route page (v1.1.38)
 * opens in: the requested mode when it names a real
 * mode, otherwise the last-used mode, otherwise route.
 */
class DynamicRouteTest {

    @Test
    fun requestedRoute_winsOverLastMarks() {
        assertEquals(KIND_ROUTE, resolveDynamicMode(KIND_ROUTE, KIND_MARKS))
    }

    @Test
    fun requestedMarks_winsOverLastRoute() {
        assertEquals(KIND_MARKS, resolveDynamicMode(KIND_MARKS, KIND_ROUTE))
    }

    @Test
    fun unknownRequested_fallsBackToLastMarks() {
        assertEquals(KIND_MARKS, resolveDynamicMode("bogus", KIND_MARKS))
    }

    @Test
    fun unknownRequestedAndUnknownLast_defaultsToRoute() {
        assertEquals(KIND_ROUTE, resolveDynamicMode("bogus", "bogus"))
    }

    @Test
    fun emptyRequested_fallsBackToLastRoute() {
        assertEquals(KIND_ROUTE, resolveDynamicMode("", KIND_ROUTE))
    }

    @Test
    fun emptyRequestedAndEmptyLast_defaultsToRoute() {
        assertEquals(KIND_ROUTE, resolveDynamicMode("", ""))
    }
}
