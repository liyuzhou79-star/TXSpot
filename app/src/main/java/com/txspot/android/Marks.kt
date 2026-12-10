package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Multi-mark mode: up to 100 points on the map, fed in
 * order, with disguise settings that make the feed look
 * less mechanical. It rides on the v0.4.0 route engine —
 * the same haversine / pointAlongRoute / nextRouteDistance
 * math, the same one-second service tick — with two
 * differences: the feed can jump straight from point to
 * point instead of walking, and every fed coordinate can
 * be jittered and held per stop. Nothing here touches
 * Android: every function is pure and unit-tested.
 */
const val MAX_MARKS = 100
const val MIN_MARKS = 1
const val MAX_TEMPLATES = 20

const val MOVE_SMOOTH = "smooth"
const val MOVE_JUMP = "jump"

const val JITTER_SMALL = "small"
const val JITTER_MEDIUM = "medium"
const val JITTER_LARGE = "large"

/** How far a fed point may drift from the true point, in meters. */
fun jitterMetersFor(level: String): Double = when (level) {
    JITTER_MEDIUM -> 30.0
    JITTER_LARGE -> 80.0
    else -> 10.0
}

/** All disguise knobs in one place, so a template can snapshot them. */
data class DisguiseSettings(
    val moveMode: String = MOVE_SMOOTH,
    val jitterEnabled: Boolean = true,
    val jitterLevel: String = JITTER_MEDIUM,
    val dwellSeconds: Int = 10,
    val speedMps: Double = SPEED_WALK_MPS,
    val speedJitterEnabled: Boolean = true,
    val endMode: String = END_STOP,
    val cornerArc: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("moveMode", moveMode)
        put("jitterEnabled", jitterEnabled)
        put("jitterLevel", jitterLevel)
        put("dwellSeconds", dwellSeconds)
        put("speedMps", speedMps)
        put("speedJitterEnabled", speedJitterEnabled)
        put("endMode", endMode)
        put("cornerArc", cornerArc)
    }

    companion object {
        /** Missing or broken fields fall back to defaults, never a crash. */
        fun fromJson(obj: JSONObject?): DisguiseSettings {
            if (obj == null) return DisguiseSettings()
            return try {
                val mode = obj.optString("moveMode", MOVE_SMOOTH)
                    .takeIf { it == MOVE_SMOOTH || it == MOVE_JUMP } ?: MOVE_SMOOTH
                val level = obj.optString("jitterLevel", JITTER_MEDIUM)
                    .takeIf {
                        it == JITTER_SMALL || it == JITTER_MEDIUM || it == JITTER_LARGE
                    } ?: JITTER_MEDIUM
                val dwell = obj.optInt("dwellSeconds", 10).coerceIn(0, 300)
                val speed = when {
                    obj.has("speedMps") -> obj.optDouble("speedMps", SPEED_WALK_MPS)
                        .takeIf { isValidSpeedMps(it) } ?: SPEED_WALK_MPS
                    obj.has("speedKmh") -> speedToMps(obj.optDouble("speedKmh", 5.0))
                        .coerceIn(0.5, 50.0)
                    else -> SPEED_WALK_MPS
                }
                val endMode = if (obj.has("endMode")) {
                    obj.optString("endMode").takeIf { isValidEndMode(it) } ?: END_STOP
                } else if (obj.optBoolean("loop", false)) END_LOOP else END_STOP
                DisguiseSettings(
                    moveMode = mode,
                    jitterEnabled = obj.optBoolean("jitterEnabled", true),
                    jitterLevel = level,
                    dwellSeconds = dwell,
                    speedMps = speed,
                    speedJitterEnabled = obj.optBoolean("speedJitterEnabled", true),
                    endMode = endMode,
                    cornerArc = obj.optBoolean("cornerArc", false)
                )
            } catch (_: Exception) {
                DisguiseSettings()
            }
        }

        fun fromJsonString(json: String): DisguiseSettings {
            return try {
                fromJson(JSONObject(json))
            } catch (_: Exception) {
                DisguiseSettings()
            }
        }
    }
}

fun encodeDisguise(disguise: DisguiseSettings): String = disguise.toJson().toString()

