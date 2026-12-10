package com.txspot.android

import android.Manifest
import android.content.Context
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlin.math.ceil
import org.json.JSONObject

/** Everything needed to start one walk, handed to the permission callback. */
private data class RouteWalkRequest(
    val routeId: String,
    val name: String,
    val stops: List<LocationPoint>,
    val speedMps: Double,
    val endMode: String
)

/** Saver for the route walk waiting on the location
 * permission dialog (v1.0.27 F1): the request survives a
 * rotation while the system dialog is up, so granting it
 * still starts the walk instead of silently dropping the
 * tap. Value form (Saver<X?, String>), like the
 * TimerScreen editor Saver. A decoded list under two
 * stops is a damaged record: restore null. */
private val routeWalkRequestSaver = Saver<RouteWalkRequest?, String>(
    save = { pending ->
        pending?.let {
            JSONObject().apply {
                put("routeId", it.routeId)
                put("name", it.name)
                put("stops", encodeStops(it.stops))
                put("speedMps", it.speedMps)
                put("endMode", it.endMode)
            }.toString()
        }
    },
    restore = { json ->
        runCatching {
            val obj = JSONObject(json)
            val stops = decodeStops(obj.optString("stops"))
            if (stops.size < MIN_ROUTE_STOPS) return@runCatching null
            RouteWalkRequest(
                routeId = obj.optString("routeId"),
                name = obj.optString("name"),
                stops = stops,
                speedMps = obj.optDouble("speedMps", SPEED_WALK_MPS),
                endMode = obj.optString("endMode")
                    .takeIf { isValidEndMode(it) } ?: END_STOP
            )
        }.getOrNull()
    }
)

/** "1.2 km" / "350 m", bilingual. */
@Composable
fun formatDistance(meters: Double): String =
    if (meters >= 1000) {
        stringResource(
            R.string.distance_km,
            String.format(java.util.Locale.US, "%.1f", meters / 1000.0)
        )
    } else {
        stringResource(R.string.distance_m, meters.toInt())
    }

/** Whole minutes for a distance at a speed, rounded up. */
fun routeMinutes(lengthMeters: Double, speedMps: Double): Int {
    if (speedMps <= 0) return 0
    return ceil(lengthMeters / speedMps / 60.0).toInt().coerceAtLeast(1)
}

/**
 * The one shared clear-route path (v1.0.52): the same
 * shape as clearDraftMarks (v1.0.51). A running route walk
 * is stopped first — the walk feeds from its own snapshot,
 * so clearing the draft alone would leave it walking to
 * stops the user just deleted — and a leftover persisted
 * walk record (service killed mid-walk, waiting to resume)
 * is cleared too, or the next map entry would resume the
 * walk onto the deleted stops. Only a route walk is ever
 * stopped here: clearing the route draft never touches a
 * marks walk, which feeds from its own snapshot. Returns
 * how many stops were cleared, so the caller can say so
 * in its toast. Favorites, saved walk configs, marks and
 * history are untouched: they live in other tables.
 */
