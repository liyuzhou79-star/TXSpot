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
    val lastUsedAt: Long?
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
            lastUsedAt = if (obj.has("lastUsedAt")) obj.optLong("lastUsedAt") else null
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
            savedPlaceFromJson(array.getJSONObject(i))?.let { out.add(it) }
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
 * Record a used point in history. A repeat of the same place
 * keeps its original name and id, only refreshes lastUsedAt
 * and moves to the front. Newest first, capped at 20.
 */
fun recordHistory(history: List<SavedPlace>, place: SavedPlace, now: Long): List<SavedPlace> {
    val existing = history.firstOrNull { samePlace(it.point, place.point) }
    val updated = (existing ?: place).copy(lastUsedAt = now)
    val rest = history.filterNot { samePlace(it.point, place.point) }
    return (listOf(updated) + rest).take(MAX_HISTORY)
}

/** Frequent places the user pinned: at most 12, kept in order. */
const val MAX_FREQUENT_PLACES = 12

/** True when the point is already a frequent place. */
fun isFrequentPlace(places: List<SavedPlace>, point: LocationPoint): Boolean =
    places.any { samePlace(it.point, point) }

/**
 * Add a place. Returns null when the list is already full,
 * so the caller can say so instead of silently dropping it.
 * Call [isFrequentPlace] first for the "already there" case.
 */
fun addFrequentPlace(places: List<SavedPlace>, place: SavedPlace): List<SavedPlace>? {
    if (places.size >= MAX_FREQUENT_PLACES) return null
    return places + place
}

fun removeFrequentPlace(places: List<SavedPlace>, id: String): List<SavedPlace> =
    places.filterNot { it.id == id }
