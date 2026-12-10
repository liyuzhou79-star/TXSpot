package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan

/** Offline map packages (v1.0.7 F8). Pure logic, no Android imports. */

data class OfflineBbox(
    val lonMin: Double,
    val lonMax: Double,
    val latMin: Double,
    val latMax: Double
)

data class OfflineContinent(val id: String, val bbox: OfflineBbox)

val OFFLINE_CONTINENTS: List<OfflineContinent> = listOf(
    OfflineContinent("asia", OfflineBbox(26.0, 180.0, -10.0, 77.0)),
    OfflineContinent("europe", OfflineBbox(-25.0, 45.0, 36.0, 71.0)),
    OfflineContinent("north_america", OfflineBbox(-170.0, -55.0, 7.0, 72.0)),
    OfflineContinent("south_america", OfflineBbox(-80.0, -35.0, -55.0, 10.0)),
    OfflineContinent("africa", OfflineBbox(-18.0, 50.0, -35.0, 35.0)),
    OfflineContinent("oceania", OfflineBbox(110.0, 180.0, -50.0, 5.0)),
    OfflineContinent("antarctica", OfflineBbox(-180.0, 180.0, -85.0, -60.0))
)

const val OFFLINE_PACKAGE_ALL = "all"
const val OFFLINE_PACKAGE_CUSTOM = "custom"

/**
 * Download layers for one package (v1.0.9 F12): the
 * standard map, satellite imagery, or both. The tile
 * indices are the same grid either way — only the tile
 * server (and the cache folder) differs.
 */
const val OFFLINE_LAYER_STANDARD = "standard"
const val OFFLINE_LAYER_SATELLITE = "satellite"

/** Parse a stored layers string ("standard", "satellite", "standard,satellite"). */
fun offlineLayersSet(layers: String): Set<String> {
    val out = layers.split(",").map { it.trim() }
        .filter { it == OFFLINE_LAYER_STANDARD || it == OFFLINE_LAYER_SATELLITE }
        .toSet()
    return if (out.isEmpty()) setOf(OFFLINE_LAYER_STANDARD) else out
}

/** Canonical stored form, standard first. */
fun offlineLayersString(layers: Set<String>): String =
    listOf(OFFLINE_LAYER_STANDARD, OFFLINE_LAYER_SATELLITE)
        .filter { it in layers }.joinToString(",")

/** Total tile downloads for a tile count across layers. */
fun offlineTileLayerTotal(tiles: Long, layers: Set<String>): Long =
    tiles * layers.size.coerceAtLeast(1)

/**
 * Layers the "all at once" row already uses (v1.0.93 F1).
 * There is no state row with id "all" — setState only
 * writes continent rows — so reading the "all" row's
 * layers straight from the states list always fell back
 * to standard-only, and re-downloading "all" silently
 * dropped satellite from every continent (the v1.0.75
 * F1 bug, on the one row that fix never reached: that
 * fix pre-selects from the row's own layers, and this
 * row has no row). Union of the seven continent rows:
 * a layer any continent still has stays checked, so
 * nothing is silently dropped; the user can still
 * uncheck satellite in the dialog to drop it on
 * purpose. Empty when no continent has a row, or when
 * the rows carry no layer at all.
 */
fun offlineAllLayers(states: List<OfflinePackageState>): Set<String> {
    val layers = states
        .filter { it.id in OFFLINE_CONTINENTS.map { c -> c.id } }
        .flatMap { offlineLayersSet(it.layers) }
        .toSet()
    return if (layers.isEmpty()) setOf(OFFLINE_LAYER_STANDARD) else layers
}

/** Render level = max zoom. Low 0–6, medium 0–8, high 0–9 (never 10: a single z10 is GBs). */
enum class OfflineLevel(val zoomMin: Int, val zoomMax: Int) {
    LOW(0, 6),
    MEDIUM(0, 8),
    HIGH(0, 9)
}

/** Rough bytes per tile for the size labels (real tiles vary; ocean tiles are smaller). */
const val OFFLINE_BYTES_PER_TILE = 15L * 1024

/** Web-Mercator latitude limit. */
const val MAX_MERCATOR_LAT = 85.05112878

