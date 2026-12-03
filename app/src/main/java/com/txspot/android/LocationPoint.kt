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
