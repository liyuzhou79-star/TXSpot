package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One saved route: a named list of stops the user can walk
 * again later. The draft route (the one being edited) is
 * just a bare list of points in Prefs, not a SavedRoute.
 */
data class SavedRoute(
    val id: String,
    val name: String,
    val stops: List<LocationPoint>,
    val createdAt: Long,
    val lastUsedAt: Long?
)

const val MAX_ROUTE_STOPS = 10
const val MIN_ROUTE_STOPS = 2
const val MAX_SAVED_ROUTES = 20

/** Speed presets, km/h. Custom is typed in, 1–200. */
const val SPEED_WALK_KMH = 5.0
const val SPEED_BIKE_KMH = 15.0
const val SPEED_CAR_KMH = 60.0

fun newSavedRoute(name: String, stops: List<LocationPoint>, now: Long): SavedRoute =
    SavedRoute(UUID.randomUUID().toString(), name, stops, now, null)

fun isValidSpeedKmh(kmh: Double): Boolean = kmh in 1.0..200.0

fun speedToMps(kmh: Double): Double = kmh / 3.6

/** Great-circle distance between two points, in meters. */
fun haversineMeters(a: LocationPoint, b: LocationPoint): Double {
    val earthRadius = 6_371_000.0
    val lat1 = a.latitude * PI / 180.0
    val lat2 = b.latitude * PI / 180.0
    val dLat = (b.latitude - a.latitude) * PI / 180.0
    val dLon = (b.longitude - a.longitude) * PI / 180.0
    val h = sin(dLat / 2) * sin(dLat / 2) +
        cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * earthRadius * asin(sqrt(h))
}

/** Total length of the route, in meters. */
fun routeLengthMeters(stops: List<LocationPoint>): Double {
    var total = 0.0
    for (i in 0 until stops.size - 1) {
        total += haversineMeters(stops[i], stops[i + 1])
    }
    return total
}

/**
 * The position after walking [distanceMeters] along the
 * route. 0 means the first stop, past the end means the
 * last stop. One stop means that stop, empty means null.
 */
fun pointAlongRoute(stops: List<LocationPoint>, distanceMeters: Double): LocationPoint? {
    if (stops.isEmpty()) return null
    if (stops.size == 1 || distanceMeters <= 0) return stops.first()
    var remaining = distanceMeters
    for (i in 0 until stops.size - 1) {
        val leg = haversineMeters(stops[i], stops[i + 1])
        if (remaining <= leg) {
            val fraction = if (leg == 0.0) 0.0 else remaining / leg
            return LocationPoint(
                stops[i].latitude + (stops[i + 1].latitude - stops[i].latitude) * fraction,
                stops[i].longitude + (stops[i + 1].longitude - stops[i].longitude) * fraction
            )
        }
        remaining -= leg
    }
    return stops.last()
}

/**
 * The polyline from the start up to the position at
 * [distanceMeters], for drawing the "already walked" part.
 * Ends with the current position itself.
 */
fun subRoutePoints(stops: List<LocationPoint>, distanceMeters: Double): List<LocationPoint> {
    if (stops.isEmpty()) return emptyList()
    val out = ArrayList<LocationPoint>()
    out.add(stops.first())
    if (stops.size == 1 || distanceMeters <= 0) return out
    var remaining = distanceMeters
    for (i in 0 until stops.size - 1) {
        val leg = haversineMeters(stops[i], stops[i + 1])
        if (remaining <= leg) {
            pointAlongRoute(stops, distanceMeters)?.let { out.add(it) }
            return out
        }
        remaining -= leg
        out.add(stops[i + 1])
    }
    return out
}

/**
 * Which stop (1-based) the walker is heading for next.
 * Before the second stop it is 2; at the end it is the
 * number of stops.
 */
fun stationIndexAtDistance(stops: List<LocationPoint>, distanceMeters: Double): Int {
    if (stops.size <= 1) return stops.size
    var remaining = distanceMeters
    for (i in 0 until stops.size - 1) {
        val leg = haversineMeters(stops[i], stops[i + 1])
        if (remaining < leg) return i + 2
        remaining -= leg
    }
    return stops.size
}

/** Meters still to walk from [distanceMeters]. Never negative. */
fun remainingMeters(stops: List<LocationPoint>, distanceMeters: Double): Double =
    (routeLengthMeters(stops) - distanceMeters).coerceAtLeast(0.0)

/**
 * Where the walker is after one more step. Returns null
 * when a non-looping walk has reached the end; a looping
 * walk wraps back to the start of the route.
 */
fun nextRouteDistance(
    current: Double,
    speedMps: Double,
    dtSeconds: Double,
    totalLength: Double,
    loop: Boolean
): Double? {
    val next = current + speedMps * dtSeconds
    if (next < totalLength) return next
    if (loop && totalLength > 0) return next % totalLength
    return null
}

/** Append a stop. Returns null when the route is already full. */
fun addRouteStop(stops: List<LocationPoint>, point: LocationPoint): List<LocationPoint>? {
    if (stops.size >= MAX_ROUTE_STOPS) return null
    return stops + point
}

/** Swap a stop with its neighbour. Edges do not move. */
fun moveRouteStop(stops: List<LocationPoint>, index: Int, delta: Int): List<LocationPoint> {
    val target = index + delta
    if (index !in stops.indices || target !in stops.indices) return stops
    val out = stops.toMutableList()
    val tmp = out[index]
    out[index] = out[target]
    out[target] = tmp
    return out
}

