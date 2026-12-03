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

    var timersJson: String
        get() = prefs.getString("timers_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("timers_json", value).apply()

    fun timers(): List<MockTimer> = decodeMockTimers(timersJson)
    fun saveTimers(list: List<MockTimer>) {
        timersJson = encodeMockTimers(list)
    }

    /** The route being edited: just stops, no name yet. */
    var draftRouteJson: String
        get() = prefs.getString("draft_route_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("draft_route_json", value).apply()

    fun draftRoute(): List<LocationPoint> = decodeStops(draftRouteJson)
    fun saveDraftRoute(stops: List<LocationPoint>) {
        draftRouteJson = encodeStops(stops)
    }

    /** Draft speed in km/h, and what happens at the last stop. */
    var draftSpeedKmh: Double
        get() = prefs.getString("draft_speed_kmh", null)?.toDoubleOrNull()
            ?.takeIf { isValidSpeedKmh(it) } ?: SPEED_WALK_KMH
        set(value) = prefs.edit().putString("draft_speed_kmh", value.toString()).apply()

    var draftLoop: Boolean
        get() = prefs.getBoolean("draft_loop", false)
        set(value) = prefs.edit().putBoolean("draft_loop", value).apply()

    var savedRoutesJson: String
        get() = prefs.getString("saved_routes_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("saved_routes_json", value).apply()

    fun savedRoutes(): List<SavedRoute> = decodeSavedRoutes(savedRoutesJson)
    fun saveSavedRoutes(list: List<SavedRoute>) {
        savedRoutesJson = encodeSavedRoutes(list)
    }

    /**
     * The walk in progress, if any. Written every few
     * seconds while walking so a killed service can resume
     * it; cleared on stop or finish.
     */
    var activeRouteWalkJson: String?
        get() = prefs.getString("active_route_walk_json", null)
        set(value) = prefs.edit().putString("active_route_walk_json", value).apply()

    fun activeRouteWalk(): RouteWalkState? =
        activeRouteWalkJson?.let { decodeRouteWalkState(it) }

    fun saveActiveRouteWalk(state: RouteWalkState?) {
        activeRouteWalkJson = state?.let { encodeRouteWalkState(it) }
    }

    /**
     * When the current feed should stop by itself, in
     * epoch millis. 0 means no auto-stop is set. The service
     * reads this on every feed tick, so the home screen can
     * change it while a feed is running.
     */
    var autoStopAtMillis: Long
        get() = prefs.getLong("auto_stop_at", 0L)
        set(value) = prefs.edit().putLong("auto_stop_at", value).apply()

    /**
     * Default auto-stop length in minutes (0 = none, else
     * 5/10/30/60). Applied at every manual start; the home
     * screen dialog can override it for one session.
     */
    var defaultAutoStopMinutes: Int
        get() = prefs.getInt("default_auto_stop_minutes", 0)
        set(value) = prefs.edit().putInt("default_auto_stop_minutes", value).apply()

    /**
     * The single-point feed in progress, if any. Written when
     * a feed starts, cleared when it stops, so a killed service
     * or a reboot can pick it back up.
     */
    var activeMockJson: String?
        get() = prefs.getString("active_mock_json", null)
        set(value) = prefs.edit().putString("active_mock_json", value).apply()

    fun activeMock(): ActiveMock? =
        activeMockJson?.let { ActiveMock.fromJson(it) }

    fun saveActiveMock(state: ActiveMock?) {
        activeMockJson = state?.toJson()
    }

    /**
     * Resume the pre-reboot feed after a reboot. On by
     * default; the settings page can switch it off.
     */
    var autoResumeOnBoot: Boolean
        get() = prefs.getBoolean("auto_resume_on_boot", true)
        set(value) = prefs.edit().putBoolean("auto_resume_on_boot", value).apply()

    /** The battery-whitelist guide has been shown once. */
    var batteryGuideShown: Boolean
        get() = prefs.getBoolean("battery_guide_shown", false)
        set(value) = prefs.edit().putBoolean("battery_guide_shown", value).apply()

    // ---- Multi-mark disguise (v0.6.0) ----
    // One set of knobs, shared by the marks page and the
    // settings disguise sub-page; a template snapshots them.

    /** "smooth" walks the line, "jump" teleports stop to stop. */
    var disguiseMoveMode: String
        get() = prefs.getString("disguise_move_mode", MOVE_SMOOTH)
            ?.takeIf { it == MOVE_SMOOTH || it == MOVE_JUMP } ?: MOVE_SMOOTH
        set(value) = prefs.edit().putString("disguise_move_mode", value).apply()

    var disguiseJitterEnabled: Boolean
        get() = prefs.getBoolean("disguise_jitter", false)
        set(value) = prefs.edit().putBoolean("disguise_jitter", value).apply()

    /** "small" 10 m / "medium" 30 m / "large" 80 m. */
    var disguiseJitterLevel: String
        get() = prefs.getString("disguise_jitter_level", JITTER_SMALL)
            ?.takeIf {
                it == JITTER_SMALL || it == JITTER_MEDIUM || it == JITTER_LARGE
            } ?: JITTER_SMALL
        set(value) = prefs.edit().putString("disguise_jitter_level", value).apply()

    /** Seconds to sit on each mark, 0–300. */
    var disguiseDwellSeconds: Int
        get() = prefs.getInt("disguise_dwell_seconds", 5).coerceIn(0, 300)
        set(value) = prefs.edit().putInt("disguise_dwell_seconds", value).apply()

    var disguiseSpeedKmh: Double
        get() = prefs.getString("disguise_speed_kmh", null)?.toDoubleOrNull()
            ?.takeIf { isValidSpeedKmh(it) } ?: SPEED_WALK_KMH
        set(value) = prefs.edit().putString("disguise_speed_kmh", value.toString()).apply()

    var disguiseSpeedJitterEnabled: Boolean
        get() = prefs.getBoolean("disguise_speed_jitter", false)
        set(value) = prefs.edit().putBoolean("disguise_speed_jitter", value).apply()

    var disguiseLoop: Boolean
        get() = prefs.getBoolean("disguise_loop", false)
        set(value) = prefs.edit().putBoolean("disguise_loop", value).apply()

    fun disguiseSettings(): DisguiseSettings = DisguiseSettings(
        moveMode = disguiseMoveMode,
        jitterEnabled = disguiseJitterEnabled,
        jitterLevel = disguiseJitterLevel,
        dwellSeconds = disguiseDwellSeconds,
        speedKmh = disguiseSpeedKmh,
        speedJitterEnabled = disguiseSpeedJitterEnabled,
        loop = disguiseLoop
    )

    fun saveDisguiseSettings(settings: DisguiseSettings) {
        disguiseMoveMode = settings.moveMode
        disguiseJitterEnabled = settings.jitterEnabled
        disguiseJitterLevel = settings.jitterLevel
        disguiseDwellSeconds = settings.dwellSeconds
        disguiseSpeedKmh = settings.speedKmh
        disguiseSpeedJitterEnabled = settings.speedJitterEnabled
        disguiseLoop = settings.loop
    }

    /** The marks being edited: just points, up to 100. */
    var draftMarksJson: String
        get() = prefs.getString("draft_marks_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("draft_marks_json", value).apply()

    fun draftMarks(): List<LocationPoint> = decodePointsArray(
        try {
            org.json.JSONArray(draftMarksJson)
        } catch (_: Exception) {
            null
        }
    ).take(MAX_MARKS)

    fun saveDraftMarks(points: List<LocationPoint>) {
        draftMarksJson = org.json.JSONArray().apply {
            points.take(MAX_MARKS).forEach { point ->
                put(org.json.JSONObject().apply {
                    put("lat", point.latitude)
                    put("lon", point.longitude)
                })
            }
        }.toString()
    }

    var savedTemplatesJson: String
        get() = prefs.getString("saved_templates_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("saved_templates_json", value).apply()

    fun templates(): List<MarksTemplate> = decodeMarksTemplates(savedTemplatesJson)
    fun saveTemplates(list: List<MarksTemplate>) {
        savedTemplatesJson = encodeMarksTemplates(list)
    }

    /**
     * The marks walk in progress, if any. Written every few
     * seconds while walking so a killed service can resume
     * it; cleared on stop or finish.
     */
    var activeMarksWalkJson: String?
        get() = prefs.getString("active_marks_walk_json", null)
        set(value) = prefs.edit().putString("active_marks_walk_json", value).apply()

    fun activeMarksWalk(): MarksWalkState? =
        activeMarksWalkJson?.let { decodeMarksWalkState(it) }

    fun saveActiveMarksWalk(state: MarksWalkState?) {
        activeMarksWalkJson = state?.let { encodeMarksWalkState(it) }
    }
}
