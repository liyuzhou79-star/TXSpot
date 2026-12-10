package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Data export and import (v1.0.4). One zip file:
 * `txspot-backup.json` with everything (favorites, history,
 * routes, templates, walk configs, timers, drafts, settings,
 * last point and zoom) plus an optional `tiles/` copy of
 * the map cache. Everything here is pure JVM — no Android
 * classes — so it compiles and unit-tests locally. The
 * Settings screen owns the document pickers and the cache
 * directory; this file only builds, parses and merges.
 */

data class BackupSettings(
    val language: String = "system", // == Prefs.LANGUAGE_SYSTEM
    val tileLayer: String = "osm", // == Prefs.LAYER_OSM
    val intervalSeconds: Int = 10,
    val hapticsEnabled: Boolean = true,
    val disguise: DisguiseSettings = DisguiseSettings(),
    val defaultAutoStopMinutes: Int = 0,
    val autoResumeOnBoot: Boolean = true
)

data class BackupData(
    val favorites: List<SavedPlace> = emptyList(),
    val history: List<SavedPlace> = emptyList(),
    val routes: List<SavedRoute> = emptyList(),
    val templates: List<MarksTemplate> = emptyList(),
    val walkConfigs: List<WalkConfig> = emptyList(),
    val timers: List<MockTimer> = emptyList(),
    val draftRoute: List<LocationPoint> = emptyList(),
    val draftRouteSpeedMps: Double = SPEED_WALK_MPS,
    val draftRouteEndMode: String = END_STOP,
    val draftMarks: List<LocationPoint> = emptyList(),
    val settings: BackupSettings = BackupSettings(),
    val lastPoint: LocationPoint? = null,
    val lastZoom: Double = 12.0, // == Prefs.DEFAULT_ZOOM
    /**
     * Offline map packages (v1.0.63 F1): which packs are
     * downloaded, at what level / layers / region. The
     * tiles travel in the zip under `tiles/` when the
     * export includes the cache — without these rows the
     * import swaps the whole tile tree while the rows
     * still describe the old tree, in both directions
     * (rows claim packs whose tiles are gone; imported
     * tiles sit there with no row claiming them). Empty
     * for backups written before v1.0.63.
     */
    val offlineStates: List<OfflinePackageState> = emptyList(),
    /**
     * The hand-drawn custom offline region (v1.0.70 F1):
     * the live region in Prefs, not the per-package
     * snapshot in [offlineStates]. The offline page only
     * renders the custom package row while the live
     * region has 3+ points, so a backup without it
     * imports the tiles and the row but hides the row —
     * the pack can neither be seen nor deleted. Empty
     * for backups written before v1.0.70.
     */
    val offlineCustomRegion: List<LocationPoint> = emptyList(),
    val exportedAt: Long = 0L
)

/** One same-name item the import has to ask about. */
data class BackupConflict(
    val kind: String, // "favorite" | "route" | "template" | "walkConfig" | "timer"
    val name: String
)

/** Encode one import conflict list for saved state (v1.0.37 F1). */
fun encodeBackupConflicts(conflicts: List<BackupConflict>): String {
    val arr = JSONArray()
    conflicts.forEach { conflict ->
        arr.put(
            JSONObject().apply {
                put("kind", conflict.kind)
                put("name", conflict.name)
            }
        )
    }
    return arr.toString()
}

/** Decode; a broken row is skipped, a broken list is empty. */
fun decodeBackupConflicts(json: String): List<BackupConflict> =
    runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val kind = obj.optString("kind")
            val name = obj.optString("name")
            if (kind.isEmpty() || name.isEmpty()) null else BackupConflict(kind, name)
        }
    }.getOrDefault(emptyList())

/** How many items of each kind the import actually applied. */
data class BackupImportCounts(
    val favorites: Int = 0,
    val history: Int = 0,
    val routes: Int = 0,
    val templates: Int = 0,
    val walkConfigs: Int = 0,
    val timers: Int = 0
)