/** Tiles covering a bbox between zoomMin and zoomMax (inclusive). */
fun offlineTileCount(bbox: OfflineBbox, zoomMin: Int, zoomMax: Int): Long {
    if (zoomMax < zoomMin) return 0
    var total = 0L
    for (z in zoomMin..zoomMax) total += offlineTilesAtZoom(bbox, z)
    return total
}

private fun offlineTilesAtZoom(bbox: OfflineBbox, zoom: Int): Long {
    val n = 1 shl zoom
    val x0 = lonToTileX(bbox.lonMin, zoom, n)
    val x1 = lonToTileX(bbox.lonMax, zoom, n)
    val y0 = latToTileY(bbox.latMax, zoom, n)
    val y1 = latToTileY(bbox.latMin, zoom, n)
    if (x1 < x0 || y1 < y0) return 0
    return (x1 - x0 + 1L) * (y1 - y0 + 1L)
}

private fun lonToTileX(lon: Double, zoom: Int, n: Int): Int {
    val v = floor((lon + 180.0) / 360.0 * n).toInt()
    return v.coerceIn(0, n - 1)
}

private fun latToTileY(lat: Double, zoom: Int, n: Int): Int {
    val clamped = lat.coerceIn(-MAX_MERCATOR_LAT, MAX_MERCATOR_LAT)
    val rad = clamped * PI / 180.0
    val v = floor((1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n).toInt()
    return v.coerceIn(0, n - 1)
}


/** A tile in a hand-drawn region: zoom + wrapped x/y. */
data class OfflineTile(val zoom: Int, val x: Int, val y: Int)

/** West edge longitude of tile column x (unwrapped frame: x may run past 0..n-1). */
fun offlineTileLonWest(x: Int, zoom: Int): Double {
    val n = 1 shl zoom
    return x.toDouble() / n * 360.0 - 180.0
}

/** East edge longitude of tile column x. */
fun offlineTileLonEast(x: Int, zoom: Int): Double {
    val n = 1 shl zoom
    return (x + 1).toDouble() / n * 360.0 - 180.0
}

/** North edge latitude of tile row y. */
fun offlineTileLatNorth(y: Int, zoom: Int): Double {
    val n = 1 shl zoom
    val t = PI * (1.0 - 2.0 * y / n)
    val sinh = (exp(t) - exp(-t)) / 2.0
    return atan(sinh) * 180.0 / PI
}

/** South edge latitude of tile row y. */
fun offlineTileLatSouth(y: Int, zoom: Int): Double = offlineTileLatNorth(y + 1, zoom)

private const val OFFLINE_SEG_EPSILON = 1e-12

private fun offlineOrientation(
    a: Pair<Double, Double>,
    b: Pair<Double, Double>,
    c: Pair<Double, Double>
): Double =
    (b.first - a.first) * (c.second - a.second) -
        (b.second - a.second) * (c.first - a.first)

private fun offlineOnSegment(
    a: Pair<Double, Double>,
    b: Pair<Double, Double>,
    c: Pair<Double, Double>
): Boolean =
    b.first in min(a.first, c.first)..max(a.first, c.first) &&
        b.second in min(a.second, c.second)..max(a.second, c.second)

/** Segment intersection, with an epsilon for collinear edges. */
fun offlineSegmentsIntersect(
    p1: Pair<Double, Double>,
    p2: Pair<Double, Double>,
    p3: Pair<Double, Double>,
    p4: Pair<Double, Double>
): Boolean {
    fun sign(d: Double): Int =
        if (d > OFFLINE_SEG_EPSILON) 1 else if (d < -OFFLINE_SEG_EPSILON) -1 else 0
    val s1 = sign(offlineOrientation(p3, p4, p1))
    val s2 = sign(offlineOrientation(p3, p4, p2))
    val s3 = sign(offlineOrientation(p1, p2, p3))
    val s4 = sign(offlineOrientation(p1, p2, p4))
    if (s1 != 0 && s2 != 0 && s1 != s2 && s3 != 0 && s4 != 0 && s3 != s4) return true
    if (s1 == 0 && offlineOnSegment(p3, p1, p4)) return true
    if (s2 == 0 && offlineOnSegment(p3, p2, p4)) return true
    if (s3 == 0 && offlineOnSegment(p1, p3, p2)) return true
    if (s4 == 0 && offlineOnSegment(p1, p4, p2)) return true
    return false
}

/**
 * True when a tile rectangle intersects a hand-drawn
 * polygon (v1.0.11 F1). The old rule counted only tiles
 * whose centre fell inside the polygon, so a hand-drawn
 * region smaller than one tile at a given zoom counted
 * zero tiles at every level — a 0 B estimate and an
 * empty download. A tile counts when its centre is
 * inside, any corner is inside, any polygon vertex is
 * inside the rectangle, or any polygon edge crosses a
 * tile edge.
 */
fun offlineRectIntersectsPolygon(
    lonWest: Double,
    lonEast: Double,
    latSouth: Double,
    latNorth: Double,
    points: List<LocationPoint>,
    lons: List<Double>
): Boolean {
    // Tile centre inside the polygon.
    val centreLon = (lonWest + lonEast) / 2.0
    val centreLat = (latSouth + latNorth) / 2.0
    if (offlinePointInPolygon(centreLon, centreLat, points, lons)) return true
    // Any tile corner inside the polygon.
    val corners = listOf(
        lonWest to latSouth,
        lonWest to latNorth,
        lonEast to latSouth,
        lonEast to latNorth
    )
    if (corners.any { (lon, lat) -> offlinePointInPolygon(lon, lat, points, lons) }) {
        return true
    }
    // Any polygon vertex inside the tile rectangle.
    for (i in points.indices) {
        if (lons[i] in lonWest..lonEast &&
            points[i].latitude in latSouth..latNorth
        ) return true
    }
    // Any polygon edge crosses any tile edge.
    val rectEdges = listOf(
        (lonWest to latSouth) to (lonEast to latSouth),
        (lonEast to latSouth) to (lonEast to latNorth),
        (lonEast to latNorth) to (lonWest to latNorth),
        (lonWest to latNorth) to (lonWest to latSouth)
    )
    for (i in points.indices) {
        val j = (i + 1) % points.size
        val a = lons[i] to points[i].latitude
        val b = lons[j] to points[j].latitude
        if (rectEdges.any { (c, d) -> offlineSegmentsIntersect(a, b, c, d) }) return true
    }
    return false
}

/**
 * All tiles whose rectangle intersects a hand-drawn
 * polygon (v1.0.11 F1). Longitudes are unwrapped around
 * the first point so a polygon crossing the antimeridian
 * still enumerates; x is wrapped back to 0..n-1 for the
 * tile index. Shared by the size estimate and the real
 * download, so the two can never disagree again.
 */
fun offlinePolygonTiles(
    points: List<LocationPoint>,
    zoomMin: Int,
    zoomMax: Int
): List<OfflineTile> {
    if (points.size < 3 || zoomMax < zoomMin) return emptyList()
    val base = points.first().longitude
    val lons = points.map { p ->
        var lon = p.longitude
        while (lon - base > 180.0) lon -= 360.0
        while (lon - base < -180.0) lon += 360.0
        lon
    }
    val lats = points.map { it.latitude }
    val lonMin = lons.min()
    val lonMax = lons.max()
    val latMin = lats.min()
    val latMax = lats.max()
    val result = ArrayList<OfflineTile>()
    for (z in zoomMin..zoomMax) {
        val n = 1 shl z
        // Unwrapped column range: may run past 0..n-1
        // near the antimeridian; wrap each column back.
        val x0 = floor((lonMin + 180.0) / 360.0 * n).toInt()
        val x1 = floor((lonMax + 180.0) / 360.0 * n).toInt()
        val y0 = latToTileY(latMax, z, n)
        val y1 = latToTileY(latMin, z, n)
        if (x1 < x0 || y1 < y0) continue
        for (xu in x0..x1) {
            val x = ((xu % n) + n) % n
            val west = offlineTileLonWest(xu, z)
            val east = offlineTileLonEast(xu, z)
            for (y in y0..y1) {
                val north = offlineTileLatNorth(y, z)
                val south = offlineTileLatSouth(y, z)
                if (offlineRectIntersectsPolygon(west, east, south, north, points, lons)) {
                    result.add(OfflineTile(z, x, y))
                }
            }
        }
    }
    return result
}

/** Rough tile estimate for a hand-drawn polygon (v1.0.11 F1: rectangle intersection, not centre-only). */
fun offlinePolygonTileCount(
    points: List<LocationPoint>,
    zoomMin: Int,
    zoomMax: Int
): Long = offlinePolygonTiles(points, zoomMin, zoomMax).size.toLong()

private fun offlinePointInPolygon(
    lon: Double,
    lat: Double,
    points: List<LocationPoint>,
    lons: List<Double>
): Boolean {
    var inside = false
    var j = points.size - 1
    for (i in points.indices) {
        val xi = lons[i]
        val yi = points[i].latitude
        val xj = lons[j]
        val yj = points[j].latitude
        if ((yi > lat) != (yj > lat)) {
            val xIntersect = (xj - xi) * (lat - yi) / (yj - yi) + xi
            if (lon < xIntersect) inside = !inside
        }
        j = i
    }
    return inside
}

/** Close an open polygon with a straight line (append the first point). */
fun closeOfflinePolygon(points: List<LocationPoint>): List<LocationPoint> {
    if (points.size < 3) return points
    if (points.first() == points.last()) return points
    return points + points.first()
}

/** Rough download size for a tile count, at ~15 KB per tile. */
fun offlineEstimatedBytes(tiles: Long): Long = tiles * OFFLINE_BYTES_PER_TILE

/** Tile-cache folder size, in bytes. A full recursive walk: thousands of files on a full cache — never run it on the main thread (v1.0.16 F1). Pure, unit-tested. */
fun dirSizeBytes(dir: File): Long {
    if (!dir.exists()) return 0
    if (dir.isFile) return dir.length()
    var total = 0L
    dir.listFiles()?.forEach { total += dirSizeBytes(it) }
    return total
}

/** Tile-cache folder size, in MB with one decimal. Pure, unit-tested. */
fun formatCacheMb(bytes: Long): String =
    String.format(java.util.Locale.US, "%.1f", bytes / 1024.0 / 1024.0)

/** "0 B" / "14 MB" / "1.5 GB" — one decimal, trailing .0 dropped. */
fun formatOfflineSize(bytes: Long): String {
    val b = max(0L, bytes)
    if (b < 1024) return "$b B"
    val kb = b / 1024.0
    if (kb < 1024) return trimOfflineSize(kb) + " KB"
    val mb = kb / 1024.0
    if (mb < 1024) return trimOfflineSize(mb) + " MB"
    return trimOfflineSize(mb / 1024.0) + " GB"
}

private fun trimOfflineSize(v: Double): String {
    val rounded = (v * 10).roundToInt() / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}

enum class OfflinePackageStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED
}

