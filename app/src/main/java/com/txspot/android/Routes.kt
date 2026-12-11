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

const val MAX_ROUTE_STOPS = 100
const val MIN_ROUTE_STOPS = 2
const val MAX_SAVED_ROUTES = 20

fun newSavedRoute(name: String, stops: List<LocationPoint>, now: Long): SavedRoute =
    SavedRoute(UUID.randomUUID().toString(), name, stops, now, null)

/** Speed presets, m/s. Custom is typed in, 0.5–50. */
const val SPEED_WALK_MPS = 1.4
const val SPEED_BIKE_MPS = 4.0
const val SPEED_CAR_MPS = 16.7

/** What to do at the end of a route or marks walk. */
const val END_STOP = "stop"
const val END_LOOP = "loop"
const val END_PINGPONG = "pingpong"

fun isValidEndMode(mode: String): Boolean =
    mode == END_STOP || mode == END_LOOP || mode == END_PINGPONG

fun isValidSpeedMps(mps: Double): Boolean = mps in 0.5..50.0

/** Old km/h values divide by 3.6 when migrating stored data. */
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

/** Which kind of running feed the home screen should display (v1.0.21 F5). */
enum class RunningDisplayKind { MARKS, ROUTE, POINT }

/**
 * What the home screen should show for a running feed, taken
 * from the persisted running record alone (v1.0.21 F5).
 * The service's live statics take over and refine it once
 * they report in; until then this is the display, so a
 * re-entry never shows a stale favourite point as the
 * running feed.
 */
data class RunningDisplaySeed(
    val kind: RunningDisplayKind,
    val name: String?,
    val stops: List<LocationPoint>,
    val distanceMeters: Double,
    val reversed: Boolean,
    /** Marks walk only: the mark being fed / walked towards. 0 otherwise. */
    val index: Int,
    val currentPoint: LocationPoint,
    val startedAtMillis: Long
)

/**
 * Pure: pick the display seed for the running feed from the
 * persisted records. Same rule as resumeDecision in
 * Background.kt (v1.1.45 L3) — the valid record that started
 * most recently wins, so the home screen and the service can
 * never disagree about which feed is running; the old kind
 * order (marks > route > point) only breaks ties. Null when
 * no feed is running. A record that fails its own validity
 * check (too few stops, an invalid point) is skipped, never
 * allowed to pose as the running feed.
 */
