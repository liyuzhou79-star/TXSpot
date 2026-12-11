package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * One saved walk configuration, shown in the favorites
 * screen's "route" tab. Two kinds share this shape: a
 * route walk ("route", a list of stops walked in order)
 * and a marks walk ("marks", a list of marks fed with the
 * disguise settings). This one list replaces the separate
 * saved-route and template lists (v1.0.4): the route page
 * and the marks page both save here, and the favorites
 * page is the only place to browse, start, load or delete
 * them.
 */
data class WalkConfig(
    val id: String,
    val name: String,
    val kind: String, // KIND_ROUTE | KIND_MARKS
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings,
    val createdAt: Long,
    val lastUsedAt: Long?,
    /** Pinned configs sort to the front (v1.0.9 F13). */
    val pinned: Boolean = false,
    /** When it was pinned; pinned rows sort by this, oldest pin first. */
    val pinnedAtMillis: Long = 0L
)

const val KIND_ROUTE = "route"
const val KIND_MARKS = "marks"
const val MAX_WALK_CONFIGS = 20

/**
 * Which mode the merged dynamic-route page opens in
 * (v1.1.38): the requested mode when it names a real
 * mode, otherwise the last-used mode when that names
 * one, otherwise the route mode. The home button asks
 * for the last-used mode by passing it in as the
 * request; a stale saved value can never strand the
 * page on a mode that does not exist.
 */
fun resolveDynamicMode(requested: String, lastMode: String): String =
    when {
        requested == KIND_ROUTE || requested == KIND_MARKS -> requested
        lastMode == KIND_ROUTE || lastMode == KIND_MARKS -> lastMode
        else -> KIND_ROUTE
    }

/**
 * The stored last-used dynamic-route mode, cleaned up
 * (v1.1.44 F4): only a real mode survives — a stale or
 * hand-edited value falls back to the route mode instead
 * of stranding the page on a mode that does not exist.
 */
fun sanitizeDynamicMode(stored: String?): String =
    if (stored == KIND_ROUTE || stored == KIND_MARKS) stored else KIND_ROUTE

/**
 * Which stops the home map draws (v1.1.44 F1). A walk in
 * progress shows its own stops; an edit mode shows the
 * draft being edited; an idle map shows nothing — a stale
 * draft used to stay drawn forever as numbered bubbles
 * that looked exactly like a live walk (a 28-mark draft
 * in Los Angeles showed as a "28" badge while the feed
 * was in Singapore). The draft itself is untouched in
 * Prefs; it comes back the moment its edit mode opens.
 */
fun selectShownStops(
    marksWalking: Boolean,
    routeWalking: Boolean,
    routeEditMode: Boolean,
    marksEditMode: Boolean,
    marksWalkStops: List<LocationPoint>,
    routeWalkStops: List<LocationPoint>,
    draftStops: List<LocationPoint>,
    draftMarks: List<LocationPoint>
): List<LocationPoint> = when {
    marksWalking -> marksWalkStops
    routeWalking -> routeWalkStops
    routeEditMode -> draftStops
    marksEditMode -> draftMarks
    else -> emptyList()
}

/**
 * How far the camera may sit from the pin before the
 * follow tick pulls it back (v1.1.45 L2). A single-point
 * feed never moves the pin, so the tick normally has
 * nothing to do — but a drag inside the 2 s programmatic
 * window (v1.1.14 F1) leaves the lock lit with the camera
 * off the pin. Below this distance the camera is "on the
 * pin" and the tick leaves it alone, so a deliberate drag
 * after the window still unlocks instead of fighting the
 * finger.
 */
const val FOLLOW_RECENTER_THRESHOLD_METERS = 25.0

/** Pure: does the follow tick need to pull the camera back onto the pin? */
fun shouldRecenterForFollow(center: LocationPoint, pin: LocationPoint): Boolean =
    haversineMeters(center, pin) > FOLLOW_RECENTER_THRESHOLD_METERS

/**
 * Pure: which draft-hint rows the idle home sheet shows
 * (v1.1.45 L4). One row per non-empty draft, route first
 * then marks — the same order as the dynamic-route page's
 * mode switch. Empty when there is nothing to remind the
 * user about.
 */
fun visibleDraftHints(marksCount: Int, routeCount: Int): List<String> =
    buildList {
        if (routeCount > 0) add(KIND_ROUTE)
        if (marksCount > 0) add(KIND_MARKS)
    }

