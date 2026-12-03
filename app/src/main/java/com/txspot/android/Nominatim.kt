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
        val item = array.getJSONObject(i)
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

/** Search place names. Returns an empty list on any failure. */
suspend fun searchPlaces(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
    try {
        val connection = URL(buildSearchUrl(query)).openConnection() as HttpURLConnection
        connection.setRequestProperty("User-Agent", "TXSpot/${BuildConfig.VERSION_NAME}")
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext emptyList()
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        parseSearchResults(body)
    } catch (_: Exception) {
        emptyList()
    }
}
