package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.PI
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
    val jitterEnabled: Boolean = false,
    val jitterLevel: String = JITTER_SMALL,
    val dwellSeconds: Int = 5,
    val speedKmh: Double = SPEED_WALK_KMH,
    val speedJitterEnabled: Boolean = false,
    val loop: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("moveMode", moveMode)
        put("jitterEnabled", jitterEnabled)
        put("jitterLevel", jitterLevel)
        put("dwellSeconds", dwellSeconds)
        put("speedKmh", speedKmh)
        put("speedJitterEnabled", speedJitterEnabled)
        put("loop", loop)
    }

    companion object {
        /** Missing or broken fields fall back to defaults, never a crash. */
        fun fromJson(obj: JSONObject?): DisguiseSettings {
            if (obj == null) return DisguiseSettings()
            return try {
                val mode = obj.optString("moveMode", MOVE_SMOOTH)
                    .takeIf { it == MOVE_SMOOTH || it == MOVE_JUMP } ?: MOVE_SMOOTH
                val level = obj.optString("jitterLevel", JITTER_SMALL)
                    .takeIf {
                        it == JITTER_SMALL || it == JITTER_MEDIUM || it == JITTER_LARGE
                    } ?: JITTER_SMALL
                val dwell = obj.optInt("dwellSeconds", 5).coerceIn(0, 300)
                val speed = obj.optDouble("speedKmh", SPEED_WALK_KMH)
                    .takeIf { isValidSpeedKmh(it) } ?: SPEED_WALK_KMH
                DisguiseSettings(
                    moveMode = mode,
                    jitterEnabled = obj.optBoolean("jitterEnabled", false),
                    jitterLevel = level,
                    dwellSeconds = dwell,
                    speedKmh = speed,
                    speedJitterEnabled = obj.optBoolean("speedJitterEnabled", false),
                    loop = obj.optBoolean("loop", false)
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
            marksTemplateFromJson(array.getJSONObject(i))?.let { out.add(it) }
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
 * The next mark in jump mode. Returns null when a
 * non-looping walk has fed the last mark; a looping walk
 * wraps back to the first mark.
 */
fun nextJumpIndex(index: Int, count: Int, loop: Boolean): Int? {
    val next = index + 1
    if (next < count) return next
    if (loop && count > 0) return 0
    return null
}