fun runningDisplaySeed(
    activeMock: ActiveMock?,
    activeRouteWalk: RouteWalkState?,
    activeMarksWalk: MarksWalkState?
): RunningDisplaySeed? {
    // (startedAt, kind rank, seed): newest wins, ties keep
    // the old kind order.
    val candidates = listOfNotNull(
        activeMarksWalk?.takeIf { it.points.isNotEmpty() }?.let { walk ->
            val current = if (walk.disguise.moveMode == MOVE_SMOOTH) {
                pointAlongRoute(walk.points, walk.distanceMeters)
                    ?: walk.points.getOrNull(walk.index)
                    ?: walk.points.first()
            } else {
                walk.points.getOrNull(walk.index) ?: walk.points.first()
            }
            Triple(
                walk.startedAt, 2,
                RunningDisplaySeed(
                    kind = RunningDisplayKind.MARKS,
                    name = walk.name,
                    stops = walk.points,
                    distanceMeters = walk.distanceMeters,
                    reversed = walk.reversed,
                    index = walk.index,
                    currentPoint = current,
                    startedAtMillis = walk.startedAt
                )
            )
        },
        activeRouteWalk?.takeIf { it.stops.size >= MIN_ROUTE_STOPS }?.let { walk ->
            Triple(
                walk.startedAt, 1,
                RunningDisplaySeed(
                    kind = RunningDisplayKind.ROUTE,
                    name = walk.name,
                    stops = walk.stops,
                    distanceMeters = walk.distanceMeters,
                    reversed = walk.reversed,
                    index = 0,
                    currentPoint = pointAlongRoute(walk.stops, walk.distanceMeters)
                        ?: walk.stops.first(),
                    startedAtMillis = walk.startedAt
                )
            )
        },
        activeMock?.let { mock ->
            val point = LocationPoint(mock.latitude, mock.longitude)
            if (!isValidPoint(point)) return@let null
            Triple(
                mock.startedAtMillis, 0,
                RunningDisplaySeed(
                    kind = RunningDisplayKind.POINT,
                    name = null,
                    stops = listOf(point),
                    distanceMeters = 0.0,
                    reversed = false,
                    index = 0,
                    currentPoint = point,
                    startedAtMillis = mock.startedAtMillis
                )
            )
        }
    )
    return candidates.maxWithOrNull(
        compareBy({ it.first }, { it.second })
    )?.third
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
 * Walk progress as a 0..1 fraction for the progress bar
 * (v1.0.13 F3): a route of identical stops has total 0,
 * and covered / 0 is NaN — coerceIn cannot catch NaN (it
 * compares false against both ends and returns it as-is),
 * so a zero total is 0 here, never NaN.
 */
fun routeProgressFraction(coveredMeters: Double, totalMeters: Double): Float {
    if (totalMeters <= 0.0) return 0f
    return (coveredMeters / totalMeters).toFloat().coerceIn(0f, 1f)
}

/**
 * True when a walk has nowhere to go (v1.0.68 F1): every
 * stop sits on the same point, so the total length is 0.
 * The step code feeds in place instead of finishing at
 * once — the same shape as a single-mark walk, which
 * feeds forever until the user stops it. A negative total
 * cannot come out of haversine math; it counts too, so a
 * bad value can never slip into the "finished" branch.
 */
fun isZeroLengthWalk(totalMeters: Double): Boolean = totalMeters <= 0.0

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

/**
 * One ping-pong step: walk to the end, turn around, walk
 * back to the start, and so on. The expanded coordinate u
 * runs 0..2*total (there and back); folding it back gives
 * the distance along the route, and the second value says
 * which way the walker is facing after the step. A
 * zero-length route stays at 0, facing forward.
 */
fun nextPingPongDistance(
    current: Double,
    reversed: Boolean,
    speedMps: Double,
    dtSeconds: Double,
    total: Double
): Pair<Double, Boolean> {
    if (total <= 0) return 0.0 to false
    val span = 2 * total
    val u = if (reversed) span - current else current
    var next = (u + speedMps * dtSeconds) % span
    if (next < 0) next += span
    return if (next <= total) next to false else (span - next) to true
}

/**
 * Which stop (1-based) the walker is heading for while
 * walking backwards. It is the stop at the start of the
 * leg being walked, or 1 when the walker is at the start.
 */
fun stationIndexWhenReversing(stops: List<LocationPoint>, distanceMeters: Double): Int {
    if (stops.size <= 1) return stops.size
    var heading = 1
    for (i in stops.indices) {
        if (cumulativeDistanceToIndex(stops, i) < distanceMeters) heading = i + 1
    }
    return heading
}

/**
 * Which stop (1-based) the walking progress shows, in
 * either direction (v1.0.17 F1): walking forward it is
 * the next stop ahead; walking backwards (ping-pong
 * return leg) it is the next stop behind. The map status
 * line, the notification and the ball already branch on
 * the direction — the route page used to always take the
 * forward branch, so on the way back it showed a stop
 * already passed.
 */
fun routeStationNumber(
    stops: List<LocationPoint>,
    distanceMeters: Double,
    reversed: Boolean
): Int = if (reversed) {
    stationIndexWhenReversing(stops, distanceMeters)
} else {
    stationIndexAtDistance(stops, distanceMeters)
}

/**
 * The polyline between two distances along the route, for
 * drawing one leg (for example the leg being walked right
 * now, in green). Empty when the range is empty.
 */
fun subRoutePointsBetween(
    stops: List<LocationPoint>,
    fromMeters: Double,
    toMeters: Double
): List<LocationPoint> {
    if (stops.isEmpty() || toMeters <= fromMeters) return emptyList()
    val out = ArrayList<LocationPoint>()
    pointAlongRoute(stops, fromMeters)?.let { out.add(it) }
    for (i in 1 until stops.size) {
        val at = cumulativeDistanceToIndex(stops, i)
        if (at > fromMeters && at < toMeters) out.add(stops[i])
    }
    pointAlongRoute(stops, toMeters)?.let { out.add(it) }
    return out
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
    val endMode: String,
    val reversed: Boolean = false,
    val startedAt: Long
)

fun routeWalkStateToJson(state: RouteWalkState): JSONObject =
    JSONObject().apply {
        put("routeId", state.routeId)
        put("name", state.name)
        put("stops", stopsToJsonArray(state.stops))
        put("distance", state.distanceMeters)
        put("speedMps", state.speedMps)
        put("endMode", state.endMode)
        put("reversed", state.reversed)
        put("startedAt", state.startedAt)
    }

/** A bad row is skipped, never allowed to crash the whole list. */
fun routeWalkStateFromJson(obj: JSONObject): RouteWalkState? {
    return try {
        val stops = decodeStopsArray(obj.optJSONArray("stops"))
        if (stops.size < MIN_ROUTE_STOPS) return null
        val speed = obj.optDouble("speedMps", 0.0)
        if (speed <= 0) return null
        val endMode = if (obj.has("endMode")) {
            obj.optString("endMode").takeIf { isValidEndMode(it) } ?: END_STOP
        } else if (obj.optBoolean("loop", false)) END_LOOP else END_STOP
        RouteWalkState(
            routeId = obj.optString("routeId").ifEmpty { UUID.randomUUID().toString() },
            name = obj.optString("name"),
            stops = stops,
            distanceMeters = obj.optDouble("distance", 0.0).coerceAtLeast(0.0),
            speedMps = speed,
            endMode = endMode,
            reversed = obj.optBoolean("reversed", false),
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
            // v1.0.48 F4: a non-object row used to throw here
            // and wipe the whole list; skip it instead.
            val obj = array.optJSONObject(i) ?: continue
            savedRouteFromJson(obj)?.let { out.add(it) }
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
