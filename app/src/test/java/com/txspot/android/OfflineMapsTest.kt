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
    fun polygonTileCountSmallRegionPositive() {
        // v1.0.11 F1 regression: an 11 km hand-drawn square
        // (about 0.1 degree) counted ZERO tiles under the
        // old centre-only rule at every level, so the
        // estimate read 0 MB and the download list was
        // empty. A tile whose rectangle touches the region
        // counts now, so the count is positive.
        val points = listOf(
            LocationPoint(30.0, 120.0),
            LocationPoint(30.0, 120.1),
            LocationPoint(30.1, 120.1),
            LocationPoint(30.1, 120.0)
        )
        assertTrue(offlinePolygonTileCount(points, 0, 6) > 0)
        assertTrue(offlinePolygonTileCount(points, 0, 8) > 0)
        assertTrue(offlinePolygonTileCount(points, 0, 9) > 0)
    }

    @Test
    fun polygonTileCountLevelsStrictlyIncrease() {
        // v1.0.11 F3: picking a higher level must download
        // strictly more tiles — otherwise the level choice
        // would be meaningless. (The old centre-only rule
        // made all three levels read 0 for a small region.)
        val points = listOf(
            LocationPoint(30.0, 120.0),
            LocationPoint(30.0, 120.1),
            LocationPoint(30.1, 120.1),
            LocationPoint(30.1, 120.0)
        )
        val low = offlinePolygonTileCount(points, 0, 6)
        val medium = offlinePolygonTileCount(points, 0, 8)
        val high = offlinePolygonTileCount(points, 0, 9)
        assertTrue(low > 0)
        assertTrue(medium > low)
        assertTrue(high > medium)
    }

    @Test
    fun polygonTilesMatchCount() {
        // Estimate and download share one enumeration
        // (v1.0.11 F1): the listed tiles are exactly the
        // counted tiles, at every level.
        val points = listOf(
            LocationPoint(30.0, 120.0),
            LocationPoint(30.0, 120.5),
            LocationPoint(30.5, 120.5),
            LocationPoint(30.5, 120.0)
        )
        for ((min, max) in listOf(0 to 6, 0 to 8, 0 to 9)) {
            assertEquals(
                offlinePolygonTileCount(points, min, max),
                offlinePolygonTiles(points, min, max).size.toLong()
            )
        }
    }

    @Test
    fun polygonTilesAntimeridian() {
        // A region straddling 180 degrees must not wrap
        // into a whole-world bbox or return zero.
        val points = listOf(
            LocationPoint(30.0, 179.9),
            LocationPoint(30.0, -179.9),
            LocationPoint(31.0, -179.9),
            LocationPoint(31.0, 179.9)
        )
        val count = offlinePolygonTileCount(points, 0, 6)
        assertTrue(count > 0)
        assertTrue(count < 100)
    }

    @Test
    fun polygonTilesTooFewIsEmpty() {
        assertEquals(
            0L,
            offlinePolygonTileCount(
                listOf(LocationPoint(30.0, 120.0), LocationPoint(30.0, 120.1)),
                0, 6
            )
        )
        assertEquals(
            emptyList<OfflineTile>(),
            offlinePolygonTiles(
                listOf(LocationPoint(30.0, 120.0), LocationPoint(30.0, 120.1)),
                0, 6
            )
        )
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

    // Final download status (v1.0.47 F1): any failed tile
    // means the package is not fully downloaded, even
    // when most tiles landed.
    @Test
    fun downloadFinalStatus() {
        assertEquals(OfflinePackageStatus.DOWNLOADED, offlineDownloadFinalStatus(false, false, 0))
        assertEquals(OfflinePackageStatus.FAILED, offlineDownloadFinalStatus(false, false, 1))
        assertEquals(OfflinePackageStatus.FAILED, offlineDownloadFinalStatus(false, false, 5))
        assertEquals(OfflinePackageStatus.FAILED, offlineDownloadFinalStatus(true, false, 0))
        assertEquals(OfflinePackageStatus.FAILED, offlineDownloadFinalStatus(false, true, 0))
        assertEquals(OfflinePackageStatus.FAILED, offlineDownloadFinalStatus(true, true, 3))
    }

    // Custom region snapshot (v1.0.47 F3): the row carries
    // the polygon the tiles were downloaded for.
    @Test
    fun regionSnapshotRoundTrip() {
        val points = listOf(
            LocationPoint(39.9, 116.4),
            LocationPoint(39.8, 116.5),
            LocationPoint(39.9, 116.6)
        )
        assertEquals(points, offlineRegionPoints(offlineRegionJson(points)))
        assertEquals(emptyList<LocationPoint>(), offlineRegionPoints("not json"))
        assertEquals(emptyList<LocationPoint>(), offlineRegionPoints(""))
        val state = OfflinePackageState(
            "custom", OfflinePackageStatus.DOWNLOADED, "MEDIUM", 10, 20, 30,
            "standard", offlineRegionJson(points)
        )
        assertEquals(listOf(state), decodeOfflineStates(encodeOfflineStates(listOf(state))))
        // Rows written before v1.0.47 have no region key.
        val old = decodeOfflineStates(
            "[{\"id\":\"custom\",\"status\":\"DOWNLOADED\",\"level\":\"MEDIUM\",\"tiles\":10,\"total\":20,\"bytes\":30}]"
        )
        assertEquals(1, old.size)
        assertEquals("", old[0].region)
    }

    // The "all at once" row's status (v1.0.34 F1): rows
    // are created on demand, so a single downloaded
    // continent must not light the whole row green.
    private fun row(id: String, status: OfflinePackageStatus) =
        OfflinePackageState(id, status, "MEDIUM", 10, 20, 30)

    private fun allSeven(status: OfflinePackageStatus) =
        OFFLINE_CONTINENTS.map { row(it.id, status) }

    @Test
    fun allStatusEmptyIsNotDownloaded() {
        assertEquals(
            OfflinePackageStatus.NOT_DOWNLOADED,
            allOfflinePackageStatus(emptyList())
        )
    }

    @Test
    fun allStatusOneContinentDownloadedIsNotDownloaded() {
        assertEquals(
            OfflinePackageStatus.NOT_DOWNLOADED,
            allOfflinePackageStatus(listOf(row("asia", OfflinePackageStatus.DOWNLOADED)))
        )
    }

    @Test
    fun allStatusSevenDownloadedIsDownloaded() {
        assertEquals(
            OfflinePackageStatus.DOWNLOADED,
            allOfflinePackageStatus(allSeven(OfflinePackageStatus.DOWNLOADED))
        )
    }

    @Test
    fun allStatusSevenWithOneFailedIsNotDownloaded() {
        val states = allSeven(OfflinePackageStatus.DOWNLOADED).toMutableList()
        states[3] = row("south_america", OfflinePackageStatus.FAILED)
        assertEquals(
            OfflinePackageStatus.NOT_DOWNLOADED,
            allOfflinePackageStatus(states)
        )
    }

    // Surplus zoom levels on a downgrade (v1.0.63 F3):
    // only levels above the new max zoom are surplus.
    @Test
    fun surplusZoomRange() {
        assertEquals(7..9, offlineSurplusZoomRange("HIGH", OfflineLevel.LOW))
        assertEquals(7..8, offlineSurplusZoomRange("MEDIUM", OfflineLevel.LOW))
        assertEquals(9..9, offlineSurplusZoomRange("HIGH", OfflineLevel.MEDIUM))
        assertEquals(null, offlineSurplusZoomRange("LOW", OfflineLevel.HIGH))
        assertEquals(null, offlineSurplusZoomRange("MEDIUM", OfflineLevel.MEDIUM))
        assertEquals(null, offlineSurplusZoomRange("", OfflineLevel.LOW))
        assertEquals(null, offlineSurplusZoomRange("nope", OfflineLevel.LOW))
    }

    // Stale tiles on a re-download (v1.0.75 F1/F2): a
    // dropped layer loses its whole old enumeration, a
    // kept layer only the tiles outside the new one.
    @Test
    fun staleTilesDroppedLayerLosesWholeOldEnumeration() {
        assertEquals(
            mapOf(OFFLINE_LAYER_SATELLITE to setOf(1L, 2L, 3L)),
            offlineStaleTiles(
                setOf(1L, 2L, 3L), setOf(1L, 2L, 3L),
                setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE),
                setOf(OFFLINE_LAYER_STANDARD)
            )
        )
    }

    @Test
    fun staleTilesKeptLayerLosesOnlyOldMinusNew() {
        assertEquals(
            mapOf(OFFLINE_LAYER_STANDARD to setOf(1L)),
            offlineStaleTiles(
                setOf(1L, 2L, 3L), setOf(2L, 3L, 4L),
                setOf(OFFLINE_LAYER_STANDARD), setOf(OFFLINE_LAYER_STANDARD)
            )
        )
    }

    @Test
    fun staleTilesUnchangedIsEmpty() {
        assertEquals(
            emptyMap<String, Set<Long>>(),
            offlineStaleTiles(
                setOf(1L, 2L), setOf(1L, 2L),
                setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE),
                setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE)
            )
        )
    }

    @Test
    fun staleTilesEmptyOldIsEmpty() {
        assertEquals(
            emptyMap<String, Set<Long>>(),
            offlineStaleTiles(
                emptySet(), setOf(1L),
                setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE),
                setOf(OFFLINE_LAYER_STANDARD)
            )
        )
    }

    @Test
    fun allStatusSevenWithOneDownloadingIsDownloading() {
        val states = allSeven(OfflinePackageStatus.DOWNLOADED).toMutableList()
        states[0] = row("asia", OfflinePackageStatus.DOWNLOADING)
        assertEquals(
            OfflinePackageStatus.DOWNLOADING,
            allOfflinePackageStatus(states)
        )
    }

    @Test
    fun allStatusOneDownloadingIsDownloading() {
        assertEquals(
            OfflinePackageStatus.DOWNLOADING,
            allOfflinePackageStatus(listOf(row("asia", OfflinePackageStatus.DOWNLOADING)))
        )
    }

    // Tile-cache mutual exclusion (v1.0.89 F1/F2): a
    // download or a delete may only start when no job is
    // running and no backup is swapping or exporting the
    // shared tile tree; an export may only carry the
    // tiles when no job is running and no swap is
    // renaming the tree.

    @Test
    fun tileJobAllowedWhenAllClear() {
        assertTrue(canStartTileJob(null, null, false, false))
    }

    @Test
    fun tileJobRefusedWhileDownloading() {
        assertTrue(!canStartTileJob("asia", null, false, false))
    }

    @Test
    fun tileJobRefusedWhileDeleting() {
        assertTrue(!canStartTileJob(null, "asia", false, false))
    }

    @Test
    fun tileJobRefusedWhileSwapping() {
        assertTrue(!canStartTileJob(null, null, true, false))
    }

    @Test
    fun tileJobRefusedWhileExporting() {
        assertTrue(!canStartTileJob(null, null, false, true))
    }

    @Test
    fun exportTilesAllowedWhenAllClear() {
        assertTrue(canCarryTilesInExport(null, null, false))
    }

    @Test
    fun exportTilesSkippedWhileDownloading() {
        assertTrue(!canCarryTilesInExport("asia", null, false))
    }

    @Test
    fun exportTilesSkippedWhileDeleting() {
        assertTrue(!canCarryTilesInExport(null, "asia", false))
    }

    @Test
    fun exportTilesSkippedWhileSwapping() {
        assertTrue(!canCarryTilesInExport(null, null, true))
    }

    // A second import's swap (v1.1.0 F1): the gate must
    // refuse while another swap is still copying into
    // the shared tmp dir, or the two copies corrupt each
    // other — and while a download or a delete runs.

    @Test
    fun tileSwapAllowedWhenAllClear() {
        assertTrue(canStartTileSwap(null, null, false))
    }

    @Test
    fun tileSwapRefusedWhileDownloading() {
        assertTrue(!canStartTileSwap("asia", null, false))
    }

    @Test
    fun tileSwapRefusedWhileDeleting() {
        assertTrue(!canStartTileSwap(null, "asia", false))
    }

    @Test
    fun tileSwapRefusedWhileSwapping() {
        assertTrue(!canStartTileSwap(null, null, true))
    }

    // A cache wipe (v1.1.32 F1): the wipe snapshots the
    // tree's paths and deletes them, so it must refuse
    // while a backup is swapping or exporting the shared
    // tile tree — a swap landing mid-wipe makes the wipe
    // delete the freshly imported tiles under rows that
    // claim DOWNLOADED — and while a job or a delete runs.

    @Test
    fun cacheWipeAllowedWhenAllClear() {
        assertTrue(canStartCacheWipe(null, null, false, false))
    }

    @Test
    fun cacheWipeRefusedWhileDownloading() {
        assertTrue(!canStartCacheWipe("asia", null, false, false))
    }

    @Test
    fun cacheWipeRefusedWhileDeleting() {
        assertTrue(!canStartCacheWipe(null, "asia", false, false))
    }

    @Test
    fun cacheWipeRefusedWhileSwapping() {
        assertTrue(!canStartCacheWipe(null, null, true, false))
    }

    @Test
    fun cacheWipeRefusedWhileExporting() {
        assertTrue(!canStartCacheWipe(null, null, false, true))
    }

    // "All at once" layers (v1.0.93 F1): the "all" row
    // has no state row of its own, so its layers are the
    // union of the seven continent rows — never a silent
    // fall back to standard-only.

    @Test
    fun allLayersUnionOfContinentRows() {
        val states = listOf(
            row("asia", OfflinePackageStatus.DOWNLOADED)
                .copy(layers = "standard,satellite"),
            row("europe", OfflinePackageStatus.DOWNLOADED)
                .copy(layers = "standard")
        )
        assertEquals(
            setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE),
            offlineAllLayers(states)
        )
    }

    @Test
    fun allLayersStandardWhenNoContinentRows() {
        assertEquals(setOf(OFFLINE_LAYER_STANDARD), offlineAllLayers(emptyList()))
    }

    @Test
    fun allLayersIgnoresCustomRow() {
        val states = listOf(
            row(OFFLINE_PACKAGE_CUSTOM, OfflinePackageStatus.DOWNLOADED)
                .copy(layers = "standard,satellite")
        )
        assertEquals(setOf(OFFLINE_LAYER_STANDARD), offlineAllLayers(states))
    }

    @Test
    fun allLayersDualWhenAllContinentsDual() {
        val states = allSeven(OfflinePackageStatus.DOWNLOADED)
            .map { it.copy(layers = "standard,satellite") }
        assertEquals(
            setOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE),
            offlineAllLayers(states)
        )
    }

    // Cancelled while the pre-download purge was running
    // (v1.1.1 F1): the row keeps the previous download's
    // progress and is marked failed — never zeroed, never
    // left claiming DOWNLOADED while the purge already
    // dropped tiles.

    @Test
    fun cancelledPurgeRowKeepsDownloadedProgress() {
        val kept = offlineCancelledPurgeRow(
            row("asia", OfflinePackageStatus.DOWNLOADED)
                .copy(layers = "standard,satellite", region = "[]")
        )!!
        assertEquals(OfflinePackageStatus.FAILED, kept.status)
        assertEquals(10L, kept.downloadedTiles)
        assertEquals(20L, kept.totalTiles)
        assertEquals(30L, kept.downloadedBytes)
        assertEquals("MEDIUM", kept.level)
        assertEquals("standard,satellite", kept.layers)
        assertEquals("[]", kept.region)
    }

    @Test
    fun cancelledPurgeRowKeepsPartialProgress() {
        val kept = offlineCancelledPurgeRow(
            row("asia", OfflinePackageStatus.FAILED)
        )!!
        assertEquals(OfflinePackageStatus.FAILED, kept.status)
        assertEquals(10L, kept.downloadedTiles)
    }

    @Test
    fun cancelledPurgeRowWithoutPreviousRowIsNull() {
        assertEquals(null, offlineCancelledPurgeRow(null))
    }
}