fun clearDraftRoute(context: Context): Int {
    val prefs = Prefs(context)
    val count = prefs.draftRoute().size
    if (MockService.isRouteWalking) MockService.stop(context)
    if (prefs.activeRouteWalk() != null) prefs.saveActiveRouteWalk(null)
    prefs.saveDraftRoute(emptyList())
    return count
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteScreen(
    onBack: () -> Unit,
    onEditOnMap: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var draftStops by remember { mutableStateOf(prefs.draftRoute()) }
    var speedMps by remember { mutableStateOf(prefs.draftSpeedMps) }
    var speedIndex by rememberSaveable {
        mutableIntStateOf(
            when (speedMps) {
                SPEED_WALK_MPS -> 0
                SPEED_BIKE_MPS -> 1
                SPEED_CAR_MPS -> 2
                else -> 3
            }
        )
    }
    var customSpeedText by rememberSaveable {
        mutableStateOf(if (speedIndex == 3) speedMps.toString() else "")
    }
    var customSpeedError by rememberSaveable { mutableStateOf(false) }
    var endMode by remember { mutableStateOf(prefs.draftEndMode) }
    // Saved walks live in the favorites route tab now; this
    // page only writes new ones there.
    var walkConfigs by remember { mutableStateOf(prefs.walkConfigs()) }
    var favorites by remember { mutableStateOf(prefs.favorites()) }
    var routeName by rememberSaveable {
        mutableStateOf(context.getString(R.string.route_default_name, walkConfigs.size + 1))
    }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    // Starting while any feed runs, waiting on the
    // GPS-may-pause confirm (v1.0.6 F3). Both survive a
    // rotation (v1.0.37 F1): the dialog used to vanish
    // mid-confirm.
    var showInterruptConfirm by rememberSaveable { mutableStateOf(false) }
    // The one-time battery-whitelist hint (v1.0.77 F4):
    // the map shows it on the first start, and this page
    // never did — a first start from here skipped it
    // for good. Same shape as MapScreen.
    var showBatteryGuide by rememberSaveable { mutableStateOf(false) }
    var mockSelected by remember { mutableStateOf(MockManager.isMockAppSelected(context)) }
    // Re-read the mock-app switch on every resume
    // (v1.0.23 F3): the old code only read it once in
    // LaunchedEffect(Unit), so changing the mock app in
    // developer options and coming back left this page
    // showing the stale state. Same shape as MapScreen
    // (v1.0.6 F2).
    val activity = context as? ComponentActivity
    DisposableEffect(activity) {
        val lifecycle = activity?.lifecycle ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mockSelected = MockManager.isMockAppSelected(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var pendingWalk by rememberSaveable(stateSaver = routeWalkRequestSaver) {
        mutableStateOf<RouteWalkRequest?>(null)
    }
    // Ticks once a second so the walking progress below stays fresh.
    var walkTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        mockSelected = MockManager.isMockAppSelected(context)
        // The tick only refreshes the walking progress
        // card, so it only fires while a walk is running —
        // or on the first tick after one stopped, so the
        // card goes away instead of lingering (v1.0.21
        // F2). Idle, the page does not recompose every
        // second for nothing.
        var wasWalking = false
        while (true) {
            delay(1000)
            val nowWalking = MockService.isRouteWalking || MockService.isMarksWalking
            if (nowWalking || wasWalking) walkTick++
            wasWalking = nowWalking
        }
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun toastText(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    /** Remember a point the user actually used, newest first (v1.0.77 F3): the same local fun as MapScreen's — the map's start paths all record the first stop to history, and this page's start never did. */
    fun recordUse(usedPoint: LocationPoint, name: String?) {
        val now = System.currentTimeMillis()
        val entry = newSavedPlace(
            name ?: formatPoint(usedPoint),
            usedPoint,
            now
        ).copy(lastUsedAt = now)
        prefs.saveHistory(recordHistory(prefs.history(), entry, now))
    }

    // The same lock as the stop rows (v1.0.52 F2): while
    // a walk runs, the draft's speed and end mode are not
    // what the walk is doing — it feeds from its start
    // snapshot — so changing them would silently do
    // nothing (v1.0.61 F1). True when the tap is locked.
    fun walkingLocked(): Boolean {
        if (MockService.isRouteWalking || MockService.isMarksWalking) {
            toast(R.string.walk_add_locked)
            return true
        }
        return false
    }

    fun persistDraft(stops: List<LocationPoint>) {
        draftStops = stops
        prefs.saveDraftRoute(stops)
    }

    fun currentSpeedMps(): Double {
        if (speedIndex != 3) return speedMps
        val custom = customSpeedText.toDoubleOrNull()
        return if (custom != null && isValidSpeedMps(custom)) custom else -1.0
    }

    // Declared before the launcher below: the callback calls
    // it, and a local fun cannot be seen from a val declared
    // before it.
    fun beginRouteWalk(request: RouteWalkRequest) {
        val now = System.currentTimeMillis()
        // The default auto-stop (v1.0.77 F3): same gap as
        // the marks page (F2) — the map's start paths
        // apply the setting's default length, this page
        // never did, so a walk started here ran until
        // stopped by hand. The service only drops an
        // already-past time, it never adds the default —
        // and the default is applied after the start
        // (v1.1.2 F1, same as the map's paths and the
        // timer receiver since v1.0.90): a start that
        // fails must not leave a fresh deadline behind.
        prefs.autoStopAtMillis = sanitizeAutoStopMillis(prefs.autoStopAtMillis, now)
        MockService.startRoute(
            context, request.routeId, request.name,
            request.stops, request.speedMps, request.endMode
        )
        // A deadline the previous feed got from the
        // default is replaced with a fresh one (v1.1.2
        // F1); only a deadline the user set by hand in
        // the home dialog survives a feed change.
        val (freshStopAt, freshFromDefault) = freshAutoStopAtMillis(
            prefs.autoStopAtMillis, prefs.autoStopFromDefault,
            prefs.defaultAutoStopMinutes, now
        )
        prefs.autoStopAtMillis = freshStopAt
        prefs.autoStopFromDefault = freshFromDefault
        // History (v1.0.77 F3): the map's start paths
        // record the first stop; this page never did.
        recordUse(request.stops.first(), request.name)
        // "Last used" (v1.0.88 F1): a walk loaded from
        // favorites carries no config id, so this page's
        // start never marked it — the row kept saying
        // "never used" after the walk really ran. Match
        // by kind + stops; an edited draft matches
        // nothing. The page does not show configs, so
        // only prefs is written, not the local list.
        prefs.saveWalkConfigs(
            markWalkConfigUsedForWalk(
                prefs.walkConfigs(), KIND_ROUTE, request.stops, now
            )
        )
        // First successful start: point at the battery
        // whitelist once (v1.0.77 F4), same as the map.
        if (!prefs.batteryGuideShown) {
            prefs.batteryGuideShown = true
            showBatteryGuide = true
        }
        toast(R.string.route_started)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val locationGranted =
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val pending = pendingWalk
        pendingWalk = null
        if (locationGranted && pending != null) {
            beginRouteWalk(pending)
        } else if (pending != null) {
            toast(R.string.location_permission_needed)
        }
    }

    fun startRouteWalk(request: RouteWalkRequest) {
        if (!mockSelected) {
            // Audit (v1.0.77 F5): the map's start paths
            // record a refused start; this page only
            // toasted, so the audit stats missed it.
            prefs.recordPermissionGateEvent(
                AUDIT_GATE_MOCK_MISSING, AUDIT_TRIGGER_START
            )
            toast(R.string.route_need_mock_app)
            onBack()
            return
        }
        if (!hasLocationPermission(context)) {
            pendingWalk = request
            permissionLauncher.launch(locationPermissions())
            return
        }
        beginRouteWalk(request)
    }

    fun startDraftWalk() {
        if (draftStops.size < MIN_ROUTE_STOPS) {
            toast(R.string.route_need_two_stops)
            return
        }
        val speed = currentSpeedMps()
        if (speed <= 0) {
            customSpeedError = true
            return
        }
        // A typed custom speed counts as the draft speed
        // once it is actually used (v1.0.66 F1): the preset
        // capsules write prefs at once, but the custom box
        // only fed currentSpeedMps — so a walk started at
        // 45 came back to the old preset next time the page
        // opened. Same shape as the marks page, which
        // writes the custom speed back on start / save.
        if (speedIndex == 3) {
            speedMps = speed
            prefs.draftSpeedMps = speed
        }
        startRouteWalk(
            RouteWalkRequest(
                routeId = "draft",
                // The name of the saved walk this draft
                // came from, when it still matches one
                // (v1.0.92 F1): loading from favorites
                // drops the name, so the history and the
                // notification used to show the first
                // stop's coordinates instead. An edited
                // draft matches nothing and keeps them.
                name = walkConfigNameForWalk(
                    prefs.walkConfigs(), KIND_ROUTE, draftStops
                ) ?: formatPoint(draftStops.first()),
                stops = draftStops,
                speedMps = speed,
                endMode = endMode
            )
        )
    }

    fun stopWalk() {
        MockService.stop(context)
        toast(R.string.route_stopped)
    }

    fun saveRoute() {
        val name = routeName.trim().take(20)
        if (name.isEmpty()) {
            toast(R.string.name_length_error)
            return
        }
        // Same rule as starting: a typed-but-invalid custom
        // speed is an error, not a silent fall back to the
        // old preset speed.
        val speed = currentSpeedMps()
        if (speed <= 0) {
            customSpeedError = true
            return
        }
        // Same write-back as starting (v1.0.66 F1): a
        // config saved at a custom speed must leave the
        // draft remembering it too, not the old preset.
        if (speedIndex == 3) {
            speedMps = speed
            prefs.draftSpeedMps = speed
        }
        val config = newWalkConfig(
            name, KIND_ROUTE, draftStops,
            routeDisguise(speed, endMode),
            System.currentTimeMillis()
        )
        // Same guard as the map's "save current walk":
        // re-saving the same draft must not duplicate it
        // in the favorites route tab (v1.0.48 F2).
        if (walkConfigs.any { it.kind == config.kind && sameWalkPoints(it.points, config.points) }) {
            toast(R.string.fav_walk_already)
            return
        }
        val updated = addWalkConfig(walkConfigs, config)
        if (updated == null) {
            toast(R.string.walk_config_full)
            return
        }
        walkConfigs = updated
        prefs.saveWalkConfigs(updated)
        routeName = context.getString(R.string.route_default_name, updated.size + 1)
        toast(R.string.route_saved)
    }

    // The walk in progress, read live from the service.
    @Suppress("UNUSED_VARIABLE")
    val tick = walkTick
    val walking = MockService.isRouteWalking
    val walkStops = MockService.routeStopsSnapshot
    val walkCovered = MockService.routeDistanceCovered
    val walkTotal = MockService.routeTotalLength

    BackHandler(onBack = onBack)

    SwipeBackPage(onBack = onBack) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.route)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // Walking progress, shown while a walk is running.
            if (walking && walkStops.size >= MIN_ROUTE_STOPS) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.route_walking, MockService.routeName ?: ""),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(
                                    R.string.route_status_short,
                                    routeStationNumber(
                                        walkStops, walkCovered,
                                        MockService.routeReversed
                                    ),
                                    walkStops.size,
                                    formatDistance(remainingMeters(walkStops, walkCovered)),
                                    routeMinutes(remainingMeters(walkStops, walkCovered), MockService.routeSpeedMps)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            LinearProgressIndicator(
                                progress = { routeProgressFraction(walkCovered, walkTotal) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            )
                            OutlinedButton(
                                onClick = ::stopWalk,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            ) {
                                Text(stringResource(R.string.stop))
                            }
                        }
                    }
                }
            }

            // Current route: the stops being edited.
            item {
                Text(
                    text = stringResource(R.string.route_stops),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.route_stops_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                OutlinedButton(
                    onClick = onEditOnMap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Icon(Icons.Filled.AddLocation, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.route_add_on_map))
                }
            }

            if (draftStops.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.Route,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.route_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        Text(
                            text = stringResource(R.string.route_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(draftStops, key = { index, _ -> index }) { index, stop ->
                    StopRow(
                        index = index,
                        point = stop,
                        name = favorites.firstOrNull { samePlace(it.point, stop) }?.name,
                        canMoveUp = index > 0,
                        canMoveDown = index < draftStops.size - 1,
                        // Reordering or deleting while a walk
                        // runs is locked (v1.0.52 F2): the walk
                        // feeds from its own snapshot, so
                        // editing the draft would only make the
                        // list lie about what is being walked.
                        // Same lock as "add from favorites"
                        // on this page and the marks page
                        // (v1.0.51): no confirm dialog here, so
                        // never stop the walk behind the user's
                        // back — just say stop it first.
                        onMoveUp = {
                            if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                toast(R.string.walk_add_locked)
                            } else {
                                persistDraft(moveRouteStop(draftStops, index, -1))
                            }
                        },
                        onMoveDown = {
                            if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                toast(R.string.walk_add_locked)
                            } else {
                                persistDraft(moveRouteStop(draftStops, index, 1))
                            }
                        },
                        onDelete = {
                            if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                toast(R.string.walk_add_locked)
                            } else {
                                persistDraft(removeRouteStop(draftStops, index))
                            }
                        }
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.route_summary,
                                draftStops.size,
                                formatDistance(routeLengthMeters(draftStops)),
                                routeMinutes(routeLengthMeters(draftStops), currentSpeedMps().takeIf { it > 0 } ?: speedMps)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text(stringResource(R.string.route_clear))
                        }
                    }
                }
            }

            // Add stops from favorites.
            item {
                Text(
                    text = stringResource(R.string.route_from_favorites),
                    style = MaterialTheme.typography.titleMedium
                )
                if (favorites.isEmpty()) {
                    Text(
                        text = stringResource(R.string.route_no_favorites),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            items(favorites, key = { it.id }) { place ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatPoint(place.point),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        if (MockService.isRouteWalking || MockService.isMarksWalking) {
                            toast(R.string.walk_add_locked)
                            return@IconButton
                        }
                        val updated = addRouteStop(draftStops, place.point)
                        if (updated == null) {
                            toast(R.string.route_full)
                        } else {
                            persistDraft(updated)
                        }
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.route_add_on_map))
                    }
                }
            }

            // Speed capsules.
            item {
                Text(
                    text = stringResource(R.string.route_speed),
                    style = MaterialTheme.typography.titleMedium
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.speed_walk) to (speedIndex == 0),
                        stringResource(R.string.speed_bike) to (speedIndex == 1)
                    ),
                    onSelect = { index ->
                        if (!walkingLocked()) {
                            speedIndex = index
                            speedMps = if (index == 0) SPEED_WALK_MPS else SPEED_BIKE_MPS
                            prefs.draftSpeedMps = speedMps
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.speed_car) to (speedIndex == 2),
                        stringResource(R.string.speed_custom) to (speedIndex == 3)
                    ),
                    onSelect = { index ->
                        if (!walkingLocked()) {
                            speedIndex = if (index == 0) 2 else 3
                            if (index == 0) {
                                speedMps = SPEED_CAR_MPS
                                prefs.draftSpeedMps = speedMps
                            }
                        }
                    }
                )
                if (speedIndex == 3) {
                    OutlinedTextField(
                        value = customSpeedText,
                        onValueChange = {
                            customSpeedText = it
                            customSpeedError = false
                        },
                        label = { Text(stringResource(R.string.speed_custom_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        // Same lock as the capsules above
                        // (v1.0.61 F1): no editing mid-walk.
                        enabled = !MockService.isRouteWalking && !MockService.isMarksWalking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                    if (customSpeedError) {
                        Text(
                            text = stringResource(R.string.speed_custom_invalid),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // What happens at the last stop.
            item {
                Text(
                    text = stringResource(R.string.route_end),
                    style = MaterialTheme.typography.titleMedium
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.route_end_stop) to (endMode == END_STOP),
                        stringResource(R.string.route_end_loop) to (endMode == END_LOOP),
                        stringResource(R.string.route_end_pingpong) to (endMode == END_PINGPONG)
                    ),
                    onSelect = { index ->
                        if (!walkingLocked()) {
                            endMode = when (index) {
                                1 -> END_LOOP
                                2 -> END_PINGPONG
                                else -> END_STOP
                            }
                            prefs.draftEndMode = endMode
                        }
                    }
                )
            }

            // Start walking. Starting while any feed runs
            // kills it silently; the favorites route tab asks
            // first, so this button asks too (v1.0.6 F3).
            item {
                Button(
                    onClick = {
                        if (MockService.isRunning) showInterruptConfirm = true
                        else startDraftWalk()
                    },
                    enabled = draftStops.size >= MIN_ROUTE_STOPS && !walking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.route_start))
                }
            }

            // Save the draft as a named route.
            item {
                Text(
                    text = stringResource(R.string.route_save),
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = routeName,
                    onValueChange = { routeName = it },
                    placeholder = { Text(stringResource(R.string.route_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                OutlinedButton(
                    onClick = ::saveRoute,
                    enabled = draftStops.size >= MIN_ROUTE_STOPS,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.route_save))
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.route_clear)) },
            text = {
                Text(
                    stringResource(
                        // While a route walk runs, the
                        // confirm says the walk stops first
                        // (v1.0.52 F1): the walk feeds from its
                        // own snapshot, so clearing the
                        // draft alone would leave it walking
                        // to stops the user just deleted.
                        // A marks walk is untouched: it feeds
                        // from its own snapshot.
                        if (walking) R.string.route_clear_confirm_stop
                        else R.string.route_clear_confirm_count,
                        draftStops.size
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val count = clearDraftRoute(context)
                    persistDraft(emptyList())
                    showClearConfirm = false
                    toastText(context.getString(R.string.route_cleared_count, count))
                }) {
                    Text(stringResource(R.string.route_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // GPS-may-pause confirm for the Start button (v1.0.6
    // F3): same wording as the favorites route tab.
    if (showInterruptConfirm) {
        AlertDialog(
            onDismissRequest = { showInterruptConfirm = false },
            title = { Text(stringResource(R.string.fav_interrupt_title)) },
            text = { Text(stringResource(R.string.fav_interrupt_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showInterruptConfirm = false
                    startDraftWalk()
                }) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showInterruptConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // The one-time battery-whitelist hint (v1.0.77 F4):
    // same dialog as the map's — this page never showed
    // it, so a first start from here skipped it for good.
    if (showBatteryGuide) {
        AlertDialog(
            onDismissRequest = { showBatteryGuide = false },
            title = { Text(stringResource(R.string.background_guide_title)) },
            text = { Text(stringResource(R.string.background_guide_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showBatteryGuide = false
                    try {
                        context.startActivity(batteryWhitelistIntent(context))
                    } catch (_: Exception) {
                        // A button that does nothing and says
                        // nothing looks broken (v1.0.15 F2).
                        toast(R.string.open_settings_failed)
                    }
                }) {
                    Text(stringResource(R.string.background_guide_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatteryGuide = false }) {
                    Text(stringResource(R.string.background_guide_later))
                }
            }
        )
    }

}

/** One stop in the draft: number badge, name/coords, reorder, delete. */
@Composable
fun StopRow(
    index: Int,
    point: LocationPoint,
    name: String?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${index + 1}",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    text = name ?: formatPoint(point),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (name != null) {
                    Text(
                        text = formatPoint(point),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}