data class OfflinePackageState(
    val id: String,
    val status: OfflinePackageStatus,
    /** "LOW" / "MEDIUM" / "HIGH", or "" when never downloaded. */
    val level: String,
    val downloadedTiles: Long,
    val totalTiles: Long,
    val downloadedBytes: Long,
    /** "standard" / "satellite" / "standard,satellite" (v1.0.9 F12). */
    val layers: String = OFFLINE_LAYER_STANDARD,
    /** Custom region snapshot (v1.0.47 F3): the hand-drawn
     * polygon the tiles were downloaded for, as a JSON
     * point array — the same shape Prefs stores it in.
     * "" when never downloaded, or for continents. */
    val region: String = ""
)

fun encodeOfflineStates(states: List<OfflinePackageState>): String {
    val arr = JSONArray()
    states.forEach { s ->
        arr.put(
            JSONObject().apply {
                put("id", s.id)
                put("status", s.status.name)
                put("level", s.level)
                put("tiles", s.downloadedTiles)
                put("total", s.totalTiles)
                put("bytes", s.downloadedBytes)
                put("layers", s.layers)
                put("region", s.region)
            }
        )
    }
    return arr.toString()
}

fun decodeOfflineStates(json: String): List<OfflinePackageState> {
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            OfflinePackageState(
                id = o.optString("id", ""),
                status = runCatching {
                    OfflinePackageStatus.valueOf(o.optString("status", ""))
                }.getOrNull() ?: OfflinePackageStatus.NOT_DOWNLOADED,
                level = o.optString("level", ""),
                downloadedTiles = o.optLong("tiles", 0L),
                totalTiles = o.optLong("total", 0L),
                downloadedBytes = o.optLong("bytes", 0L),
                // Rows written before v1.0.9 have no layers
                // key: they were standard-map only.
                layers = o.optString("layers", OFFLINE_LAYER_STANDARD),
                // Rows written before v1.0.47 have no region
                // key: they carry no snapshot.
                region = o.optString("region", "")
            )
        }.filter { it.id.isNotEmpty() }
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Final status of one finished download (v1.0.47 F1).
 * Any failed tile means the package is NOT fully
 * downloaded, even when most tiles landed — the old
 * code wrote DOWNLOADED whenever at least one tile
 * succeeded, so the row showed a green check while
 * the bar sat below 100% and the map had blank tiles.
 * Cancelled and aborted jobs keep their partial
 * progress and land here as FAILED too.
 */