const val BACKUP_FORMAT = "txspot-backup"
const val BACKUP_VERSION = 1
const val BACKUP_JSON_NAME = "txspot-backup.json"
const val BACKUP_TILES_PREFIX = "tiles/"

fun buildBackupJson(data: BackupData): String {
    val settings = JSONObject().apply {
        put("language", data.settings.language)
        put("tileLayer", data.settings.tileLayer)
        put("intervalSeconds", data.settings.intervalSeconds)
        put("hapticsEnabled", data.settings.hapticsEnabled)
        put("disguise", data.settings.disguise.toJson())
        put("defaultAutoStopMinutes", data.settings.defaultAutoStopMinutes)
        put("autoResumeOnBoot", data.settings.autoResumeOnBoot)
    }
    return JSONObject().apply {
        put("format", BACKUP_FORMAT)
        put("version", BACKUP_VERSION)
        put("exportedAt", data.exportedAt)
        put("favorites", JSONArray(encodeSavedPlaces(data.favorites)))
        put("history", JSONArray(encodeSavedPlaces(data.history)))
        put("routes", JSONArray(encodeSavedRoutes(data.routes)))
        put("templates", JSONArray(encodeMarksTemplates(data.templates)))
        put("walkConfigs", JSONArray(encodeWalkConfigs(data.walkConfigs)))
        put("timers", JSONArray(encodeMockTimers(data.timers)))
        put("draftRoute", JSONArray(encodeStops(data.draftRoute)))
        put("draftRouteSpeedMps", data.draftRouteSpeedMps)
        put("draftRouteEndMode", data.draftRouteEndMode)
        put("draftMarks", JSONArray(encodeStops(data.draftMarks)))
        put("settings", settings)
        put("offlineStates", JSONArray(encodeOfflineStates(data.offlineStates)))
        put("offlineCustomRegion", JSONArray(encodeStops(data.offlineCustomRegion)))
        data.lastPoint?.let {
            put("lastPoint", JSONObject().apply {
                put("lat", it.latitude)
                put("lon", it.longitude)
            })
        }
        put("lastZoom", data.lastZoom)
    }.toString()
}

/** Null when the file is not a TXSpot backup, or is broken. */
fun parseBackupJson(json: String): BackupData? {
    return try {
        val obj = JSONObject(json)
        if (obj.optString("format") != BACKUP_FORMAT) return null
        if (obj.optInt("version", -1) != BACKUP_VERSION) return null
        val settingsObj = obj.optJSONObject("settings")
        val settings = if (settingsObj == null) {
            BackupSettings()
        } else {
            BackupSettings(
                language = settingsObj.optString("language", "system"),
                tileLayer = settingsObj.optString("tileLayer", "osm"),
                intervalSeconds = settingsObj.optInt("intervalSeconds", 10),
                hapticsEnabled = settingsObj.optBoolean("hapticsEnabled", true),
                disguise = DisguiseSettings.fromJson(settingsObj.optJSONObject("disguise")),
                defaultAutoStopMinutes = settingsObj.optInt("defaultAutoStopMinutes", 0),
                autoResumeOnBoot = settingsObj.optBoolean("autoResumeOnBoot", true)
            )
        }
        val lastPointObj = obj.optJSONObject("lastPoint")
        val lastPoint = if (lastPointObj == null) {
            null
        } else {
            val point = LocationPoint(
                lastPointObj.optDouble("lat"),
                lastPointObj.optDouble("lon")
            )
            if (isValidPoint(point)) point else null
        }
        BackupData(
            favorites = decodeSavedPlaces(obj.optJSONArray("favorites")?.toString() ?: "[]"),
            history = decodeSavedPlaces(obj.optJSONArray("history")?.toString() ?: "[]"),
            routes = decodeSavedRoutes(obj.optJSONArray("routes")?.toString() ?: "[]"),
            templates = decodeMarksTemplates(obj.optJSONArray("templates")?.toString() ?: "[]"),
            walkConfigs = decodeWalkConfigs(obj.optJSONArray("walkConfigs")?.toString() ?: "[]"),
            timers = decodeMockTimers(obj.optJSONArray("timers")?.toString() ?: "[]"),
            draftRoute = decodeStopsArray(obj.optJSONArray("draftRoute")),
            draftRouteSpeedMps = obj.optDouble("draftRouteSpeedMps", SPEED_WALK_MPS)
                .takeIf { isValidSpeedMps(it) } ?: SPEED_WALK_MPS,
            draftRouteEndMode = obj.optString("draftRouteEndMode")
                .takeIf { isValidEndMode(it) } ?: END_STOP,
            draftMarks = decodeStopsArray(obj.optJSONArray("draftMarks")),
            settings = settings,
            lastPoint = lastPoint,
            lastZoom = obj.optDouble("lastZoom", 12.0)
                .takeIf { it in 2.0..19.0 } ?: 12.0,
            // Backups written before v1.0.63 have no key:
            // the rows are empty, never a crash — and an
            // import that swaps tiles in writes exactly
            // these rows, so an old backup clears the rows
            // instead of leaving them lying (v1.0.63 F1).
            offlineStates = decodeOfflineStates(
                obj.optJSONArray("offlineStates")?.toString() ?: "[]"
            ),
            // Backups written before v1.0.70 have no key:
            // the region is empty, never a crash.
            offlineCustomRegion = decodeStopsArray(
                obj.optJSONArray("offlineCustomRegion")
            ),
            exportedAt = obj.optLong("exportedAt", 0L)
        )
    } catch (_: Exception) {
        null
    }
}

