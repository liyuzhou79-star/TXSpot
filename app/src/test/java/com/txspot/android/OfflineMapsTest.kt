package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Offline map packages (v1.0.7 F8). */
class OfflineMapsTest {

    private val asia = OFFLINE_CONTINENTS.first { it.id == "asia" }.bbox
    private val europe = OFFLINE_CONTINENTS.first { it.id == "europe" }.bbox

    @Test
    fun asiaLowTileCount() {
        assertEquals(956L, offlineTileCount(asia, 0, 6))
    }

    @Test
    fun europeLowTileCount() {
        assertEquals(274L, offlineTileCount(europe, 0, 6))
    }

    @Test
    fun emptyRegionIsZero() {
        assertEquals(0L, offlineTileCount(asia, 8, 6))
    }

    @Test
    fun latitudeClampedToMercator() {
        // The whole world is a single tile at zoom 0, even past ±85.05.
        assertEquals(1L, offlineTileCount(OfflineBbox(-180.0, 180.0, -90.0, 90.0), 0, 0))
    }

    @Test
    fun polygonCloseAppendsFirstPoint() {
        val points = listOf(
            LocationPoint(30.0, 120.0),
            LocationPoint(30.0, 121.0),
            LocationPoint(31.0, 121.0)
        )
        val closed = closeOfflinePolygon(points)
        assertEquals(4, closed.size)
        assertEquals(points.first(), closed.last())
    }

    @Test
    fun polygonCloseAlreadyClosedUnchanged() {
        val points = listOf(
            LocationPoint(30.0, 120.0),
            LocationPoint(30.0, 121.0),
            LocationPoint(31.0, 121.0),
            LocationPoint(30.0, 120.0)
        )
        assertEquals(points, closeOfflinePolygon(points))
    }

    @Test
    fun polygonCloseTooFewUnchanged() {
        val points = listOf(
            LocationPoint(30.0, 120.0),
            LocationPoint(30.0, 121.0)
        )
        assertEquals(points, closeOfflinePolygon(points))
    }

    @Test
    fun sizeFormatMegabytesAndZero() {
        assertEquals("15 MB", formatOfflineSize(15L * 1024 * 1024))
        assertEquals("0 B", formatOfflineSize(0))
    }

    @Test
    fun sizeFormatGigabytes() {
        assertEquals("1.5 GB", formatOfflineSize(1536L * 1024 * 1024))
    }

    @Test
    fun levelRanges() {
        assertEquals(0, OfflineLevel.LOW.zoomMin)
        assertEquals(6, OfflineLevel.LOW.zoomMax)
        assertEquals(0, OfflineLevel.MEDIUM.zoomMin)
        assertEquals(8, OfflineLevel.MEDIUM.zoomMax)
        assertEquals(0, OfflineLevel.HIGH.zoomMin)
        assertEquals(9, OfflineLevel.HIGH.zoomMax)
    }

    @Test
    fun polygonTileCountIsPositiveAndBounded() {
        // A 10x10 degree square: wide enough to hold tile centres
        // even at zoom 6 (tile centres are 5.6 degrees apart there).
        val points = listOf(
            LocationPoint(25.0, 115.0),
            LocationPoint(25.0, 125.0),
            LocationPoint(35.0, 125.0),
            LocationPoint(35.0, 115.0)
        )
        val count = offlinePolygonTileCount(points, 0, 6)
        val bboxCount = offlineTileCount(
            OfflineBbox(115.0, 125.0, 25.0, 35.0), 0, 6
        )
        assertTrue(count > 0)
        assertTrue(count <= bboxCount)
    }

    @Test
    fun statesRoundTrip() {
        val states = listOf(
            OfflinePackageState("asia", OfflinePackageStatus.DOWNLOADED, "MEDIUM", 14321, 14321, 210L * 1024 * 1024),
            OfflinePackageState("europe", OfflinePackageStatus.NOT_DOWNLOADED, "", 0, 0, 0)
        )
        assertEquals(states, decodeOfflineStates(encodeOfflineStates(states)))
    }

    @Test
    fun layers_parseStringTotalAndRoundTrip() {
        assertEquals(setOf(OFFLINE_LAYER_STANDARD), offlineLayersSet(""))
        assertEquals(setOf(OFFLINE_LAYER_STANDARD), offlineLayersSet("bogus"))
        assertEquals(
            setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE),
            offlineLayersSet("satellite,standard")
        )
        assertEquals(
            "standard,satellite",
            offlineLayersString(setOf(OFFLINE_LAYER_SATELLITE, OFFLINE_LAYER_STANDARD))
        )
        assertEquals(200L, offlineTileLayerTotal(100L, setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE)))
        assertEquals(100L, offlineTileLayerTotal(100L, setOf(OFFLINE_LAYER_STANDARD)))
        val state = OfflinePackageState(
            "asia", OfflinePackageStatus.DOWNLOADED, "MEDIUM", 10, 20, 30,
            "standard,satellite"
        )
        assertEquals(listOf(state), decodeOfflineStates(encodeOfflineStates(listOf(state))))
        // Rows written before v1.0.9 have no layers key:
        // they were standard-map only.
        val old = decodeOfflineStates(
            "[{\"id\":\"asia\",\"status\":\"DOWNLOADED\",\"level\":\"MEDIUM\",\"tiles\":10,\"total\":20,\"bytes\":30}]"
        )
        assertEquals(1, old.size)
        assertEquals(OFFLINE_LAYER_STANDARD, old[0].layers)
    }

    @Test
    fun statesBadJsonIsEmpty() {
        assertEquals(emptyList<OfflinePackageState>(), decodeOfflineStates("not json"))
        assertEquals(emptyList<OfflinePackageState>(), decodeOfflineStates(""))
    }
}