/**
 * A fed point with GPS-like drift: a random bearing and a
 * random radius (square-rooted, so the drift is uniform
 * over the disc, not bunched at the centre). Meters = 0
 * returns the point untouched. The stored true point is
 * never changed — only the coordinate handed to the
 * system is jittered.
 */
fun jitterPoint(
    point: LocationPoint,
    meters: Double,
    random: java.util.Random
): LocationPoint {
    if (meters <= 0) return point
    val radius = meters * sqrt(random.nextDouble())
    val bearing = random.nextDouble() * 2 * PI
    val dLat = radius * cos(bearing) / 111_320.0
    val dLon = radius * sin(bearing) /
        (111_320.0 * cos(point.latitude * PI / 180.0).coerceAtLeast(0.01))
    val jittered = LocationPoint(point.latitude + dLat, point.longitude + dLon)
    return if (isValidPoint(jittered)) jittered else point
}

/**
 * One leg's real speed. With speed jitter on, each leg
 * re-rolls inside ±15% of the set speed; off means the
 * set speed exactly.
 */
fun effectiveSpeedMps(
    baseMps: Double,
    speedJitterEnabled: Boolean,
    random: java.util.Random
): Double {
    if (!speedJitterEnabled) return baseMps
    return baseMps * (0.85 + random.nextDouble() * 0.30)
}

/**
 * The disguise a running marks walk should use right now
 * (v1.0.58 F1). The walk starts on a snapshot of the
 * settings, but the capsules in Settings write prefs at
 * once — flipping jitter or speed mid-walk used to do
 * nothing until the next walk. Merge the live settings
 * over the snapshot every step, and re-roll this leg's
 * speed once when the speed or its jitter changed, so
 * the new speed applies on the next tick instead of
 * waiting for the next mark crossing to re-roll it.
 * Returns the merged disguise and the leg speed to run
 * with; when nothing changed both come back as they were.
 * Corner arc is deliberately NOT merged: the path and the
 * per-mark trigger table are baked at the start, and
 * swapping the path under a running walk would move the
 * fed point — it applies from the next walk.
 */
fun refreshMarksDisguise(
    started: DisguiseSettings,
    current: DisguiseSettings,
    legSpeedMps: Double,
    random: java.util.Random
): Pair<DisguiseSettings, Double> {
    val merged = started.copy(
        moveMode = current.moveMode,
        jitterEnabled = current.jitterEnabled,
        jitterLevel = current.jitterLevel,
        dwellSeconds = current.dwellSeconds,
        speedMps = current.speedMps,
        speedJitterEnabled = current.speedJitterEnabled,
        endMode = current.endMode
    )
    val speed = if (current.speedMps != started.speedMps ||
        current.speedJitterEnabled != started.speedJitterEnabled
    ) {
        effectiveSpeedMps(current.speedMps, current.speedJitterEnabled, random)
    } else {
        legSpeedMps
    }
    return merged to speed
}

/**
 * A marks dwell shifted past a pause (v1.0.61 F2): the
 * dwell deadline is wall-clock time, but the paused feed
 * never runs a step, so a pause that outlasts the rest of
 * the dwell would silently skip it — the walk froze, the
 * dwell clock did not. Move the deadline forward by the
 * paused time, but only when the dwell was still running
 * when the pause began: no dwell (<= 0), or one that had
 * already ended before the pause, comes back unchanged.
 */
fun shiftDwellAfterPause(
    dwellUntilMillis: Long,
    pausedSinceMillis: Long,
    resumeMillis: Long
): Long {
    if (dwellUntilMillis <= 0L) return dwellUntilMillis
    if (dwellUntilMillis <= pausedSinceMillis) return dwellUntilMillis
    return dwellUntilMillis + (resumeMillis - pausedSinceMillis)
}

/**
 * The disguise a save or a walk should store. A typed-but-
 * unconfirmed custom speed counts as the current speed (the
 * text field has no Confirm button of its own on the marks
 * page); a typed-but-invalid one is null, so the caller can
 * show the error instead of silently saving the old speed.
 * speedIndex 3 means the custom slot, anything else means a
 * preset — the stored disguise is already the right one.
 */
fun effectiveDisguise(
    disguise: DisguiseSettings,
    speedIndex: Int,
    customSpeedText: String
): DisguiseSettings? {
    if (speedIndex != 3) return disguise
    val custom = customSpeedText.toDoubleOrNull()
        ?.takeIf { isValidSpeedMps(it) } ?: return null
    return disguise.copy(speedMps = custom)
}

