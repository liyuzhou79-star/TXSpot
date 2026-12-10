package com.txspot.android

import android.Manifest
import android.content.Context
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PinDrop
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import org.json.JSONObject
/** Everything needed to start one marks walk, handed to the permission callback. */
private data class MarksWalkRequest(
    val templateId: String,
    val name: String,
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings
)

/** Saver for the marks walk waiting on the location
 * permission dialog (v1.0.27 F1): the request survives a
 * rotation while the system dialog is up, so granting it
 * still starts the walk instead of silently dropping the
 * tap. Value form (Saver<X?, String>), like the
 * TimerScreen editor Saver. An empty decoded point list
 * is a damaged record: restore null. */
private val marksWalkRequestSaver = Saver<MarksWalkRequest?, String>(
    save = { pending ->
        pending?.let {
            JSONObject().apply {
                put("templateId", it.templateId)
                put("name", it.name)
                put("points", encodeStops(it.points))
                put("disguise", encodeDisguise(it.disguise))
            }.toString()
        }
    },
    restore = { json ->
        runCatching {
            val obj = JSONObject(json)
            val points = decodeStops(obj.optString("points"))
            if (points.isEmpty()) return@runCatching null
            MarksWalkRequest(
                templateId = obj.optString("templateId"),
                name = obj.optString("name"),
                points = points,
                disguise = DisguiseSettings.fromJsonString(obj.optString("disguise"))
            )
        }.getOrNull()
    }
)

/** One line of disguise, e.g. "平滑移动 · 抖动开（中）· 每点停 5 秒". */
@Composable
fun disguiseSummaryText(disguise: DisguiseSettings): String {
    val move = stringResource(
        if (disguise.moveMode == MOVE_JUMP) {
            R.string.disguise_move_jump
        } else {
            R.string.disguise_move_smooth
        }
    )
    val jitter = if (disguise.jitterEnabled) {
        stringResource(
            R.string.disguise_jitter_on_level,
            stringResource(
                when (disguise.jitterLevel) {
                    JITTER_MEDIUM -> R.string.disguise_jitter_medium
                    JITTER_LARGE -> R.string.disguise_jitter_large
                    else -> R.string.disguise_jitter_small
                }
            )
        )
    } else {
        stringResource(R.string.disguise_jitter_off)
    }
    val dwell = stringResource(R.string.disguise_dwell_summary, disguise.dwellSeconds)
    return "$move · $jitter · $dwell"
}

/**
 * The one shared clear-marks path (v1.0.51): the map's
 * marks-mode button and the marks page's "clear" button
 * both go through here, so the two entries can never
 * drift apart. A running marks walk is stopped first —
 * the walk feeds from its own snapshot, so clearing the
 * draft alone would leave it walking to points the user
 * just deleted — and a leftover persisted walk record
 * (service killed mid-walk, waiting to resume) is
 * cleared too, or the next map entry would resume the
 * walk onto the deleted points. Returns how many marks
 * were cleared, so the caller can say so in its toast.
 * Favorites, saved walk configs, templates and history
 * are untouched: they live in other tables.
 */
fun clearDraftMarks(context: Context): Int {
    val prefs = Prefs(context)
    val count = prefs.draftMarks().size
    if (MockService.isMarksWalking) MockService.stop(context)
    if (prefs.activeMarksWalk() != null) prefs.saveActiveMarksWalk(null)
    prefs.saveDraftMarks(emptyList())
    return count
}

/**
 * Remove just the last draft mark (v1.0.51 "clear
 * last"): the map's and the marks page's small button
 * both go through here. No confirm dialog — one mark
 * is a long-press away from being re-added — and the
 * walking lock lives at the call site, not here: while
 * a walk runs the button only shows the
 * "stop the walk first" toast and never calls this.
 * Returns the updated list, or null when there was
 * nothing to remove.
 */