fun removeRouteStop(stops: List<LocationPoint>, index: Int): List<LocationPoint> {
    if (index !in stops.indices) return stops
    return stops.filterIndexed { i, _ -> i != index }
}

/** A walk in progress, kept in Prefs so a killed service can resume it. */
data class RouteWalkState(
    val routeId: String,
    val name: String,
    val stops: List<LocationPoint>,
    val distanceMeters: Double,
    val speedMps: Double,
    val loop: Boolean,
    val startedAt: Long
)

fun routeWalkStateToJson(state: RouteWalkState): JSONObject =
    JSONObject().apply {
        put("routeId", state.routeId)
        put("name", state.name)
        put("stops", stopsToJsonArray(state.stops))
        put("distance", state.distanceMeters)
        put("speedMps", state.speedMps)
        put("loop", state.loop)
        put("startedAt", state.startedAt)
    }

/** A bad row is skipped, never allowed to crash the whole list. */
fun routeWalkStateFromJson(obj: JSONObject): RouteWalkState? {
    return try {
        val stops = decodeStopsArray(obj.optJSONArray("stops"))
        if (stops.size < MIN_ROUTE_STOPS) return null
        val speed = obj.optDouble("speedMps", 0.0)
        if (speed <= 0) return null
        RouteWalkState(
            routeId = obj.optString("routeId").ifEmpty { UUID.randomUUID().toString() },
            name = obj.optString("name"),
            stops = stops,
            distanceMeters = obj.optDouble("distance", 0.0).coerceAtLeast(0.0),
            speedMps = speed,
            loop = obj.optBoolean("loop", false),
            startedAt = obj.optLong("startedAt", 0L)
        )
    } catch (_: Exception) {
        null
    }
}

fun encodeRouteWalkState(state: RouteWalkState): String =
    routeWalkStateToJson(state).toString()

/** Damaged JSON decodes to null, not a crash. */
fun decodeRouteWalkState(json: String): RouteWalkState? {
    return try {
        routeWalkStateFromJson(JSONObject(json))
    } catch (_: Exception) {
        null
    }
}

private fun stopsToJsonArray(stops: List<LocationPoint>): JSONArray {
    val array = JSONArray()
    stops.forEach { point ->
        array.put(JSONObject().apply {
            put("lat", point.latitude)
            put("lon", point.longitude)
        })
    }
    return array
}

/** Bad rows are skipped, never allowed to crash the whole list. */
fun decodeStopsArray(array: JSONArray?): List<LocationPoint> {
    val out = ArrayList<LocationPoint>()
    if (array == null) return out
    for (i in 0 until array.length()) {
        try {
            val obj = array.getJSONObject(i)
            val point = LocationPoint(obj.optDouble("lat"), obj.optDouble("lon"))
            if (isValidPoint(point)) out.add(point)
        } catch (_: Exception) {
        }
    }
    return out
}

fun encodeStops(stops: List<LocationPoint>): String = stopsToJsonArray(stops).toString()

/** Damaged JSON decodes to an empty list, not a crash. */
fun decodeStops(json: String): List<LocationPoint> {
    return try {
        decodeStopsArray(JSONArray(json))
    } catch (_: Exception) {
        emptyList()
    }
}

fun savedRouteToJson(route: SavedRoute): JSONObject =
    JSONObject().apply {
        put("id", route.id)
        put("name", route.name)
        put("stops", stopsToJsonArray(route.stops))
        put("createdAt", route.createdAt)
        if (route.lastUsedAt != null) put("lastUsedAt", route.lastUsedAt)
    }

/** A bad row is skipped, never allowed to crash the whole list. */
fun savedRouteFromJson(obj: JSONObject): SavedRoute? {
    return try {
        val stops = decodeStopsArray(obj.optJSONArray("stops"))
        if (stops.size < MIN_ROUTE_STOPS) return null
        SavedRoute(
            id = obj.optString("id").ifEmpty { UUID.randomUUID().toString() },
            name = obj.optString("name"),
            stops = stops,
            createdAt = obj.optLong("createdAt", 0L),
            lastUsedAt = if (obj.has("lastUsedAt")) obj.optLong("lastUsedAt") else null
        )
    } catch (_: Exception) {
        null
    }
}

fun encodeSavedRoutes(routes: List<SavedRoute>): String {
    val array = JSONArray()
    routes.forEach { array.put(savedRouteToJson(it)) }
    return array.toString()
}

/** Damaged JSON decodes to an empty list, not a crash. */
fun decodeSavedRoutes(json: String): List<SavedRoute> {
    return try {
        val array = JSONArray(json)
        val out = ArrayList<SavedRoute>()
        for (i in 0 until array.length()) {
            savedRouteFromJson(array.getJSONObject(i))?.let { out.add(it) }
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Add a route. Returns null when the list is already full,
 * so the caller can say so instead of silently dropping it.
 */
fun addSavedRoute(routes: List<SavedRoute>, route: SavedRoute): List<SavedRoute>? {
    if (routes.size >= MAX_SAVED_ROUTES) return null
    return routes + route
}

fun removeSavedRoute(routes: List<SavedRoute>, id: String): List<SavedRoute> =
    routes.filterNot { it.id == id }

fun replaceSavedRoute(routes: List<SavedRoute>, route: SavedRoute): List<SavedRoute> =
    routes.map { if (it.id == route.id) route else it }