/** One saved template: points in order plus the disguise snapshot. */
data class MarksTemplate(
    val id: String,
    val name: String,
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings,
    val createdAt: Long,
    val lastUsedAt: Long?
)

fun newMarksTemplate(
    name: String,
    points: List<LocationPoint>,
    disguise: DisguiseSettings,
    now: Long
): MarksTemplate = MarksTemplate(UUID.randomUUID().toString(), name, points, disguise, now, null)

fun marksTemplateToJson(template: MarksTemplate): JSONObject =
    JSONObject().apply {
        put("id", template.id)
        put("name", template.name)
        put("points", pointsToJsonArray(template.points))
        put("disguise", template.disguise.toJson())
        put("createdAt", template.createdAt)
        if (template.lastUsedAt != null) put("lastUsedAt", template.lastUsedAt)
    }

/** A bad row is skipped, never allowed to crash the whole list. */
fun marksTemplateFromJson(obj: JSONObject): MarksTemplate? {
    return try {
        val points = decodePointsArray(obj.optJSONArray("points"))
        if (points.isEmpty() || points.size > MAX_MARKS) return null
        MarksTemplate(
            id = obj.optString("id").ifEmpty { UUID.randomUUID().toString() },
            name = obj.optString("name"),
            points = points,
            disguise = DisguiseSettings.fromJson(obj.optJSONObject("disguise")),
            createdAt = obj.optLong("createdAt", 0L),
            lastUsedAt = if (obj.has("lastUsedAt")) obj.optLong("lastUsedAt") else null
        )
    } catch (_: Exception) {
        null
    }
}

fun encodeMarksTemplates(templates: List<MarksTemplate>): String {
    val array = JSONArray()
    templates.forEach { array.put(marksTemplateToJson(it)) }
    return array.toString()
}