fun removeLastDraftMark(context: Context): List<LocationPoint>? {
    val prefs = Prefs(context)
    val marks = prefs.draftMarks()
    if (marks.isEmpty()) return null
    val updated = marks.dropLast(1)
    prefs.saveDraftMarks(updated)
    return updated
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarksScreen(
    onBack: () -> Unit,
    onEditOnMap: () -> Unit,
    onOpenDisguise: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var draftMarks by remember { mutableStateOf(prefs.draftMarks()) }
    var disguise by remember { mutableStateOf(prefs.disguiseSettings()) }
    // Saved walks live in the favorites route tab now; this
    // page only writes new ones there.
    var walkConfigs by remember { mutableStateOf(prefs.walkConfigs()) }
    var favorites by remember { mutableStateOf(prefs.favorites()) }
    var speedIndex by rememberSaveable {
        mutableIntStateOf(
            when (disguise.speedMps) {
                SPEED_WALK_MPS -> 0
                SPEED_BIKE_MPS -> 1
                SPEED_CAR_MPS -> 2
                else -> 3
            }
        )
    }
    var customSpeedText by rememberSaveable {
        mutableStateOf(if (speedIndex == 3) disguise.speedMps.toString() else "")
    }
    var customSpeedError by rememberSaveable { mutableStateOf(false) }
    var templateName by rememberSaveable {
        mutableStateOf(context.getString(R.string.marks_template_default_name, walkConfigs.size + 1))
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
    var pendingWalk by rememberSaveable(stateSaver = marksWalkRequestSaver) {
        mutableStateOf<MarksWalkRequest?>(null)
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

    /** Remember a point the user actually used, newest first (v1.0.77 F1): the same local fun as MapScreen's — the map's start paths all record the first point to history, and this page's start never did. */
    fun recordUse(usedPoint: LocationPoint, name: String?) {
        val now = System.currentTimeMillis()
        val entry = newSavedPlace(
            name ?: formatPoint(usedPoint),
            usedPoint,
            now
        ).copy(lastUsedAt = now)
        prefs.saveHistory(recordHistory(prefs.history(), entry, now))
    }

    fun toastText(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun persistDraft(points: List<LocationPoint>) {
        draftMarks = points
        prefs.saveDraftMarks(points)
    }

    fun applyDisguise(next: DisguiseSettings) {
        disguise = next
        prefs.saveDisguiseSettings(next)
    }

    // Declared before the launcher below: the callback calls
    // it, and a local fun cannot be seen from a val declared
    // before it.
    fun beginMarksWalk(request: MarksWalkRequest) {
        val now = System.currentTimeMillis()
        // The default auto-stop (v1.0.77 F2): the map's
        // start paths apply the setting's default length
        // here; this page never did, so a walk started
        // here ran until stopped by hand. The service only
        // drops an already-past time, it never adds the
        // default — and the default is applied after the
        // start (v1.1.2 F1, same as the map's paths and
        // the timer receiver since v1.0.90): a start that
        // fails must not leave a fresh deadline behind.
        prefs.autoStopAtMillis = sanitizeAutoStopMillis(prefs.autoStopAtMillis, now)
        MockService.startMarks(
            context, request.templateId, request.name,
            request.points, request.disguise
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
        // History (v1.0.77 F1): the map's start paths
        // record the first point; this page never did.
        recordUse(request.points.first(), request.name)
        // "Last used" (v1.0.88 F1): same gap as the route
        // page — a walk loaded from favorites carries no
        // config id, so this page's start never marked it.
        // Match by kind + points; an edited draft matches
        // nothing. The page does not show configs, so
        // only prefs is written, not the local list.
        prefs.saveWalkConfigs(
            markWalkConfigUsedForWalk(
                prefs.walkConfigs(), KIND_MARKS, request.points, now
            )
        )
        // First successful start: point at the battery
        // whitelist once (v1.0.77 F4), same as the map —
        // this page never showed the hint.
        if (!prefs.batteryGuideShown) {
            prefs.batteryGuideShown = true
            showBatteryGuide = true
        }
        toast(R.string.marks_started)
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
            beginMarksWalk(pending)
        } else if (pending != null) {
            toast(R.string.location_permission_needed)
        }
    }

    fun startMarksWalk(request: MarksWalkRequest) {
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
        beginMarksWalk(request)
    }

    fun startDraftWalk() {
        if (draftMarks.isEmpty()) {
            toast(R.string.marks_need_one)
            return
        }
        // A typed custom speed counts as the current speed:
        // save it so a template saved right after matches.
        val effective = effectiveDisguise(disguise, speedIndex, customSpeedText)
        if (effective == null) {
            customSpeedError = true
            return
        }
        if (speedIndex == 3) applyDisguise(effective)
        startMarksWalk(
            MarksWalkRequest(
                templateId = "draft",
                // The name of the saved walk this draft
                // came from, when it still matches one
                // (v1.0.92 F1): same name-drop as the
                // route page — loading from favorites
                // drops the name, so the history and the
                // notification used to show the first
                // mark's coordinates instead. An edited
                // draft matches nothing and keeps them.
                name = walkConfigNameForWalk(
                    prefs.walkConfigs(), KIND_MARKS, draftMarks
                ) ?: formatPoint(draftMarks.first()),
                points = draftMarks,
                disguise = effective
            )
        )
    }

    fun stopWalk() {
        MockService.stop(context)
        toast(R.string.marks_stopped)
    }

    fun saveWalkConfig() {
        val name = templateName.trim().take(20)
        if (name.isEmpty()) {
            toast(R.string.name_length_error)
            return
        }
        // Same rule as starting a walk: a typed custom speed
        // is what gets stored, not the old preset — and an
        // invalid one is an error, not a silent old speed.
        val effective = effectiveDisguise(disguise, speedIndex, customSpeedText)
        if (effective == null) {
            customSpeedError = true
            return
        }
        if (speedIndex == 3) applyDisguise(effective)
        val config = newWalkConfig(name, KIND_MARKS, draftMarks, effective, System.currentTimeMillis())
        // Same guard as the map's "save current walk":
        // re-saving the same draft must not duplicate it
        // in the favorites marks tab (v1.0.48 F2).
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
        templateName = context.getString(
            R.string.marks_template_default_name, updated.size + 1
        )
        toast(R.string.fav_walk_saved)
    }

    // The walk in progress, read live from the service.
    @Suppress("UNUSED_VARIABLE")
    val tick = walkTick
    val walking = MockService.isMarksWalking
    val walkStops = MockService.marksStopsSnapshot
    val walkIndex = MockService.marksIndex

    BackHandler(onBack = onBack)

    SwipeBackPage(onBack = onBack) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.marks)) },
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
            if (walking && walkStops.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.marks_walking,
                                    MockService.marksName ?: ""
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(
                                    R.string.marks_status_short,
                                    walkIndex + 1,
                                    walkStops.size
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            // One mark is not a walk: it feeds
                            // forever and never finishes, so a
                            // progress bar there would sit at
                            // 100% from the first second and
                            // claim the walk is done (v1.0.19
                            // F1). No bar, only the station line.
                            marksWalkProgress(walkIndex, walkStops.size)?.let { fraction ->
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp)
                                )
                            }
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

            // Current marks: the points being edited.
            item {
                Text(
                    text = stringResource(R.string.marks_current),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.marks_current_note),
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
                    Text(stringResource(R.string.marks_add_on_map))
                }
            }

            if (draftMarks.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.PinDrop,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.marks_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        Text(
                            text = stringResource(R.string.marks_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(draftMarks, key = { index, _ -> index }) { index, mark ->
                    StopRow(
                        index = index,
                        point = mark,
                        name = favorites.firstOrNull { samePlace(it.point, mark) }?.name,
                        canMoveUp = index > 0,
                        canMoveDown = index < draftMarks.size - 1,
                        // Reordering or deleting the draft
                        // while a walk runs would leave the
                        // walk visiting a moved or deleted
                        // point: it feeds from its own
                        // snapshot, not this list. Same lock
                        // as adding from favorites below
                        // (v1.0.51): stop the walk first.
                        onMoveUp = {
                            if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                toast(R.string.walk_add_locked)
                            } else {
                                persistDraft(moveRouteStop(draftMarks, index, -1))
                            }
                        },
                        onMoveDown = {
                            if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                toast(R.string.walk_add_locked)
                            } else {
                                persistDraft(moveRouteStop(draftMarks, index, 1))
                            }
                        },
                        onDelete = {
                            if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                toast(R.string.walk_add_locked)
                            } else {
                                persistDraft(removeRouteStop(draftMarks, index))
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
                                R.string.marks_summary,
                                draftMarks.size,
                                formatDistance(routeLengthMeters(draftMarks))
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Both clear buttons are small text
                        // buttons (v1.0.51): no big full-width
                        // buttons for a one-tap undo and a
                        // confirm-first clear.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                // No confirm dialog for one
                                // mark, and no silent stop
                                // either: while a walk runs this
                                // only says to stop the walk
                                // first, like the per-row delete
                                // lock above.
                                if (MockService.isRouteWalking || MockService.isMarksWalking) {
                                    toast(R.string.walk_add_locked)
                                } else {
                                    removeLastDraftMark(context)?.let { updated ->
                                        draftMarks = updated
                                        toast(R.string.marks_cleared_last)
                                    }
                                }
                            }) {
                                Text(stringResource(R.string.marks_clear_last))
                            }
                            TextButton(onClick = { showClearConfirm = true }) {
                                Text(stringResource(R.string.marks_clear))
                            }
                        }
                    }
                }
            }

            // Add marks from favorites.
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
            itemsIndexed(favorites, key = { _, place -> place.id }) { _, place ->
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
                        val updated = addMark(draftMarks, place.point)
                        if (updated == null) {
                            toast(R.string.marks_full)
                        } else {
                            persistDraft(updated)
                        }
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.marks_add_on_map))
                    }
                }
            }

            // Disguise shortcuts: speed + end behaviour live
            // here too; the full set lives in Settings.
            item {
                Text(
                    text = stringResource(R.string.disguise),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = disguiseSummaryText(disguise),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.speed_walk) to (speedIndex == 0),
                        stringResource(R.string.speed_bike) to (speedIndex == 1)
                    ),
                    onSelect = { index ->
                        speedIndex = index
                        val mps = if (index == 0) SPEED_WALK_MPS else SPEED_BIKE_MPS
                        applyDisguise(disguise.copy(speedMps = mps))
                    }
                )
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.speed_car) to (speedIndex == 2),
                        stringResource(R.string.speed_custom) to (speedIndex == 3)
                    ),
                    onSelect = { index ->
                        speedIndex = if (index == 0) 2 else 3
                        if (index == 0) {
                            applyDisguise(disguise.copy(speedMps = SPEED_CAR_MPS))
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
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.route_end_stop) to (disguise.endMode == END_STOP),
                        stringResource(R.string.route_end_loop) to (disguise.endMode == END_LOOP),
                        stringResource(R.string.route_end_pingpong) to (disguise.endMode == END_PINGPONG)
                    ),
                    onSelect = { index ->
                        val mode = when (index) {
                            1 -> END_LOOP
                            2 -> END_PINGPONG
                            else -> END_STOP
                        }
                        applyDisguise(disguise.copy(endMode = mode))
                    }
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenDisguise,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.disguise_open_settings))
                }
            }

            // Start feeding in order. Starting while any
            // feed runs kills it silently; the favorites
            // route tab asks first, so this button asks too
            // (v1.0.6 F3).
            item {
                Button(
                    onClick = {
                        if (MockService.isRunning) showInterruptConfirm = true
                        else startDraftWalk()
                    },
                    enabled = draftMarks.isNotEmpty() && !walking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.marks_start))
                }
            }

            // Save the draft as a named walk config (it lands
            // in the favorites route tab).
            item {
                Text(
                    text = stringResource(R.string.marks_save_to_favorites),
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = templateName,
                    onValueChange = { templateName = it },
                    placeholder = { Text(stringResource(R.string.marks_template_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                OutlinedButton(
                    onClick = ::saveWalkConfig,
                    enabled = draftMarks.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.marks_save_to_favorites))
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.marks_clear)) },
            text = {
                Text(
                    stringResource(
                        // While a marks walk runs, the
                        // confirm says the walk stops first
                        // (v1.0.51): the walk feeds from its
                        // own snapshot, so clearing the
                        // draft alone would leave it walking
                        // to deleted points.
                        if (walking) R.string.marks_clear_confirm_stop
                        else R.string.marks_clear_confirm_count,
                        draftMarks.size
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val count = clearDraftMarks(context)
                    persistDraft(emptyList())
                    showClearConfirm = false
                    toastText(context.getString(R.string.marks_cleared_count, count))
                }) {
                    Text(stringResource(R.string.marks_clear))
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