fun newWalkConfig(
    name: String,
    kind: String,
    points: List<LocationPoint>,
    disguise: DisguiseSettings,
    now: Long
): WalkConfig = WalkConfig(
    UUID.randomUUID().toString(), name, kind, points, disguise, now, null
)

/**
 * The disguise settings a saved route walks with. A route
 * has no jitter, no dwell and no corner arc: it walks the
 * line smoothly at the draft speed, and does whatever the
 * draft end mode says at the last stop.
 */
fun routeDisguise(speedMps: Double, endMode: String): DisguiseSettings =
    DisguiseSettings(
        moveMode = MOVE_SMOOTH,
        jitterEnabled = false,
        jitterLevel = JITTER_SMALL,
        dwellSeconds = 0,
        speedMps = speedMps,
        speedJitterEnabled = false,
        endMode = endMode,
        cornerArc = false
    )

/** Two walks are "the same walk" when the points match in order. */
fun sameWalkPoints(a: List<LocationPoint>, b: List<LocationPoint>): Boolean {
    if (a.size != b.size) return false
    return a.zip(b).all { (p, q) -> samePlace(p, q) }
}

fun walkConfigToJson(config: WalkConfig): JSONObject =
    JSONObject().apply {
        put("id", config.id)
        put("name", config.name)
        put("kind", config.kind)
        put("points", JSONArray().apply {
            config.points.forEach { point ->
                put(JSONObject().apply {
                    put("lat", point.latitude)
                    put("lon", point.longitude)
                })
            }
        })
        put("disguise", config.disguise.toJson())
        put("createdAt", config.createdAt)
        if (config.lastUsedAt != null) put("lastUsedAt", config.lastUsedAt)
        if (config.pinned) {
            put("pinned", true)
            put("pinnedAt", config.pinnedAtMillis)
        }
    }

