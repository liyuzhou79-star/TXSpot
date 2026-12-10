package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * One saved place. Favorites and history share this shape:
 * a favorite is a place the user named, a history entry is a
 * place the user actually used, with lastUsedAt set.
 */
data class SavedPlace(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
    val lastUsedAt: Long?,
    /** Pinned favorites sort to the front (v1.0.9 F13). */
    val pinned: Boolean = false,
    /** When it was pinned; pinned rows sort by this, oldest pin first. */
    val pinnedAtMillis: Long = 0L
) {
    val point: LocationPoint get() = LocationPoint(latitude, longitude)
}

fun newSavedPlace(name: String, point: LocationPoint, now: Long): SavedPlace =
    SavedPlace(UUID.randomUUID().toString(), name, point.latitude, point.longitude, now, null)

fun savedPlaceToJson(place: SavedPlace): JSONObject =
    JSONObject().apply {
        put("id", place.id)
        put("name", place.name)
        put("lat", place.latitude)
        put("lon", place.longitude)
        put("createdAt", place.createdAt)
        if (place.lastUsedAt != null) put("lastUsedAt", place.lastUsedAt)
        if (place.pinned) {
            put("pinned", true)
            put("pinnedAt", place.pinnedAtMillis)
        }
    }

/** A bad row is skipped, never allowed to crash the whole list. */
fun savedPlaceFromJson(obj: JSONObject): SavedPlace? {
    return try {
        val point = LocationPoint(obj.optDouble("lat"), obj.optDouble("lon"))
        if (!isValidPoint(point)) return null
        SavedPlace(
            id = obj.optString("id").ifEmpty { UUID.randomUUID().toString() },
            name = obj.optString("name"),
            latitude = point.latitude,
            longitude = point.longitude,
            createdAt = obj.optLong("createdAt", 0L),
            lastUsedAt = if (obj.has("lastUsedAt")) obj.optLong("lastUsedAt") else null,
            // Rows written before v1.0.9 have no pin keys.
            pinned = obj.optBoolean("pinned", false),
            pinnedAtMillis = obj.optLong("pinnedAt", 0L)
        )
    } catch (_: Exception) {
        null
    }
}

fun encodeSavedPlaces(places: List<SavedPlace>): String {
    val array = JSONArray()
    places.forEach { array.put(savedPlaceToJson(it)) }
    return array.toString()
}

