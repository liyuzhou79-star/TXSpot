package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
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

private fun tileXToLon(x: Int, zoom: Int): Double {
    val n = 1 shl zoom
    return (x + 0.5) / n * 360.0 - 180.0
}

private fun tileYToLat(y: Int, zoom: Int): Double {
    val n = 1 shl zoom
    val t = PI * (1.0 - 2.0 * (y + 0.5) / n)
    val sinh = (kotlin.math.exp(t) - kotlin.math.exp(-t)) / 2.0
    return kotlin.math.atan(sinh) * 180.0 / PI
}

/** Rough tile estimate for a hand-drawn polygon: count tile centres inside it. */
fun offlinePolygonTileCount(
    points: List<LocationPoint>,
    zoomMin: Int,
    zoomMax: Int
): Long {
    if (points.size < 3 || zoomMax < zoomMin) return 0
    // Unwrap longitudes around the first point so a polygon
    // crossing the antimeridian still counts.
    val base = points.first().longitude
    val lons = points.map { p ->
        var lon = p.longitude
        while (lon - base > 180.0) lon -= 360.0
        while (lon - base < -180.0) lon += 360.0
        lon
    }
    val lats = points.map { it.latitude }
    val bbox = OfflineBbox(
        lonMin = lons.min(),
        lonMax = lons.max(),
        latMin = lats.min(),
        latMax = lats.max()
    )
    var total = 0L
    for (z in zoomMin..zoomMax) {
        val n = 1 shl z
        val x0 = lonToTileX(bbox.lonMin, z, n)
        val x1 = lonToTileX(bbox.lonMax, z, n)
        val y0 = latToTileY(bbox.latMax, z, n)
        val y1 = latToTileY(bbox.latMin, z, n)
        if (x1 < x0 || y1 < y0) continue
        for (x in x0..x1) {
            val lon = tileXToLon(x, z)
            for (y in y0..y1) {
                if (offlinePointInPolygon(lon, tileYToLat(y, z), points, lons)) total++
            }
        }
    }
    return total
}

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
    val layers: String = OFFLINE_LAYER_STANDARD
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
                layers = o.optString("layers", OFFLINE_LAYER_STANDARD)
            )
        }.filter { it.id.isNotEmpty() }
    } catch (_: Exception) {
        emptyList()
    }
}