/** Same name inside the same kind counts as a conflict. History never conflicts. */
fun findConflicts(existing: BackupData, incoming: BackupData): List<BackupConflict> {
    val out = ArrayList<BackupConflict>()
    fun check(kind: String, existingNames: List<String>, incomingNames: List<String>) {
        val existingSet = existingNames.filter { it.isNotBlank() }.toSet()
        incomingNames.filter { it.isNotBlank() }.distinct()
            .filter { it in existingSet }
            .forEach { out.add(BackupConflict(kind, it)) }
    }
    check("favorite", existing.favorites.map { it.name }, incoming.favorites.map { it.name })
    check("route", existing.routes.map { it.name }, incoming.routes.map { it.name })
    check("template", existing.templates.map { it.name }, incoming.templates.map { it.name })
    check("walkConfig", existing.walkConfigs.map { it.name }, incoming.walkConfigs.map { it.name })
    check("timer", existing.timers.map { it.name }, incoming.timers.map { it.name })
    return out
}

private fun <T> mergeNamed(
    existing: List<T>,
    incoming: List<T>,
    nameOf: (T) -> String,
    cap: Int,
    overwrite: Boolean,
    onApplied: () -> Unit
): List<T> {
    var out = existing.toMutableList()
    for (item in incoming) {
        val name = nameOf(item)
        val index = if (name.isBlank()) -1 else out.indexOfFirst { nameOf(it) == name }
        if (index >= 0) {
            if (overwrite) {
                out[index] = item
                onApplied()
            }
        } else if (out.size < cap) {
            out.add(item)
            onApplied()
        }
    }
    return out
}

/**
 * Merge walk configs (v1.0.99 F1). Same walk under a
 * different name is still the same walk: the in-app save
 * guard (v1.0.48 F2) allows at most one config per kind +
 * points, and the start paths match by kind + points
 * (v1.0.88 F1 / v1.0.92 F1) — a second row with the same
 * points would be marked "used" and named as the first
 * one. So match by kind + points first, then fall back to
 * the name rule the other tables use: same name, different
 * points replaces on overwrite and is skipped on keep.
 * A brand-new walk appends while there is room.
 */