/** Damaged JSON decodes to an empty list, not a crash. */
fun decodeSavedPlaces(json: String): List<SavedPlace> {
    return try {
        val array = JSONArray(json)
        val out = ArrayList<SavedPlace>()
        for (i in 0 until array.length()) {
            // v1.0.48 F4: a non-object row used to throw here
            // and wipe the whole list; skip it instead.
            val obj = array.optJSONObject(i) ?: continue
            savedPlaceFromJson(obj)?.let { out.add(it) }
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

/** Two points are "the same place" when they match to 6 decimals. */
fun samePlace(a: LocationPoint, b: LocationPoint): Boolean =
    String.format(java.util.Locale.US, "%.6f", a.latitude) ==
        String.format(java.util.Locale.US, "%.6f", b.latitude) &&
        String.format(java.util.Locale.US, "%.6f", a.longitude) ==
        String.format(java.util.Locale.US, "%.6f", b.longitude)

const val MAX_FAVORITES = 50
const val MAX_HISTORY = 20

/**
 * Add a favorite. Returns null when the list is already full,
 * so the caller can say so instead of silently dropping it.
 */
fun addFavorite(favorites: List<SavedPlace>, place: SavedPlace): List<SavedPlace>? {
    if (favorites.size >= MAX_FAVORITES) return null
    if (favorites.any { samePlace(it.point, place.point) }) return favorites
    return favorites + place
}

fun removeFavorite(favorites: List<SavedPlace>, id: String): List<SavedPlace> =
    favorites.filterNot { it.id == id }

fun renameFavorite(favorites: List<SavedPlace>, id: String, newName: String): List<SavedPlace> =
    favorites.map { if (it.id == id) it.copy(name = newName) else it }

/**
 * A favorite renamed from "家" to "公司" renames the
 * history row at the same place too (v1.0.79 F1).
 * v1.0.48 F1 only made the *next* use follow the new
 * name, so a renamed favorite kept showing its old name
 * in history until it was used again — and using it from
 * the history row fed the old name straight back. At
 * most one row matches: history dedups by place. The new
 * name is the user's own word for the point, so it
 * replaces whatever the row said before — a good name
 * or a coordinate label alike.
 */
fun renameHistoryPlace(
    history: List<SavedPlace>,
    point: LocationPoint,
    newName: String
): List<SavedPlace> =
    history.map { if (samePlace(it.point, point)) it.copy(name = newName) else it }

/**
 * A walk config renamed from "上班路" to "公司路线"
 * renames the history row the walk left behind too
 * (v1.0.88 F2): starting a walk records its first stop
 * under the walk's name (v1.0.77 F1/F3), so the old name
 * sat in history until the walk ran again — the same gap
 * v1.0.79 F1 closed for favorite points. Only rows at
 * the walk's first stop *and* still carrying the old
 * name follow: the row at that point may belong to a
 * favorite point instead, and its name is the user's
 * word for the point, not the walk's.
 */
fun renameHistoryWalk(
    history: List<SavedPlace>,
    firstPoint: LocationPoint,
    oldName: String,
    newName: String
): List<SavedPlace> =
    history.map {
        if (samePlace(it.point, firstPoint) && it.name == oldName) {
            it.copy(name = newName)
        } else {
            it
        }
    }

/**
 * Pin or unpin one favorite (v1.0.9 F13). Unpinning
 * clears the pin time, so the row falls back to its
 * original spot in the list.
 */
fun setFavoritePinned(
    favorites: List<SavedPlace>,
    id: String,
    pinned: Boolean,
    now: Long
): List<SavedPlace> =
    favorites.map {
        if (it.id == id) {
            if (pinned) it.copy(pinned = true, pinnedAtMillis = now)
            else it.copy(pinned = false, pinnedAtMillis = 0L)
        } else {
            it
        }
    }

/**
 * Pinned rows first, in pin order (earliest pin on
 * top); the rest keep their original order — the sort
 * is stable and unpinned rows all compare equal.
 */
fun sortFavoritesByPin(favorites: List<SavedPlace>): List<SavedPlace> =
    favorites.sortedWith(compareBy({ !it.pinned }, { it.pinnedAtMillis }))

/**
 * True when [name] is just the "lat, lon" fallback label
 * [recordUse] builds for a bare map pin (v1.0.48 F1).
 * A real place name never parses as two doubles in
 * coordinate ranges, so this tells the two apart.
 */
fun isCoordinateLabel(name: String): Boolean {
    val parts = name.split(",")
    if (parts.size != 2) return false
    val lat = parts[0].trim().toDoubleOrNull() ?: return false
    val lon = parts[1].trim().toDoubleOrNull() ?: return false
    return lat in -90.0..90.0 && lon in -180.0..180.0
}

/**
 * Record a used point in history. A repeat of the same place
 * keeps one entry and its id, only refreshes lastUsedAt
 * and moves to the front. Newest first, capped at 20.
 * The name follows the fresh one — a favorite renamed
 * from "家" to "公司" shows as "公司" (v1.0.48 F1) —
 * except when the fresh name is only the coordinate
 * fallback label of a bare map pin: then the old name
 * stays, so starting from the map never clobbers a
 * good name with "39.904200, 116.407400".
 */
fun recordHistory(history: List<SavedPlace>, place: SavedPlace, now: Long): List<SavedPlace> {
    val existing = history.firstOrNull { samePlace(it.point, place.point) }
    val name = if (existing != null && isCoordinateLabel(place.name)) {
        existing.name
    } else {
        place.name
    }
    val updated = (existing ?: place).copy(lastUsedAt = now, name = name)
    val rest = history.filterNot { samePlace(it.point, place.point) }
    return (listOf(updated) + rest).take(MAX_HISTORY)
}

/** "3 min ago" style label for a history row. Pure, unit-tested. */
fun relativeTimeParts(lastUsedAt: Long, now: Long): Pair<Long, Int> {
    val minutes = ((now - lastUsedAt) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> Pair(0, 0)
        minutes < 60 -> Pair(minutes, 1)
        minutes < 60 * 24 -> Pair(minutes / 60, 2)
        else -> Pair(minutes / (60 * 24), 3)
    }
}
