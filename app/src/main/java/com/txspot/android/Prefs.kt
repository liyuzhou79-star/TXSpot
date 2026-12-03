package com.txspot.android

import android.content.Context
import android.content.SharedPreferences

/**
 * All settings live in one SharedPreferences file, on the device
 * only. Nothing here ever leaves the phone.
 */
class Prefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("txspot", Context.MODE_PRIVATE)

    companion object {
        const val LANGUAGE_SYSTEM = "system"
        const val LANGUAGE_ZH = "zh"
        const val LANGUAGE_EN = "en"

        const val LAYER_OSM = "osm"
        const val LAYER_ESRI = "esri"

        const val DEFAULT_LATITUDE = 39.9042 // Beijing
        const val DEFAULT_LONGITUDE = 116.4074
        const val DEFAULT_ZOOM = 12.0
    }

    var language: String
        get() = prefs.getString("language", LANGUAGE_SYSTEM) ?: LANGUAGE_SYSTEM
        set(value) = prefs.edit().putString("language", value).apply()

    var tileLayer: String
        get() = prefs.getString("tile_layer", LAYER_OSM) ?: LAYER_OSM
        set(value) = prefs.edit().putString("tile_layer", value).apply()

    /** How often the mock feed repeats the point, in seconds (5 or 10). */
    var intervalSeconds: Int
        get() = prefs.getInt("interval_seconds", 10)
        set(value) = prefs.edit().putInt("interval_seconds", value).apply()

    var lastLatitude: Double
        get() = prefs.getString("last_lat", null)?.toDoubleOrNull() ?: DEFAULT_LATITUDE
        set(value) = prefs.edit().putString("last_lat", value.toString()).apply()

    var lastLongitude: Double
        get() = prefs.getString("last_lon", null)?.toDoubleOrNull() ?: DEFAULT_LONGITUDE
        set(value) = prefs.edit().putString("last_lon", value.toString()).apply()

    var lastZoom: Double
        get() = prefs.getString("last_zoom", null)?.toDoubleOrNull() ?: DEFAULT_ZOOM
        set(value) = prefs.edit().putString("last_zoom", value.toString()).apply()

    fun saveLastPoint(point: LocationPoint) {
        lastLatitude = point.latitude
        lastLongitude = point.longitude
    }

    fun lastPoint(): LocationPoint = LocationPoint(lastLatitude, lastLongitude)

    var favoritesJson: String
        get() = prefs.getString("favorites_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("favorites_json", value).apply()

    var historyJson: String
        get() = prefs.getString("history_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("history_json", value).apply()

    /** Keys of the built-in cities the user switched off. */
    var hiddenCities: Set<String>
        get() = prefs.getStringSet("hidden_cities", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("hidden_cities", value).apply()

    fun favorites(): List<SavedPlace> = decodeSavedPlaces(favoritesJson)
    fun saveFavorites(list: List<SavedPlace>) {
        favoritesJson = encodeSavedPlaces(list)
    }

    fun history(): List<SavedPlace> = decodeSavedPlaces(historyJson)
    fun saveHistory(list: List<SavedPlace>) {
        historyJson = encodeSavedPlaces(list)
    }
}