fun mergeWalkConfigs(
    existing: List<WalkConfig>,
    incoming: List<WalkConfig>,
    overwrite: Boolean,
    onApplied: () -> Unit
): List<WalkConfig> {
    var out = existing.toMutableList()
    for (item in incoming) {
        val pointsIndex = out.indexOfFirst {
            it.kind == item.kind && sameWalkPoints(it.points, item.points)
        }
        if (pointsIndex >= 0) {
            if (overwrite) {
                out[pointsIndex] = item
                onApplied()
            }
            continue
        }
        val nameIndex = if (item.name.isBlank()) -1
        else out.indexOfFirst { it.name == item.name }
        if (nameIndex >= 0) {
            if (overwrite) {
                out[nameIndex] = item
                onApplied()
            }
        } else if (out.size < MAX_WALK_CONFIGS) {
            out.add(item)
            onApplied()
        }
    }
    return out
}

/**
 * Merge an imported backup into the current data. Same-name
 * items are replaced when [overwrite] is true, kept when
 * false. History merges by place (a place already in
 * history is never duplicated). Settings, drafts, last
 * point and zoom always come from the import.
 */
fun mergeBackup(
    existing: BackupData,
    incoming: BackupData,
    overwrite: Boolean
): Pair<BackupData, BackupImportCounts> {
    var favoritesApplied = 0
    var historyApplied = 0
    var routesApplied = 0
    var templatesApplied = 0
    var walkConfigsApplied = 0
    var timersApplied = 0

    // Favorites: same place is already there, even under a
    // different name — never duplicate a place. When the
    // user picked overwrite, the imported row wins and
    // replaces the old one (v1.0.48 F3: the renamed import
    // used to be silently dropped here); when they picked
    // keep, the existing row stays untouched.
    var favorites = existing.favorites.toMutableList()
    for (item in incoming.favorites) {
        val placeIndex = favorites.indexOfFirst { samePlace(it.point, item.point) }
        if (placeIndex >= 0) {
            if (overwrite) {
                favorites[placeIndex] = item
                favoritesApplied++
            }
            continue
        }
        val index = if (item.name.isBlank()) -1
        else favorites.indexOfFirst { it.name == item.name }
        if (index >= 0) {
            if (overwrite) {
                favorites[index] = item
                favoritesApplied++
            }
        } else if (favorites.size < MAX_FAVORITES) {
            favorites.add(item)
            favoritesApplied++
        }
    }

    var history = existing.history.toMutableList()
    val addedHistory = ArrayList<SavedPlace>()
    for (item in incoming.history) {
        if (history.any { samePlace(it.point, item.point) }) continue
        history.add(item)
        addedHistory.add(item)
    }
    history = history.sortedWith(
        compareByDescending<SavedPlace> { it.lastUsedAt ?: it.createdAt }
    ).take(MAX_HISTORY).toMutableList()
    // v1.1.20 F1: only incoming rows that survived the
    // 20-row cap count as imported — the loop above used
    // to count every add, but the cap drops the oldest
    // incoming rows, and the "已导入 N 项" toast must not
    // claim rows that never landed.
    historyApplied = addedHistory.count { added ->
        history.any { samePlace(it.point, added.point) }
    }

    val routes = mergeNamed(
        existing.routes, incoming.routes, { it.name }, MAX_SAVED_ROUTES, overwrite
    ) { routesApplied++ }
    val templates = mergeNamed(
        existing.templates, incoming.templates, { it.name }, MAX_TEMPLATES, overwrite
    ) { templatesApplied++ }
    val walkConfigs = mergeWalkConfigs(
        existing.walkConfigs, incoming.walkConfigs, overwrite
    ) { walkConfigsApplied++ }
    val timers = mergeNamed(
        existing.timers, incoming.timers, { it.name }, MAX_TIMERS, overwrite
    ) { timersApplied++ }

    val merged = existing.copy(
        favorites = favorites,
        history = history,
        routes = routes,
        templates = templates,
        walkConfigs = walkConfigs,
        timers = timers,
        draftRoute = incoming.draftRoute,
        draftRouteSpeedMps = incoming.draftRouteSpeedMps,
        draftRouteEndMode = incoming.draftRouteEndMode,
        draftMarks = incoming.draftMarks,
        settings = incoming.settings,
        // Offline rows follow the tiles, not the overwrite
        // choice (v1.0.63 F1): the zip's tiles are what
        // lands in the cache, so its rows are the truth
        // about the cache after the swap — even when the
        // incoming rows are empty (an old backup), and
        // even when the user picked "keep" for named
        // items. The write itself is gated on the swap
        // landing (see applyPendingTiles): no tiles in the
        // zip, no change to the local rows.
        offlineStates = incoming.offlineStates,
        // The live custom region (v1.0.70 F1): incoming
        // wins when it has one, but an empty incoming
        // region — an old backup, or a phone that never
        // drew one — must not wipe the region already on
        // this phone, the same "incoming ?: existing"
        // shape as lastPoint below. Unlike the rows
        // above, the region has no tiles on disk to
        // match, so keeping the local one loses nothing.
        offlineCustomRegion = incoming.offlineCustomRegion.ifEmpty {
            existing.offlineCustomRegion
        },
        lastPoint = incoming.lastPoint ?: existing.lastPoint,
        lastZoom = incoming.lastZoom
    )
    return merged to BackupImportCounts(
        favorites = favoritesApplied,
        history = historyApplied,
        routes = routesApplied,
        templates = templatesApplied,
        walkConfigs = walkConfigsApplied,
        timers = timersApplied
    )
}