fun offlineDownloadFinalStatus(
    cancelled: Boolean,
    aborted: Boolean,
    failed: Long
): OfflinePackageStatus =
    if (cancelled || aborted || failed > 0L) OfflinePackageStatus.FAILED
    else OfflinePackageStatus.DOWNLOADED

/**
 * Row to write when a re-download is cancelled while the
 * pre-download purge was running (v1.1.1 F1): the purge
 * already dropped tiles, so the row must not stay
 * DOWNLOADED — but the tiles that survive are still the
 * previous download's, so keep its progress instead of
 * zeroing it. Null when there was no previous row.
 * Pure, unit-tested.
 */
fun offlineCancelledPurgeRow(existing: OfflinePackageState?): OfflinePackageState? =
    existing?.copy(status = OfflinePackageStatus.FAILED)

/**
 * Custom region snapshot JSON (v1.0.47 F3): the same
 * [{"lat":..,"lon":..}] shape Prefs stores the
 * hand-drawn region in, so a delete can remove exactly
 * the tiles that were downloaded even after the user
 * redrew the region.
 */
fun offlineRegionJson(points: List<LocationPoint>): String =
    JSONArray().apply {
        points.forEach { point ->
            put(JSONObject().apply {
                put("lat", point.latitude)
                put("lon", point.longitude)
            })
        }
    }.toString()

