package com.txspot.android

import org.json.JSONObject

/** Kinds of the last connected record (v1.0.32 F1). */
const val LAST_CONNECTED_POINT = "point"
const val LAST_CONNECTED_ROUTE = "route"
const val LAST_CONNECTED_MARKS = "marks"

/**
 * The last record a feed was connected to: kind, name,
 * id and the points to feed again. Written on every
 * start (MockService's three internal start paths) and
 * never cleared on stop — a feed that died in the
 * background leaves this behind, so the home screen can
 * show it again and restart it with one tap instead of
 * falling back to a stale last point.
 */
data class LastConnectedRecord(
    val kind: String, // LAST_CONNECTED_POINT | ROUTE | MARKS
    val name: String?,
    val id: String,
    val points: List<LocationPoint>,
    val speedMps: Double,
    val endMode: String,
    val disguise: DisguiseSettings
) {
    /**
     * The point the home pin defaults to: the point
     * itself, a route's first stop, a marks walk's
     * first mark.
     */
    fun displayPoint(): LocationPoint = points.first()

    fun toJson(): String = JSONObject().apply {
        put("kind", kind)
        put("name", name)
        put("id", id)
        put("points", encodeStops(points))
        put("speedMps", speedMps)
        put("endMode", endMode)
        put("disguise", encodeDisguise(disguise))
    }.toString()

    companion object {
        /** Bad JSON decodes to null, never a crash, never a half record. */
        fun fromJson(json: String): LastConnectedRecord? {
            if (json.isBlank()) return null
            return try {
                val obj = JSONObject(json)
                val kind = obj.optString("kind")
                if (kind != LAST_CONNECTED_POINT && kind != LAST_CONNECTED_ROUTE &&
                    kind != LAST_CONNECTED_MARKS
                ) return null
                val points = decodeStops(obj.optString("points", "[]"))
                if (points.isEmpty()) return null
                val speed = obj.optDouble("speedMps", 0.0)
                if (kind != LAST_CONNECTED_POINT && !isValidSpeedMps(speed)) return null
                if (kind == LAST_CONNECTED_ROUTE && points.size < MIN_ROUTE_STOPS) {
                    return null
                }
                if (kind == LAST_CONNECTED_MARKS && points.size > MAX_MARKS) return null
                LastConnectedRecord(
                    kind = kind,
                    name = obj.optString("name").takeIf { it.isNotEmpty() },
                    id = obj.optString("id"),
                    points = points,
                    speedMps = if (kind == LAST_CONNECTED_POINT) 0.0 else speed,
                    endMode = obj.optString("endMode")
                        .takeIf { isValidEndMode(it) } ?: END_STOP,
                    disguise = DisguiseSettings.fromJsonString(
                        obj.optString("disguise", "{}")
                    )
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

/**
 * Pure: merge a new single-point start into the stored
 * record. A restart of the same point (resume, timer,
 * boot) keeps the name it was started with; a move to a
 * different point takes the new name (or none, and the
 * home screen shows its coordinates instead).
 */
fun mergeLastConnectedPoint(
    existing: LastConnectedRecord?,
    point: LocationPoint,
    name: String?
): LastConnectedRecord {
    if (existing != null && existing.kind == LAST_CONNECTED_POINT &&
        existing.points.size == 1 && samePlace(existing.points.first(), point)
    ) {
        return existing
    }
    return LastConnectedRecord(
        kind = LAST_CONNECTED_POINT,
        name = name?.takeIf { it.isNotEmpty() },
        id = "",
        points = listOf(point),
        speedMps = 0.0,
        endMode = END_STOP,
        disguise = DisguiseSettings()
    )
}