/** "123 B", "12 KB", "3.4 MB" — the size shown before exporting. */
fun formatBackupSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    if (bytes < 1024L * 1024L) return "${bytes / 1024L} KB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(java.util.Locale.US, "%.1f MB", mb)
}

/** "TXSpot-backup-20261204-1830.zip". */
fun backupFileName(nowMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    return String.format(
        java.util.Locale.US,
        "TXSpot-backup-%04d%02d%02d-%02d%02d.zip",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE)
    )
}

/**
 * Write the backup zip: the JSON, plus the whole cache
 * directory under `tiles/` when [cacheDir] is given.
 * Caller owns closing [out].
 */
fun writeBackupZip(out: OutputStream, json: String, cacheDir: File?) {
    ZipOutputStream(out).use { zip ->
        zip.putNextEntry(ZipEntry(BACKUP_JSON_NAME))
        zip.write(json.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        if (cacheDir != null && cacheDir.isDirectory) {
            cacheDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val relative = file.relativeTo(cacheDir).path.replace(File.separatorChar, '/')
                zip.putNextEntry(ZipEntry(BACKUP_TILES_PREFIX + relative))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}

/**
 * Read a backup zip. Returns the JSON text, or null when
 * the zip has no backup JSON. Tiles are extracted into
 * [tilesTargetDir] when given (its contents are cleared
 * first); when null, tile entries are skipped.
 */
fun readBackupZip(input: InputStream, tilesTargetDir: File?): String? {
    var json: String? = null
    ZipInputStream(input).use { zip ->
        if (tilesTargetDir != null) {
            tilesTargetDir.deleteRecursively()
            tilesTargetDir.mkdirs()
        }
        var entry = zip.nextEntry
        while (entry != null) {
            val name = entry.name
            when {
                name == BACKUP_JSON_NAME -> {
                    json = zip.readBytes().toString(Charsets.UTF_8)
                }
                name.startsWith(BACKUP_TILES_PREFIX) && tilesTargetDir != null -> {
                    val relative = name.removePrefix(BACKUP_TILES_PREFIX)
                    if (relative.isNotEmpty() && !name.endsWith("/")) {
                        val target = File(tilesTargetDir, relative)
                        // A zip entry must never escape the target dir.
                        // The trailing separator matters (v1.0.15
                        // F4): without it, a sibling dir whose name
                        // merely starts with the target dir's name
                        // passes the check.
                        if (target.canonicalPath.startsWith(
                                tilesTargetDir.canonicalPath + File.separator
                            )
                        ) {
                            target.parentFile?.mkdirs()
                            target.outputStream().use { out -> zip.copyTo(out) }
                        }
                    }
                }
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }
    return json
}