/** Parse a region snapshot back to points; bad JSON is an empty region, never a crash. */
fun offlineRegionPoints(json: String): List<LocationPoint> =
    decodePointsArray(
        try {
            JSONArray(json)
        } catch (_: Exception) {
            null
        }
    )

/**
 * Zoom levels that become surplus when a package is
 * re-downloaded at a lower detail level (v1.0.63 F3).
 * Null when nothing is surplus: same level, an upgrade,
 * or an unknown stored level name. Pure, unit-tested.
 */
fun offlineSurplusZoomRange(
    oldLevel: String,
    newLevel: OfflineLevel
): IntRange? {
    val oldMax = runCatching { OfflineLevel.valueOf(oldLevel) }
        .getOrNull()?.zoomMax ?: return null
    return if (oldMax > newLevel.zoomMax) {
        (newLevel.zoomMax + 1)..oldMax
    } else {
        null
    }
}

/**
 * Tiles that become orphaned when a package is
 * re-downloaded (v1.0.75 F1/F2): the delete path only
 * enumerates the stored layers and the stored region
 * snapshot, so tiles the new download no longer
 * references would sit on disk forever — counted in the
 * cache total, still shown on the map, never deleted.
 * A dropped layer loses its whole old enumeration; a
 * kept layer loses only the tiles outside the new
 * enumeration (a level downgrade, or a custom region
 * redrawn smaller). Empty when nothing changed, or
 * when the old enumeration is empty. Pure, unit-tested.
 */
fun offlineStaleTiles(
    oldTiles: Set<Long>,
    newTiles: Set<Long>,
    oldLayers: Set<String>,
    newLayers: Set<String>
): Map<String, Set<Long>> {
    if (oldTiles.isEmpty()) return emptyMap()
    val dropped = oldLayers - newLayers
    val kept = oldLayers intersect newLayers
    val staleKept = oldTiles - newTiles
    return buildMap {
        dropped.forEach { put(it, oldTiles) }
        if (staleKept.isNotEmpty()) {
            kept.forEach { put(it, staleKept) }
        }
    }
}

