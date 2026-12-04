package com.txspot.android

import java.util.Locale

/** A point the user picked on the map. */
data class LocationPoint(val latitude: Double, val longitude: Double)

/** "lat, lon" with six decimals, the same format the home screen shows. */
fun formatPoint(point: LocationPoint): String =
    String.format(Locale.US, "%.6f, %.6f", point.latitude, point.longitude)

/** A point is usable only inside the real latitude/longitude ranges. */
fun isValidPoint(point: LocationPoint): Boolean =
    point.latitude in -90.0..90.0 && point.longitude in -180.0..180.0

/**
 * One point as a saveable string, for rememberSaveable
 * (v1.0.21 F1): "lat,lon" at full Double precision, so a
 * rotation restores the exact point — formatPoint's six
 * decimals would silently move it. The Saver itself lives
 * in the UI file (it needs the compose runtime); this is
 * only the pure encode/decode.
 */
fun encodeLocationPoint(point: LocationPoint): String =
    "${point.latitude},${point.longitude}"

/** Null when the string is not an encoded valid point. */
fun decodeLocationPoint(text: String): LocationPoint? {
    val parts = text.split(",")
    if (parts.size != 2) return null
    val lat = parts[0].toDoubleOrNull() ?: return null
    val lon = parts[1].toDoubleOrNull() ?: return null
    val point = LocationPoint(lat, lon)
    return if (isValidPoint(point)) point else null
}

/** A point list as one saveable string: "lat,lon;lat,lon". */
fun encodeLocationPoints(points: List<LocationPoint>): String =
    points.joinToString(";") { encodeLocationPoint(it) }

/** Bad segments are skipped, never allowed to kill the whole list. */
fun decodeLocationPoints(text: String): List<LocationPoint> {
    if (text.isBlank()) return emptyList()
    return text.split(";").mapNotNull { decodeLocationPoint(it) }
}