/** A bad row is skipped, never allowed to crash the whole list. */
fun walkConfigFromJson(obj: JSONObject): WalkConfig? {
    return try {
        val kind = obj.optString("kind")
        if (kind != KIND_ROUTE && kind != KIND_MARKS) return null
        val points = decodeStopsArray(obj.optJSONArray("points"))
        if (points.isEmpty()) return null
        WalkConfig(
            id = obj.optString("id").ifEmpty { UUID.randomUUID().toString() },
            name = obj.optString("name"),
            kind = kind,
            points = points,
            disguise = DisguiseSettings.fromJson(obj.optJSONObject("disguise")),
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

fun encodeWalkConfigs(configs: List<WalkConfig>): String {
    val array = JSONArray()
    configs.forEach { array.put(walkConfigToJson(it)) }
    return array.toString()
}

/** Damaged JSON decodes to an empty list, not a crash. */
fun decodeWalkConfigs(json: String): List<WalkConfig> {
    return try {
        val array = JSONArray(json)
        val out = ArrayList<WalkConfig>()
        for (i in 0 until array.length()) {
            // v1.0.48 F4: a non-object row used to throw here
            // and wipe the whole list; skip it instead.
            val obj = array.optJSONObject(i) ?: continue
            walkConfigFromJson(obj)?.let { out.add(it) }
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Add a config. Returns null when the list is already full,
 * so the caller can say so instead of silently dropping it.
 */
fun addWalkConfig(configs: List<WalkConfig>, config: WalkConfig): List<WalkConfig>? {
    if (configs.size >= MAX_WALK_CONFIGS) return null
    return configs + config
}

fun removeWalkConfig(configs: List<WalkConfig>, id: String): List<WalkConfig> =
    configs.filterNot { it.id == id }

fun renameWalkConfig(
    configs: List<WalkConfig>,
    id: String,
    newName: String
): List<WalkConfig> =
    configs.map { if (it.id == id) it.copy(name = newName) else it }

fun replaceWalkConfig(configs: List<WalkConfig>, config: WalkConfig): List<WalkConfig> =
    configs.map { if (it.id == config.id) config else it }

fun markWalkConfigUsed(configs: List<WalkConfig>, id: String, now: Long): List<WalkConfig> =
    configs.map { if (it.id == id) it.copy(lastUsedAt = now) else it }

/**
 * Mark the config for a walk started from its own page
 * (v1.0.88 F1): loading a saved walk from favorites drops
 * the config id on purpose — a load alone must not mark
 * it used — but the route / marks page's start then has
 * no id to mark with, so the config's "last used" never
 * moved even though the walk really ran (v1.0.60 F1 only
 * covered the direct "start" path). Match by kind +
 * points: the save guard (v1.0.48 F2) allows at most one
 * config per kind + points, so the match is unique; a
 * draft edited after loading matches nothing and marks
 * nothing. No match returns the list unchanged.
 */
fun markWalkConfigUsedForWalk(
    configs: List<WalkConfig>,
    kind: String,
    points: List<LocationPoint>,
    now: Long
): List<WalkConfig> {
    val match = configs.firstOrNull {
        it.kind == kind && sameWalkPoints(it.points, points)
    } ?: return configs
    return markWalkConfigUsed(configs, match.id, now)
}

/**
 * The saved name of the walk a page draft matches
 * (v1.0.92 F1): loading a saved walk from favorites
 * drops its name at load time — the draft is just
 * points — so starting it from its own page recorded
 * history and showed the notification under the first
 * stop's coordinates instead of the saved name, while
 * starting it straight from favorites used the name.
 * Same unique key as markWalkConfigUsedForWalk
 * (v1.0.88 F1): the save guard allows at most one
 * config per kind + points, so the match is unique;
 * a draft edited after loading matches nothing and
 * keeps the coordinate name. Null when nothing
 * matches.
 */
fun walkConfigNameForWalk(
    configs: List<WalkConfig>,
    kind: String,
    points: List<LocationPoint>
): String? =
    configs.firstOrNull {
        it.kind == kind && sameWalkPoints(it.points, points)
    }?.name

/**
 * Pin or unpin one walk config (v1.0.9 F13). Unpinning
 * clears the pin time, so the row falls back to its
 * original spot in the list.
 */
fun setWalkConfigPinned(
    configs: List<WalkConfig>,
    id: String,
    pinned: Boolean,
    now: Long
): List<WalkConfig> =
    configs.map {
        if (it.id == id) {
            if (pinned) it.copy(pinned = true, pinnedAtMillis = now)
            else it.copy(pinned = false, pinnedAtMillis = 0L)
        } else {
            it
        }
    }

/**
 * Pinned rows first, in pin order (earliest pin on
 * top); the rest keep their original order.
 */
fun sortWalkConfigsByPin(configs: List<WalkConfig>): List<WalkConfig> =
    configs.sortedWith(compareBy({ !it.pinned }, { it.pinnedAtMillis }))

/**
 * Whether the one-time migration may run (v1.0.69 F1).
 * The migration only makes sense on an empty table — before
 * v1.0.4 the table did not exist. A backup import can fill
 * the table while the flag is still false, and letting the
 * migration replace it then would wipe the imported configs,
 * so the table being non-empty vetoes the run no matter what
 * the flag says.
 */
fun shouldRunWalkConfigMigration(
    migrated: Boolean,
    existing: List<WalkConfig>
): Boolean = !migrated && existing.isEmpty()

/**
 * One-time migration (v1.0.4): copy the old templates and
 * saved routes into walk configs. Templates keep their
 * disguise; routes get a route disguise from the current
 * draft speed and end mode. Old lists are not deleted.
 */
fun migrateWalkConfigs(
    templates: List<MarksTemplate>,
    routes: List<SavedRoute>,
    draftSpeedMps: Double,
    draftEndMode: String,
    now: Long
): List<WalkConfig> {
    val out = ArrayList<WalkConfig>()
    templates.forEach { template ->
        out.add(
            WalkConfig(
                id = UUID.randomUUID().toString(),
                name = template.name,
                kind = KIND_MARKS,
                points = template.points,
                disguise = template.disguise,
                createdAt = template.createdAt,
                lastUsedAt = template.lastUsedAt
            )
        )
    }
    routes.forEach { route ->
        out.add(
            WalkConfig(
                id = UUID.randomUUID().toString(),
                name = route.name,
                kind = KIND_ROUTE,
                points = route.stops,
                disguise = routeDisguise(draftSpeedMps, draftEndMode),
                createdAt = route.createdAt,
                lastUsedAt = route.lastUsedAt
            )
        )
    }
    return out.take(MAX_WALK_CONFIGS)
}
