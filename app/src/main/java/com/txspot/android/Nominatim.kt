package com.txspot.android

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One place the search found. */
data class SearchResult(
    val name: String,
    val detail: String,
    val point: LocationPoint
)

/**
 * Nominatim (OpenStreetMap's place search, no key) request URL.
 * Kept as a pure function so the unit test can pin it.
 */
fun buildSearchUrl(query: String, limit: Int = 5): String {
    val encoded = URLEncoder.encode(query, "UTF-8")
    return "https://nominatim.openstreetmap.org/search?format=json&limit=$limit&q=$encoded"
}

/** Parse one Nominatim JSON array into results. Pure, unit-tested. */
fun parseSearchResults(json: String): List<SearchResult> {
    val array = JSONArray(json)
    val out = ArrayList<SearchResult>()
    for (i in 0 until array.length()) {
        // One bad row must not kill the whole list
        // (v1.0.56 F3, same family as v1.0.48 F4):
        // a non-object element used to throw here and
        // the whole search was misreported as a
        // network failure.
        val item = array.optJSONObject(i) ?: continue
        val lat = item.optDouble("lat", Double.NaN)
        val lon = item.optDouble("lon", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) continue
        val point = LocationPoint(lat, lon)
        if (!isValidPoint(point)) continue
        val name = item.optString("name").ifEmpty { item.optString("display_name") }
        out.add(SearchResult(name, item.optString("display_name"), point))
    }
    return out
}

/**
 * "lat,lon" typed in the search box. The search hint promises it
 * ("...or type latitude,longitude"), so it is parsed here before
 * the name search: two doubles separated by a comma (half- or
 * full-width), inside the real ranges. Anything else returns null
 * and the caller falls through to the place search. Pure,
 * unit-tested.
 */
fun parseCoordinateQuery(query: String): LocationPoint? {
    val parts = query.trim().split(",", "，")
    if (parts.size != 2) return null
    val lat = parts[0].trim().toDoubleOrNull() ?: return null
    val lon = parts[1].trim().toDoubleOrNull() ?: return null
    val point = LocationPoint(lat, lon)
    return if (isValidPoint(point)) point else null
}

/**
 * Search place names. Null on any failure (no network, server
 * error, bad JSON) — the caller must show "could not reach the
 * server", not "nothing found". An empty list means the search
 * worked and really found nothing.
 */
suspend fun searchPlaces(query: String): List<SearchResult>? = withContext(Dispatchers.IO) {
    try {
        val connection = URL(buildSearchUrl(query)).openConnection() as HttpURLConnection
        connection.setRequestProperty("User-Agent", "TXSpot/${BuildConfig.VERSION_NAME}")
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        parseSearchResults(body)
    } catch (_: Exception) {
        null
    }
}