/**
 * The "all at once" row's status (v1.0.34 F1). Continent
 * rows are created on demand — setState only adds a row
 * when that package starts downloading — so "the rows
 * that exist are all downloaded" must not read as "all
 * seven are downloaded": one downloaded continent used
 * to light the whole row green with a check mark while
 * its progress bar sat at ~1/7. DOWNLOADED only when
 * all seven continent rows exist and are DOWNLOADED.
 * Pure, unit-tested.
 */
fun allOfflinePackageStatus(states: List<OfflinePackageState>): OfflinePackageStatus {
    val continentStates = states.filter { it.id in OFFLINE_CONTINENTS.map { c -> c.id } }
    return when {
        continentStates.any { it.status == OfflinePackageStatus.DOWNLOADING } ->
            OfflinePackageStatus.DOWNLOADING
        continentStates.size == OFFLINE_CONTINENTS.size &&
            continentStates.all { it.status == OfflinePackageStatus.DOWNLOADED } ->
            OfflinePackageStatus.DOWNLOADED
        else -> OfflinePackageStatus.NOT_DOWNLOADED
    }
}

/**
 * Whether a download or a delete may start right now
 * (v1.0.89 F1/F2). The tile cache is one shared tree
 * (filesDir/osmdroid): a backup import swaps it, a
 * backup export walks it, and a download writes tiles
 * straight into it with no temp file — the three must
 * never run at once. The swap and the export each raise
 * their @Volatile flag for the whole critical section
 * (see OfflineDownloadService.tilesSwapping /
 * tilesExporting); a job that finds a flag raised waits
 * for the user to tap again. Pure, unit-tested.
 */
fun canStartTileJob(
    currentJob: String?,
    deletingJob: String?,
    tilesSwapping: Boolean,
    tilesExporting: Boolean
): Boolean =
    currentJob == null && deletingJob == null &&
        !tilesSwapping && !tilesExporting

/**
 * Whether a backup export may carry the tiles (v1.0.89
 * F2). Same shared tree as above, checked after the
 * export raises tilesExporting — so its own flag is not
 * part of the check: a job already running, or a swap
 * already renaming, means tiles this time, data only.
 * Pure, unit-tested.
 */
fun canCarryTilesInExport(
    currentJob: String?,
    deletingJob: String?,
    tilesSwapping: Boolean
): Boolean =
    currentJob == null && deletingJob == null && !tilesSwapping

/**
 * Whether a backup import may start swapping the tile
 * tree (v1.1.0 F1). Same shared tree as above, checked at
 * the door of applyPendingTiles: a second import that
 * arrives while the first is still copying into the
 * shared tmp dir (osmdroid-import-tmp) would delete the
 * first copy's half-written tree and the first copy
 * never revisits those files — its rename then lands a
 * tree with missing tiles under rows that claim the
 * packs complete. The flag only goes up before the copy
 * (see SettingsScreen.applyPendingTiles), so a second
 * swap sees it here and waits for the user to import
 * again once the tree is quiet. Pure, unit-tested.
 */
fun canStartTileSwap(
    currentJob: String?,
    deletingJob: String?,
    tilesSwapping: Boolean
): Boolean =
    currentJob == null && deletingJob == null && !tilesSwapping

/**
 * Whether a cache wipe may start (v1.1.32 F1). The
 * wipe is the fourth actor on the same shared tree
 * (filesDir/osmdroid) — downloads, deletes and the
 * backup swap/export all refuse at their own doors,
 * but the wipe never checked the two tile flags: it
 * snapshots the tree's paths with listFiles(), and a
 * swap that renames the tree in mid-wipe makes those
 * paths point at the freshly imported tiles, so the
 * wipe deletes the new tree while the swap then writes
 * rows that claim DOWNLOADED. A wipe that starts
 * mid-export walks the same way into a zip that fails
 * halfway. Same four-way shape as [canStartTileJob]:
 * the button already refuses while a job or a delete
 * runs, so the two flags are the part this gate adds.
 * Pure, unit-tested.
 */
fun canStartCacheWipe(
    currentJob: String?,
    deletingJob: String?,
    tilesSwapping: Boolean,
    tilesExporting: Boolean
): Boolean =
    currentJob == null && deletingJob == null &&
        !tilesSwapping && !tilesExporting
