package com.txspot.android

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * All settings live in one SharedPreferences file, on the device
 * only. Nothing here ever leaves the phone.
 */
class Prefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("txspot", Context.MODE_PRIVATE)

    companion object {
        const val LANGUAGE_SYSTEM = LANGUAGE_SYSTEM_CODE
        const val LANGUAGE_ZH_CN = "zh-CN"
        const val LANGUAGE_ZH_TW = "zh-TW"
        const val LANGUAGE_EN = "en"
        const val LANGUAGE_JA = "ja"
        const val LANGUAGE_KO = "ko"
        const val LANGUAGE_FR = "fr"
        const val LANGUAGE_DE = "de"

        const val LAYER_OSM = "osm"
        const val LAYER_ESRI = "esri"

        const val DEFAULT_LATITUDE = 39.9042 // Beijing
        const val DEFAULT_LONGITUDE = 116.4074
        const val DEFAULT_ZOOM = 12.0
    }

    /**
     * Stored language code. Read and write both go through
     * [normalizeLanguageCode]: an old "zh" reads back as
     * "zh-CN", and an unknown code (a hand-edited backup, a
     * language from a newer build) never sticks.
     */
    var language: String
        get() = normalizeLanguageCode(prefs.getString("language", LANGUAGE_SYSTEM))
        set(value) = prefs.edit().putString("language", normalizeLanguageCode(value)).apply()

    var tileLayer: String
        get() = prefs.getString("tile_layer", LAYER_OSM) ?: LAYER_OSM
        set(value) = prefs.edit().putString("tile_layer", value).apply()

    /**
     * Which half of the merged dynamic-route page was used
     * last (v1.1.44 F4). Read and write both go through
     * [sanitizeDynamicMode]: a stale or hand-edited value
     * falls back to the route mode. The mode used to live
     * only in memory, so a killed process always reopened
     * the route half — even when the user had been
     * working in the marks half.
     */
    var lastDynamicMode: String
        get() = sanitizeDynamicMode(prefs.getString("last_dynamic_mode", KIND_ROUTE))
        set(value) = prefs.edit()
            .putString("last_dynamic_mode", sanitizeDynamicMode(value)).apply()

    /**
     * Whether the follow lock was on (v1.1.45 L2). The lock
     * used to live only in memory, so a killed process
     * always came back unlocked — even when the user had
     * been following the pin. Read at startup, written
     * whenever the lock flips.
     */
    var followLocked: Boolean
        get() = prefs.getBoolean("follow_locked", false)
        set(value) = prefs.edit().putBoolean("follow_locked", value).apply()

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

    /** Draft speed in m/s, and what happens at the last stop. */
    var draftSpeedMps: Double
        get() {
            prefs.getString("draft_speed_mps", null)?.toDoubleOrNull()
                ?.takeIf { isValidSpeedMps(it) }?.let { return it }
            // A km/h value stored before v1.0.1: convert once.
            val old = prefs.getString("draft_speed_kmh", null)?.toDoubleOrNull()
            if (old != null) {
                val migrated = speedToMps(old).coerceIn(0.5, 50.0)
                draftSpeedMps = migrated
                prefs.edit().remove("draft_speed_kmh").apply()
                return migrated
            }
            return SPEED_WALK_MPS
        }
        set(value) = prefs.edit().putString("draft_speed_mps", value.toString()).apply()

    var draftEndMode: String
        get() {
            prefs.getString("draft_end_mode", null)
                ?.takeIf { isValidEndMode(it) }?.let { return it }
            val migrated = if (prefs.getBoolean("draft_loop", false)) END_LOOP else END_STOP
            draftEndMode = migrated
            prefs.edit().remove("draft_loop").apply()
            return migrated
        }
        set(value) = prefs.edit().putString("draft_end_mode", value).apply()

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
     * Whether the auto-stop deadline above came from the
     * default length (true) or was set by hand in the home
     * auto-stop dialog (false). A fresh feed replaces a
     * default-derived deadline with a fresh default, but
     * leaves a hand-set one alone (v1.1.2 F1). False on
     * old installs: a stored deadline of unknown origin is
     * treated as hand-set and kept once — it self-heals
     * when it passes or the feed stops.
     */
    var autoStopFromDefault: Boolean
        get() = prefs.getBoolean("auto_stop_from_default", false)
        set(value) = prefs.edit().putBoolean("auto_stop_from_default", value).apply()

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
     * The last record a feed was connected to (v1.0.32
     * F1): kind, name, id and points. Written on every
     * start, never cleared on stop — a feed that died in
     * the background leaves this behind, so the home
     * screen can show it again and restart it with one
     * tap instead of falling back to a stale last point.
     */
    var lastConnectedJson: String?
        get() = prefs.getString("last_connected_json", null)
        set(value) = prefs.edit().putString("last_connected_json", value).apply()

    fun lastConnected(): LastConnectedRecord? =
        lastConnectedJson?.let { LastConnectedRecord.fromJson(it) }

    fun saveLastConnected(record: LastConnectedRecord?) {
        lastConnectedJson = record?.toJson()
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
        get() = prefs.getBoolean("disguise_jitter", true)
        set(value) = prefs.edit().putBoolean("disguise_jitter", value).apply()

    /** "small" 10 m / "medium" 30 m / "large" 80 m. */
    var disguiseJitterLevel: String
        get() = prefs.getString("disguise_jitter_level", JITTER_MEDIUM)
            ?.takeIf {
                it == JITTER_SMALL || it == JITTER_MEDIUM || it == JITTER_LARGE
            } ?: JITTER_MEDIUM
        set(value) = prefs.edit().putString("disguise_jitter_level", value).apply()

    /** Seconds to sit on each mark, 0–300. */
    var disguiseDwellSeconds: Int
        get() = prefs.getInt("disguise_dwell_seconds", 10).coerceIn(0, 300)
        set(value) = prefs.edit().putInt("disguise_dwell_seconds", value).apply()

    var disguiseSpeedMps: Double
        get() {
            prefs.getString("disguise_speed_mps", null)?.toDoubleOrNull()
                ?.takeIf { isValidSpeedMps(it) }?.let { return it }
            // A km/h value stored before v1.0.1: convert once.
            val old = prefs.getString("disguise_speed_kmh", null)?.toDoubleOrNull()
            if (old != null) {
                val migrated = speedToMps(old).coerceIn(0.5, 50.0)
                disguiseSpeedMps = migrated
                prefs.edit().remove("disguise_speed_kmh").apply()
                return migrated
            }
            return SPEED_WALK_MPS
        }
        set(value) = prefs.edit().putString("disguise_speed_mps", value.toString()).apply()

    var disguiseSpeedJitterEnabled: Boolean
        get() = prefs.getBoolean("disguise_speed_jitter", true)
        set(value) = prefs.edit().putBoolean("disguise_speed_jitter", value).apply()

    var disguiseEndMode: String
        get() {
            prefs.getString("disguise_end_mode", null)
                ?.takeIf { isValidEndMode(it) }?.let { return it }
            val migrated = if (prefs.getBoolean("disguise_loop", false)) END_LOOP else END_STOP
            disguiseEndMode = migrated
            prefs.edit().remove("disguise_loop").apply()
            return migrated
        }
        set(value) = prefs.edit().putString("disguise_end_mode", value).apply()

    /** Round the corners between marks with a circular arc. */
    var disguiseCornerArc: Boolean
        get() = prefs.getBoolean("disguise_corner_arc", false)
        set(value) = prefs.edit().putBoolean("disguise_corner_arc", value).apply()

    /** Tap and key-action haptics. Off means no vibration at all. */
    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics_enabled", true)
        set(value) = prefs.edit().putBoolean("haptics_enabled", value).apply()

    fun disguiseSettings(): DisguiseSettings = DisguiseSettings(
        moveMode = disguiseMoveMode,
        jitterEnabled = disguiseJitterEnabled,
        jitterLevel = disguiseJitterLevel,
        dwellSeconds = disguiseDwellSeconds,
        speedMps = disguiseSpeedMps,
        speedJitterEnabled = disguiseSpeedJitterEnabled,
        endMode = disguiseEndMode,
        cornerArc = disguiseCornerArc
    )

    fun saveDisguiseSettings(settings: DisguiseSettings) {
        disguiseMoveMode = settings.moveMode
        disguiseJitterEnabled = settings.jitterEnabled
        disguiseJitterLevel = settings.jitterLevel
        disguiseDwellSeconds = settings.dwellSeconds
        disguiseSpeedMps = settings.speedMps
        disguiseSpeedJitterEnabled = settings.speedJitterEnabled
        disguiseEndMode = settings.endMode
        disguiseCornerArc = settings.cornerArc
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

    // ---- Saved walk configs (v1.0.4) ----
    // One list for both kinds: a route walk ("route") and a
    // marks walk ("marks"). Replaces the separate saved-route
    // and template lists; the favorites screen shows them in
    // its "route" tab. Old lists are left untouched, only
    // no longer written, so a rollback still finds them.

    var walkConfigsJson: String
        get() = prefs.getString("walk_configs_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("walk_configs_json", value).apply()

    fun walkConfigs(): List<WalkConfig> = decodeWalkConfigs(walkConfigsJson)
    fun saveWalkConfigs(list: List<WalkConfig>) {
        walkConfigsJson = encodeWalkConfigs(list)
    }

    /**
     * True once old templates and saved routes have been
     * copied into walk configs. Migration runs once, on
     * first read after the update.
     */
    var walkConfigsMigrated: Boolean
        get() = prefs.getBoolean("walk_configs_migrated", false)
        set(value) = prefs.edit().putBoolean("walk_configs_migrated", value).apply()

    // ---- Feed heartbeat (v1.0.4) ----
    // Last time the mock service was seen alive, epoch
    // millis. Written about every 10 seconds while a feed
    // runs; when the service is killed, the gap between this
    // and now is how long ago the feed died.

    var lastFeedAliveMillis: Long
        get() = prefs.getLong("last_feed_alive_millis", 0L)
        set(value) = prefs.edit().putLong("last_feed_alive_millis", value).apply()

    /**
     * The heartbeat value a "feed died" notification was
     * already posted for. Stops the same death from
     * notifying once a second while the home screen ticks.
     */
    var feedDiedNotifiedFor: Long
        get() = prefs.getLong("feed_died_notified_for", -1L)
        set(value) = prefs.edit().putLong("feed_died_notified_for", value).apply()

    /**
     * True while a feed is actually running. Written by
     * MockService on start, cleared on every clean stop
     * (manual, auto, finished, lost gates, never started).
     * When the process is killed the flag stays true, so
     * the home screen can tell a feed that died from one
     * that was never started. onDestroy deliberately does
     * not clear it: a kill does not reliably call it.
     */
    var feedWasRunning: Boolean
        get() = prefs.getBoolean("feed_was_running", false)
        set(value) = prefs.edit().putBoolean("feed_was_running", value).apply()

    // ---- Terms + update popup (v1.0.4) ----
    // Version the user last completed the terms + what's-new
    // flow for. Empty means never; the popup shows whenever
    // this differs from the running version.

    var lastSeenVersion: String
        get() = prefs.getString("last_seen_version", "") ?: ""
        set(value) = prefs.edit().putString("last_seen_version", value).apply()

    // ---- Floating status ball (v1.0.7 F6) ----
    // Shown on the desktop while a feed is running. On
    // by default; it only appears once the user grants
    // the overlay permission in the system settings,
    // and never nags about it.

    var floatBallEnabled: Boolean
        get() = prefs.getBoolean("float_ball_enabled", true)
        set(value) = prefs.edit().putBoolean("float_ball_enabled", value).apply()

    /** Last dragged position of the ball, in screen pixels. -1 = never dragged. */
    var floatBallX: Int
        get() = prefs.getInt("float_ball_x", -1)
        set(value) = prefs.edit().putInt("float_ball_x", value).apply()

    var floatBallY: Int
        get() = prefs.getInt("float_ball_y", -1)
        set(value) = prefs.edit().putInt("float_ball_y", value).apply()

    /**
     * Why the ball last failed to open (v1.0.7.1 hotfix).
     * The failure only leaves this note behind: the
     * switch is deliberately NOT touched (v1.0.8) — a
     * failure is usually a fixable refusal, and the next
     * tick retries it (backed off to 10 s), so switching
     * the ball off would hide the fix behind a switch
     * the user never touched. Empty = never failed (or
     * the last open worked — showUnsafe clears it).
     */
    var floatBallLastError: String
        get() = prefs.getString("float_ball_last_error", "") ?: ""
        set(value) = prefs.edit().putString("float_ball_last_error", value).apply()

    var floatBallLastErrorAtMillis: Long
        get() = prefs.getLong("float_ball_last_error_at", 0L)
        set(value) = prefs.edit().putLong("float_ball_last_error_at", value).apply()

    /**
     * When the ball's content last drew (v1.0.14 F1
     * probe): 0 = never drew for this show. Reset on
     * every show, written once by the content's first
     * composition — so a failure can tell "the window
     * was blocked" (drew, still no size) apart from
     * "our own composition never ran" (never drew).
     */
    var floatBallComposedAtMillis: Long
        get() = prefs.getLong("float_ball_composed_at", 0L)
        set(value) = prefs.edit().putLong("float_ball_composed_at", value).apply()

    // ---- Offline map packages (v1.0.8 F8) ----
    // One state row per package id (continent, "all" is not
    // stored — it is the sum of the seven continents).

    var offlineStatesJson: String
        get() = prefs.getString("offline_states_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("offline_states_json", value).apply()

    fun offlineStates(): List<OfflinePackageState> =
        decodeOfflineStates(offlineStatesJson)

    fun saveOfflineStates(list: List<OfflinePackageState>) {
        offlineStatesJson = encodeOfflineStates(list)
    }

    // ---- Permission audit (v1.0.11 F4) ----
    // Counts start with this version: rows written by an
    // older build do not exist, and nothing is backfilled.

    var permissionAuditJson: String
        get() = prefs.getString("permission_audit_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("permission_audit_json", value).apply()

    fun permissionAudit(): List<PermissionAuditRecord> =
        decodeAuditRecords(permissionAuditJson)

    /**
     * Record one request. `granted` null means the outcome
     * is not known yet (a settings page was opened): the
     * row stays pending until [resolvePermissionOutcome]
     * reads the live state back on resume.
     */
    fun recordPermissionRequest(id: String, granted: Boolean?) {
        permissionAuditJson = encodeAuditRecords(
            recordAuditRequest(
                permissionAudit(), id, granted, System.currentTimeMillis()
            )
        )
    }

    /** Resolve a pending row from the live state. */
    fun resolvePermissionOutcome(id: String, grantedNow: Boolean) {
        permissionAuditJson = encodeAuditRecords(
            resolveAuditOutcome(
                permissionAudit(), id, grantedNow, System.currentTimeMillis()
            )
        )
    }

    var permissionGateEventsJson: String
        get() = prefs.getString("permission_gate_events_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("permission_gate_events_json", value).apply()

    fun permissionGateEvents(): List<AuditGateEvent> =
        decodeGateEvents(permissionGateEventsJson)

    fun recordPermissionGateEvent(kind: String, trigger: String, detail: String = "") {
        val now = System.currentTimeMillis()
        val events = permissionGateEvents()
        // The ball retries every 10 s while refused: the
        // same gate closing again within a minute is one
        // blockage, not a new one — otherwise the list
        // would be one ball failure repeated fifty times.
        val newest = events.firstOrNull()
        if (newest != null && newest.kind == kind && newest.trigger == trigger &&
            now - newest.atMillis < 60_000L
        ) {
            return
        }
        permissionGateEventsJson = encodeGateEvents(
            recordGateEvent(events, kind, trigger, now, detail)
        )
    }

    // ---- Audit usage stats (v1.0.33 F3) ----
    // Counts start with this version: nothing is
    // backfilled, and 0 means "no records yet", not
    // "nothing ever happened before this version".

    var auditScreenshotStatsJson: String
        get() = prefs.getString("audit_screenshot_stats_json", "{}") ?: "{}"
        set(value) = prefs.edit().putString("audit_screenshot_stats_json", value).apply()

    fun screenshotStats(): ScreenshotStats =
        decodeScreenshotStats(auditScreenshotStatsJson)

    /**
     * The media key of the last screenshot already
     * counted. The in-memory dedupe in TXSpotApp dies
     * with the process; without this, the same screenshot
     * would be counted again after a restart while it is
     * still within the 60-second window.
     */
    var auditScreenshotCountedKey: String
        get() = prefs.getString("audit_screenshot_counted_key", "") ?: ""
        set(value) = prefs.edit().putString("audit_screenshot_counted_key", value).apply()

    /** Count one screenshot, unless this key was counted already. */
    fun recordScreenshotIfNew(key: String, atMillis: Long) {
        if (key == auditScreenshotCountedKey) return
        auditScreenshotCountedKey = key
        auditScreenshotStatsJson = encodeScreenshotStats(
            recordScreenshot(screenshotStats(), atMillis)
        )
    }

    /**
     * The media key of the last screenshot / recording
     * already warned about (v1.0.44 F3). The in-memory
     * dedupe in TXSpotApp used to die with the process,
     * so the same file could warn again after a restart
     * while it is still within the 60-second window —
     * even though the count next to it was already
     * persisted. Same key shape as the counted key
     * ("<uri>_<row id>"), so a screenshot and a
     * recording can never collide.
     */
    var screenWatchLastNotifiedKey: String
        get() = prefs.getString("screen_watch_last_notified_key", "") ?: ""
        set(value) = prefs.edit().putString("screen_watch_last_notified_key", value).apply()

    var auditMockFeedStatsJson: String
        get() = prefs.getString("audit_mock_feed_json", "{}") ?: "{}"
        set(value) = prefs.edit().putString("audit_mock_feed_json", value).apply()

    fun mockFeedStats(): MockFeedStats =
        decodeMockFeedStats(auditMockFeedStatsJson)

    /** Record one feed tick's outcome. */
    fun recordMockFeed(result: MockFeedResult) {
        auditMockFeedStatsJson = encodeMockFeedStats(
            recordMockFeed(mockFeedStats(), result, System.currentTimeMillis())
        )
    }

    /** Record one watchdog failure (a gate closed mid-feed). */
    fun recordMockFeedFailure(kind: String) {
        auditMockFeedStatsJson = encodeMockFeedStats(
            recordMockFeedFailure(
                mockFeedStats(), kind, System.currentTimeMillis()
            )
        )
    }

    // ---- GPS request records (v1.0.35, Shizuku UserService + AppOps sample) ----
    // Records start with this version: nothing is
    // backfilled, and an empty list means "no records
    // yet", not "no app ever used location".

    var auditGpsRequestsJson: String
        get() = prefs.getString("audit_gps_requests_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("audit_gps_requests_json", value).apply()

    fun gpsRequestRecords(): List<GpsRequestRecord> =
        decodeGpsRequestRecords(auditGpsRequestsJson)

    /** Last sampled AppOps time per package, for merge dedupe. */
    var auditGpsSampledJson: String
        get() = prefs.getString("audit_gps_sampled_json", "{}") ?: "{}"
        set(value) = prefs.edit().putString("audit_gps_sampled_json", value).apply()

    fun gpsLastSampled(): Map<String, Long> {
        return try {
            val o = JSONObject(auditGpsSampledJson)
            val out = HashMap<String, Long>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optLong(k, 0L)
                if (v > 0L) out[k] = v
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /** Merge one AppOps sample into the stored GPS records. */
    fun recordGpsSample(entries: List<AppOpsEntry>, labelOf: (String) -> String?) {
        val now = System.currentTimeMillis()
        val merge = mergeGpsSample(
            records = gpsRequestRecords(),
            entries = entries,
            labelOf = labelOf,
            windows = mockWindows(),
            mockingNow = MockService.isRunning,
            lastFeedAtMillis = mockFeedStats().lastFeedAtMillis,
            nowMillis = now,
            lastSampled = gpsLastSampled()
        )
        auditGpsRequestsJson = encodeGpsRequestRecords(merge.records)
        auditGpsSampledJson = JSONObject().apply {
            for ((k, v) in merge.lastSampled) put(k, v)
        }.toString()
    }

    /** Mock windows, for deciding mock vs real on each GPS record. */
    var auditMockWindowsJson: String
        get() = prefs.getString("audit_mock_windows_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("audit_mock_windows_json", value).apply()

    fun mockWindows(): List<MockWindow> =
        decodeMockWindows(auditMockWindowsJson)

    /** Open a mock window (closes any still-open one first). */
    fun openMockWindow() {
        val now = System.currentTimeMillis()
        auditMockWindowsJson = encodeMockWindows(
            openMockWindow(
                mockWindows(), now, mockFeedStats().lastFeedAtMillis
            )
        )
    }

    /** Close any still-open mock window. Idempotent. */
    fun closeMockWindow() {
        auditMockWindowsJson = encodeMockWindows(
            closeMockWindow(mockWindows(), System.currentTimeMillis())
        )
    }

    /** The hand-drawn custom region, as a JSON point array. */
    var offlineCustomRegionJson: String?
        get() = prefs.getString("offline_custom_region_json", null)
        set(value) = prefs.edit().putString("offline_custom_region_json", value).apply()

    fun offlineCustomRegion(): List<LocationPoint> =
        offlineCustomRegionJson?.let {
            decodePointsArray(
                try {
                    org.json.JSONArray(it)
                } catch (_: Exception) {
                    null
                }
            )
        } ?: emptyList()

    fun saveOfflineCustomRegion(points: List<LocationPoint>?) {
        offlineCustomRegionJson = points?.let {
            org.json.JSONArray().apply {
                it.forEach { point ->
                    put(org.json.JSONObject().apply {
                        put("lat", point.latitude)
                        put("lon", point.longitude)
                    })
                }
            }.toString()
        }
    }

    // ---- App protection (v1.0.8 F9) ----
    // The PIN itself is never stored — only its salted
    // SHA-256 (see ProtectionLogic.kt).

    /** Salted SHA-256 of the PIN. Empty = no PIN set. */
    var pinHash: String
        get() = prefs.getString("pin_hash", "") ?: ""
        set(value) = prefs.edit().putString("pin_hash", value).apply()

    var pinSalt: String
        get() = prefs.getString("pin_salt", "") ?: ""
        set(value) = prefs.edit().putString("pin_salt", value).apply()

    /**
     * Write a new PIN's salt + hash in one edit (v1.0.49
     * F2): two separate applies left a window where a new
     * salt sat next to the old hash, and then no PIN at
     * all would verify. One apply lands together or not
     * at all.
     */
    fun setPin(salt: String, hash: String) {
        prefs.edit().putString("pin_salt", salt).putString("pin_hash", hash).apply()
    }

    /**
     * Clear the PIN and switch the lock off in one edit
     * (v1.0.49 F2): clearing the hash first and the
     * switch second left "lock on, no hash", which no PIN
     * can open.
     */
    fun clearPin() {
        prefs.edit().putString("pin_hash", "").putString("pin_salt", "")
            .putBoolean("lock_enabled", false).putBoolean("biometric_enabled", false).apply()
    }

    /** The lock is on at all (a PIN is set and enabled). */
    var lockEnabled: Boolean
        get() = prefs.getBoolean("lock_enabled", false)
        set(value) = prefs.edit().putBoolean("lock_enabled", value).apply()

    var biometricEnabled: Boolean
        get() = prefs.getBoolean("biometric_enabled", false)
        set(value) = prefs.edit().putBoolean("biometric_enabled", value).apply()

    /** Seconds in the background before auto-lock (0 = at once). Default 60. */
    var autoLockSeconds: Int
        get() = prefs.getInt("auto_lock_seconds", 60)
        set(value) = prefs.edit().putInt("auto_lock_seconds", value).apply()

    /** FLAG_SECURE: screenshots and recordings of this app go black. */
    var blockScreenshots: Boolean
        get() = prefs.getBoolean("block_screenshots", false)
        set(value) = prefs.edit().putBoolean("block_screenshots", value).apply()

    /** Watch MediaStore for screenshots / saved recordings. On by default. */
    var screenWatchEnabled: Boolean
        get() = prefs.getBoolean("screen_watch_enabled", true)
        set(value) = prefs.edit().putBoolean("screen_watch_enabled", value).apply()

    var lockoutUntilMillis: Long
        get() = prefs.getLong("lockout_until_millis", 0L)
        set(value) = prefs.edit().putLong("lockout_until_millis", value).apply()

    var failedAttempts: Int
        get() = prefs.getInt("failed_attempts", 0)
        set(value) = prefs.edit().putInt("failed_attempts", value).apply()

    /** When the app last went to the background, epoch millis. 0 = unknown. */
    var lastBackgroundMillis: Long
        get() = prefs.getLong("last_background_millis", 0L)
        set(value) = prefs.edit().putLong("last_background_millis", value).apply()
}