/** Damaged JSON decodes to an empty list, not a crash. */
fun decodeMarksTemplates(json: String): List<MarksTemplate> {
    return try {
        val array = JSONArray(json)
        val out = ArrayList<MarksTemplate>()
        for (i in 0 until array.length()) {
            // v1.0.48 F4: a non-object row used to throw here
            // and wipe the whole list; skip it instead.
            val obj = array.optJSONObject(i) ?: continue
            marksTemplateFromJson(obj)?.let { out.add(it) }
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Add a template. Returns null when the list is already
 * full, so the caller can say so instead of silently
 * dropping it.
 */
fun addMarksTemplate(
    templates: List<MarksTemplate>,
    template: MarksTemplate
): List<MarksTemplate>? {
    if (templates.size >= MAX_TEMPLATES) return null
    return templates + template
}

fun removeMarksTemplate(
    templates: List<MarksTemplate>,
    id: String
): List<MarksTemplate> = templates.filterNot { it.id == id }

fun renameMarksTemplate(
    templates: List<MarksTemplate>,
    id: String,
    newName: String
): List<MarksTemplate> =
    templates.map { if (it.id == id) it.copy(name = newName) else it }

fun replaceMarksTemplate(
    templates: List<MarksTemplate>,
    template: MarksTemplate
): List<MarksTemplate> =
    templates.map { if (it.id == template.id) template else it }

/** A marks walk in progress, kept in Prefs so a killed service can resume it. */
data class MarksWalkState(
    val templateId: String,
    val name: String,
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings,
    val distanceMeters: Double,
    val index: Int,
    val dwellUntilMillis: Long,
    val legSpeedMps: Double,
    val reversed: Boolean = false,
    val startedAt: Long
)

fun marksWalkStateToJson(state: MarksWalkState): JSONObject =
    JSONObject().apply {
        put("templateId", state.templateId)
        put("name", state.name)
        put("points", pointsToJsonArray(state.points))
        put("disguise", state.disguise.toJson())
        put("distance", state.distanceMeters)
        put("index", state.index)
        put("dwellUntil", state.dwellUntilMillis)
        put("legSpeedMps", state.legSpeedMps)
        put("reversed", state.reversed)
        put("startedAt", state.startedAt)
    }

/** A bad row decodes to null, never a crash. */
fun marksWalkStateFromJson(obj: JSONObject): MarksWalkState? {
    return try {
        val points = decodePointsArray(obj.optJSONArray("points"))
        if (points.isEmpty() || points.size > MAX_MARKS) return null
        val speed = obj.optDouble("legSpeedMps", 0.0)
        if (speed <= 0) return null
        MarksWalkState(
            templateId = obj.optString("templateId").ifEmpty { "draft" },
            name = obj.optString("name"),
            points = points,
            disguise = DisguiseSettings.fromJson(obj.optJSONObject("disguise")),
            distanceMeters = obj.optDouble("distance", 0.0).coerceAtLeast(0.0),
            index = obj.optInt("index", 0).coerceIn(0, points.size - 1),
            dwellUntilMillis = obj.optLong("dwellUntil", 0L),
            legSpeedMps = speed,
            reversed = obj.optBoolean("reversed", false),
            startedAt = obj.optLong("startedAt", 0L)
        )
    } catch (_: Exception) {
        null
    }
}

fun encodeMarksWalkState(state: MarksWalkState): String =
    marksWalkStateToJson(state).toString()

/** Damaged JSON decodes to null, not a crash. */
fun decodeMarksWalkState(json: String): MarksWalkState? {
    return try {
        marksWalkStateFromJson(JSONObject(json))
    } catch (_: Exception) {
        null
    }
}

private fun pointsToJsonArray(points: List<LocationPoint>): JSONArray {
    val array = JSONArray()
    points.forEach { point ->
        array.put(JSONObject().apply {
            put("lat", point.latitude)
            put("lon", point.longitude)
        })
    }
    return array
}

/** Bad rows are skipped, never allowed to crash the whole list. */
fun decodePointsArray(array: JSONArray?): List<LocationPoint> {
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

/** Append a mark. Returns null when the list is already full. */
fun addMark(points: List<LocationPoint>, point: LocationPoint): List<LocationPoint>? {
    if (points.size >= MAX_MARKS) return null
    return points + point
}

/**
 * Total length of the legs before stop [index]: the
 * distance at which the walker is standing exactly on
 * that stop. Index 0 is 0.
 */
fun cumulativeDistanceToIndex(points: List<LocationPoint>, index: Int): Double {
    if (index <= 0) return 0.0
    var total = 0.0
    for (i in 0 until minOf(index, points.size - 1)) {
        total += haversineMeters(points[i], points[i + 1])
    }
    return total
}

/**
 * Distance along the path of the mark at [index]: on a
 * rounded walk the per-mark trigger distance from
 * [markDistances] (null when corner arcs are off), else
 * the plain cumulative leg distance. Jump mode feeds the
 * mark itself, so this is where the walker stands —
 * keeping it in the walk state means flipping back to
 * smooth mid-walk resumes from the mark, not from
 * wherever the smooth walk last was (v1.0.87 F1).
 */
fun markDistanceAlongPath(
    markDistances: List<Double>?,
    points: List<LocationPoint>,
    index: Int
): Double =
    markDistances?.getOrNull(index) ?: cumulativeDistanceToIndex(points, index)

/**
 * The next mark to dwell on when the walker is already
 * standing on it (v1.0.91 F1): two marks in a row on the
 * same point share one distance along the path, so the
 * crossed-mark check — which needs the distance to grow
 * past a mark — never fires for the second one, and its
 * dwell is silently skipped while the station number
 * jumps past it. The walker is already there, so dwell
 * on it now instead of walking past. Forward looks at
 * index + 1, the way back (ping-pong) at index - 1.
 * Returns the mark's index, or -1 when there is no next
 * mark on this exact spot. Distances come from the same
 * table the step code measures against (the trigger
 * table on a rounded path, else the leg cumulatives),
 * so two marks on one point compare exactly equal.
 */
fun nextSameSpotMarkIndex(
    markDistances: List<Double>?,
    points: List<LocationPoint>,
    index: Int,
    distanceMeters: Double,
    reversed: Boolean
): Int {
    val nextIndex = if (reversed) index - 1 else index + 1
    if (nextIndex !in points.indices) return -1
    val at = markDistanceAlongPath(markDistances, points, nextIndex)
    return if (at == distanceMeters) nextIndex else -1
}

/**
 * A ping-pong turn that lands back on the mark the walker
 * just dwelled on (v1.1.3 F1): the turn dwell must be
 * skipped, or the end mark sits through two dwells in a
 * row with no movement between them. A normal arrival
 * never hits this — the arrival dwell already records
 * the turned-around direction, so the next step's turn
 * check is false. Only the same-spot arrival (v1.0.91
 * F1) leaves the direction untouched: it swaps the index
 * and the dwell deadline but not [reversed], so the next
 * step bounces at the end and the turn branch would sit
 * on the same mark a second time. [dwellUntilMillis] > 0
 * means a dwell was set on this mark and has just run
 * out (a mid-leg step always clears it to 0); [endpoint]
 * -1 means no turn at all. Loop wraps cannot hit this
 * either: a wrap lands on the other end, never the mark
 * just sat on.
 */
fun skipTurnDwellAtSameMark(index: Int, endpoint: Int, dwellUntilMillis: Long): Boolean =
    endpoint >= 0 && index == endpoint && dwellUntilMillis > 0

/**
 * Which stop (0-based) the walk crossed while moving from
 * [oldDistance] to [newDistance], or -1 when no stop was
 * crossed. Landing exactly on a stop counts as crossing
 * it, so the dwell pause fires there.
 */
fun crossedStopIndex(
    oldDistance: Double,
    newDistance: Double,
    points: List<LocationPoint>
): Int {
    if (points.size < 2 || newDistance <= oldDistance) return -1
    for (i in 1 until points.size) {
        val at = cumulativeDistanceToIndex(points, i)
        if (at > oldDistance && at <= newDistance) return i
    }
    return -1
}

/**
 * Which stop (0-based) the walk crossed while moving
 * backwards from [oldDistance] to [newDistance], or -1
 * when none was crossed. Landing exactly on a stop
 * counts as crossing it. The first stop met while moving
 * backwards is the one returned, so a long step that
 * jumps two stops still reports the nearer one first.
 */
fun crossedStopIndexReversed(
    oldDistance: Double,
    newDistance: Double,
    points: List<LocationPoint>
): Int {
    if (points.size < 2 || newDistance >= oldDistance) return -1
    var found = -1
    for (i in 1 until points.size) {
        val at = cumulativeDistanceToIndex(points, i)
        if (at < oldDistance && at >= newDistance) found = i
    }
    return found
}

/**
 * The next mark in jump mode, plus which way the walk is
 * facing after the jump. Stop returns null after the last
 * mark; loop wraps to the first mark; ping-pong turns
 * around at both ends and walks back. One mark alone
 * always returns null — there is nowhere to jump to.
 */
fun nextJumpIndex(
    index: Int,
    count: Int,
    reversed: Boolean,
    endMode: String
): Pair<Int, Boolean>? {
    if (count <= 0) return null
    return when (endMode) {
        END_LOOP -> (if (index + 1 < count) index + 1 else 0) to false
        END_PINGPONG -> {
            if (!reversed) {
                if (index + 1 < count) (index + 1) to false
                else if (count > 1) (count - 2) to true
                else null
            } else {
                if (index - 1 >= 0) (index - 1) to true
                else if (count > 1) 1 to false
                else null
            }
        }
        else -> if (index + 1 < count) (index + 1) to false else null
    }
}

/**
 * The mark a smooth walk sits on when a step wraps past the
 * end of a loop-mode walk, or -1 when the step does not wrap
 * (v1.0.46 F2).
 *
 * The crossed-mark check needs the new distance to be larger
 * than the old one, so a step that wraps (new < old) never
 * reports the last mark — it would never get its dwell, and
 * the first mark would never get one again after the first
 * lap, while jump mode sits on every mark. Treat the wrap as
 * arriving at the last mark — unless the walk was already
 * sitting on it (distance == total, left there by the last
 * mark's own dwell), in which case the step leaves the last
 * mark and arrives at the first one.
 */
fun loopWrapArrivalMark(
    endMode: String,
    oldDistance: Double,
    nextDistance: Double,
    total: Double,
    count: Int
): Int {
    if (endMode != END_LOOP || count < 2) return -1
    if (nextDistance >= oldDistance) return -1
    return if (oldDistance >= total) 0 else count - 1
}

/**
 * Radius of a corner arc, in meters: 30, or a quarter of
 * the shorter leg, whichever is smaller — so a short leg
 * never gets its arc cut past the next corner.
 */
fun cornerArcRadius(legBefore: Double, legAfter: Double): Double =
    minOf(30.0, 0.25 * minOf(legBefore, legAfter))

/**
 * The arc that cuts one corner: from the tangent point on
 * the incoming leg, around the circle, to the tangent
 * point on the outgoing leg, in 8 segments. The vertex
 * itself is not on the arc — the walk swings around it.
 * A straight corner returns just the two tangent points;
 * a zero-length leg returns the vertex.
 */
fun arcCornerPoints(
    prev: LocationPoint,
    vertex: LocationPoint,
    next: LocationPoint
): List<LocationPoint> {
    val legBefore = haversineMeters(prev, vertex)
    val legAfter = haversineMeters(vertex, next)
    if (legBefore <= 0 || legAfter <= 0) return listOf(vertex)
    val r = cornerArcRadius(legBefore, legAfter)
    // Work on a flat local plane, in meters from the vertex.
    val cosLat = cos(vertex.latitude * PI / 180.0).coerceAtLeast(0.01)
    fun toMeters(p: LocationPoint): Pair<Double, Double> =
        (p.longitude - vertex.longitude) * 111_320.0 * cosLat to
            (p.latitude - vertex.latitude) * 111_320.0
    fun toPoint(x: Double, y: Double): LocationPoint =
        LocationPoint(
            vertex.latitude + y / 111_320.0,
            vertex.longitude + x / (111_320.0 * cosLat)
        )
    val (ax, ay) = toMeters(prev)
    val (cx, cy) = toMeters(next)
    val lenA = sqrt(ax * ax + ay * ay)
    val lenC = sqrt(cx * cx + cy * cy)
    if (lenA <= 0 || lenC <= 0) return listOf(vertex)
    val u1x = ax / lenA
    val u1y = ay / lenA
    val u2x = cx / lenC
    val u2y = cy / lenC
    val t1x = u1x * r
    val t1y = u1y * r
    val t2x = u2x * r
    val t2y = u2y * r
    val dot = (u1x * u2x + u1y * u2y).coerceIn(-1.0, 1.0)
    val theta = acos(dot)
    // Straight through: the two legs are one line in the
    // same direction, so there is no turn to round — walk
    // the two tangent points as a straight segment. (The
    // old code fell into the hairpin branch here and drew a
    // half-circle that jumped ~12 m off each leg.)
    if (theta > PI - 1e-6) return listOf(toPoint(t1x, t1y), toPoint(t2x, t2y))
    val sinHalf = sin(theta / 2)
    if (sinHalf < 1e-6) return listOf(toPoint(t1x, t1y), toPoint(t2x, t2y))
    val bx = u1x + u2x
    val by = u1y + u2y
    val blen = sqrt(bx * bx + by * by)
    val (ox, oy) = if (blen < 1e-9) {
        // Legs fold back on each other: the centre sits r
        // metres off the vertex, perpendicular to them.
        -u1y * r to u1x * r
    } else {
        val d = r / sinHalf
        bx / blen * d to by / blen * d
    }
    val a1 = atan2(t1y - oy, t1x - ox)
    val a2 = atan2(t2y - oy, t2x - ox)
    var delta = a2 - a1
    while (delta > PI) delta -= 2 * PI
    while (delta < -PI) delta += 2 * PI
    val segments = 8
    val out = ArrayList<LocationPoint>()
    for (i in 0..segments) {
        val a = a1 + delta * i / segments
        out.add(toPoint(ox + r * cos(a), oy + r * sin(a)))
    }
    return out
}

/**
 * The marks path with every interior corner cut by a
 * circular arc (see [arcCornerPoints]). The first and
 * last marks stay exactly where they are; the path is a
 * little shorter than the straight legs. One or two marks
 * come back unchanged.
 */
fun smoothedMarksPath(points: List<LocationPoint>): List<LocationPoint> {
    if (points.size < 3) return points
    val out = ArrayList<LocationPoint>()
    out.add(points.first())
    for (i in 1 until points.size - 1) {
        out.addAll(arcCornerPoints(points[i - 1], points[i], points[i + 1]))
    }
    out.add(points.last())
    return out
}

/**
 * Where each mark sits on the smoothed (corner-arc) path:
 * the distance along the rounded path at which the walker
 * is closest to that mark. The first mark is 0, the last
 * is the smoothed total; an interior mark takes the
 * midpoint of its corner arc (the closest approach to the
 * mark — the walker never passes through the vertex
 * itself). The midpoint is the middle of the arc by path
 * length, so a straight corner (two tangent points, no
 * arc) lands exactly on the mark instead of 30 m past it,
 * and a degenerate arc (a single point, from a
 * zero-length leg) lands on the vertex. Fewer than three
 * marks have no corners, so this is just the plain leg
 * distances. The step code must use these distances —
 * not the straight-leg cumulatives — whenever it measures
 * a walk on the smoothed path, or every corner makes the
 * walker jump ahead by the length the arc cut off (about
 * 13 m for a 90-degree corner at radius 30 m).
 */
fun smoothedMarkDistances(points: List<LocationPoint>): List<Double> {
    if (points.size < 3) {
        return points.indices.map { cumulativeDistanceToIndex(points, it) }
    }
    val path = ArrayList<LocationPoint>()
    val arcRange = ArrayList<IntRange>()
    path.add(points.first())
    for (i in 1 until points.size - 1) {
        val arc = arcCornerPoints(points[i - 1], points[i], points[i + 1])
        val start = path.size
        path.addAll(arc)
        arcRange.add(start until path.size)
    }
    path.add(points.last())
    val cum = ArrayList<Double>()
    var total = 0.0
    cum.add(0.0)
    for (i in 1 until path.size) {
        total += haversineMeters(path[i - 1], path[i])
        cum.add(total)
    }
    val out = ArrayList<Double>()
    out.add(0.0)
    for (range in arcRange) {
        out.add((cum[range.first] + cum[range.last]) / 2.0)
    }
    out.add(total)
    return out
}

/**
 * First mark crossed while walking forward from
 * [oldDistance] to [newDistance], or -1 when none was
 * crossed. Landing exactly on a mark counts as crossing
 * it, so the dwell pause fires there. [distances] is the
 * per-mark distance table — straight-leg cumulatives, or
 * [smoothedMarkDistances] on a rounded path.
 */
fun crossedMarkIndex(
    oldDistance: Double,
    newDistance: Double,
    distances: List<Double>
): Int {
    if (distances.size < 2 || newDistance <= oldDistance) return -1
    for (i in 1 until distances.size) {
        if (distances[i] > oldDistance && distances[i] <= newDistance) return i
    }
    return -1
}

/**
 * First mark met while walking backwards from
 * [oldDistance] to [newDistance], or -1 when none was
 * met. The first stop met while moving backwards is the
 * one returned, so a long step that jumps two marks still
 * reports the nearer one first.
 */
fun crossedMarkIndexReversed(
    oldDistance: Double,
    newDistance: Double,
    distances: List<Double>
): Int {
    if (distances.size < 2 || newDistance >= oldDistance) return -1
    var found = -1
    for (i in 1 until distances.size) {
        if (distances[i] < oldDistance && distances[i] >= newDistance) found = i
    }
    return found
}

/**
 * Which mark (0-based) the walker is heading for at
 * [distance]: the next mark ahead while walking forward,
 * the next mark behind while walking backwards, the last
 * mark once past the end.
 */
fun headingMarkIndex(
    distances: List<Double>,
    distance: Double,
    reversed: Boolean
): Int {
    if (distances.isEmpty()) return 0
    return if (reversed) {
        var heading = 0
        for (i in distances.indices) {
            if (distances[i] < distance) heading = i
        }
        heading
    } else {
        for (i in distances.indices) {
            if (distances[i] > distance) return i
        }
        distances.size - 1
    }
}

/**
 * Walking progress for the marks page card (v1.0.19
 * F1): which fraction of the walk is done, from the
 * 0-based index of the mark being walked to. Null when
 * there is no progress to measure — a single mark is
 * not a walk (MockService feeds it forever, it never
 * finishes), so drawing a bar there would sit at 100%
 * from the first second and claim the walk is done.
 * Same shape as Routes.routeProgressFraction, which
 * fixed the same class of lie on the route page
 * (v1.0.13 F3). Pure, unit-tested.
 */
fun marksWalkProgress(index: Int, total: Int): Float? {
    if (total < 2) return null
    return ((index + 1).toFloat() / total).coerceIn(0f, 1f)
}
