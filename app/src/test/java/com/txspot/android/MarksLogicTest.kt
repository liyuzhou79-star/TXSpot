package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mark-logic pure functions (v1.1.44): which stops the
 * home map draws, and the stored last-used dynamic-route
 * mode cleaned up. The "28" badge in Los Angeles was a
 * stale marks draft drawn on an idle map while the feed
 * was in Singapore — an idle map must draw nothing.
 */
class MarksLogicTest {

    private val laMark = LocationPoint(34.0522, -118.2437)
    private val laMark2 = LocationPoint(33.9416, -118.4085)
    private val sgPoint = LocationPoint(1.357174, 103.846295)
    private val sgPoint2 = LocationPoint(1.3521, 103.8198)

    private val draftMarks = listOf(laMark, laMark2)
    private val draftStops = listOf(sgPoint, sgPoint2)
    private val walkStops = listOf(sgPoint, sgPoint2, laMark)

    private fun select(
        marksWalking: Boolean = false,
        routeWalking: Boolean = false,
        routeEditMode: Boolean = false,
        marksEditMode: Boolean = false,
        marksWalkStops: List<LocationPoint> = walkStops,
        routeWalkStops: List<LocationPoint> = walkStops,
        draftStops: List<LocationPoint> = this.draftStops,
        draftMarks: List<LocationPoint> = this.draftMarks
    ) = selectShownStops(
        marksWalking, routeWalking, routeEditMode, marksEditMode,
        marksWalkStops, routeWalkStops, draftStops, draftMarks
    )

    @Test
    fun idleMap_drawsNothing_evenWithStaleDrafts() {
        assertTrue(select().isEmpty())
    }

    @Test
    fun idleMap_drawsNothing_whenOnlyMarksDraftExists() {
        assertTrue(select(draftStops = emptyList()).isEmpty())
    }

    @Test
    fun idleMap_drawsNothing_whenOnlyRouteDraftExists() {
        assertTrue(select(draftMarks = emptyList()).isEmpty())
    }

    @Test
    fun marksWalk_drawsWalkStops_notDraft() {
        assertEquals(walkStops, select(marksWalking = true))
    }

    @Test
    fun routeWalk_drawsWalkStops_notDraft() {
        assertEquals(walkStops, select(routeWalking = true))
    }

    @Test
    fun marksWalk_winsOverRouteWalk() {
        val routeStops = listOf(sgPoint)
        assertEquals(
            walkStops,
            select(marksWalking = true, routeWalking = true, routeWalkStops = routeStops)
        )
    }

    @Test
    fun routeEditMode_drawsRouteDraft() {
        assertEquals(draftStops, select(routeEditMode = true))
    }

    @Test
    fun marksEditMode_drawsMarksDraft() {
        assertEquals(draftMarks, select(marksEditMode = true))
    }

    @Test
    fun walking_winsOverEditMode() {
        assertEquals(
            walkStops,
            select(marksWalking = true, marksEditMode = true)
        )
    }

    @Test
    fun routeEditMode_winsOverMarksEditMode() {
        assertEquals(
            draftStops,
            select(routeEditMode = true, marksEditMode = true)
        )
    }

    @Test
    fun sanitize_routePassesThrough() {
        assertEquals(KIND_ROUTE, sanitizeDynamicMode(KIND_ROUTE))
    }

    @Test
    fun sanitize_marksPassesThrough() {
        assertEquals(KIND_MARKS, sanitizeDynamicMode(KIND_MARKS))
    }

    @Test
    fun sanitize_unknownFallsBackToRoute() {
        assertEquals(KIND_ROUTE, sanitizeDynamicMode("bogus"))
    }

    @Test
    fun sanitize_emptyFallsBackToRoute() {
        assertEquals(KIND_ROUTE, sanitizeDynamicMode(""))
    }

    @Test
    fun sanitize_nullFallsBackToRoute() {
        assertEquals(KIND_ROUTE, sanitizeDynamicMode(null))
    }

    // v1.1.45 L2: the follow tick only pulls the camera back
    // when it is actually off the pin (25 m). A steady camera
    // must not be re-centered every second, or the drag that
    // breaks the follow lock (v1.1.14 F1) could never fire.
    @Test
    fun recenter_samePoint_noRecenter() {
        assertEquals(false, shouldRecenterForFollow(laMark, laMark))
    }

    @Test
    fun recenter_tenMetersAway_noRecenter() {
        // 0.0001 degrees of latitude is about 11 m.
        val near = LocationPoint(laMark.latitude + 0.0001, laMark.longitude)
        assertEquals(false, shouldRecenterForFollow(near, laMark))
    }

    @Test
    fun recenter_oneKilometerAway_recenters() {
        val far = LocationPoint(laMark.latitude + 0.01, laMark.longitude)
        assertEquals(true, shouldRecenterForFollow(far, laMark))
    }

    // v1.1.45 L4: one hint row per non-empty draft, route
    // first then marks — the dynamic-route page's order.
    @Test
    fun draftHints_none_empty() {
        assertTrue(visibleDraftHints(0, 0).isEmpty())
    }

    @Test
    fun draftHints_marksOnly_marksRow() {
        assertEquals(listOf(KIND_MARKS), visibleDraftHints(28, 0))
    }

    @Test
    fun draftHints_both_routeFirst() {
        assertEquals(listOf(KIND_ROUTE, KIND_MARKS), visibleDraftHints(28, 5))
    }
}
