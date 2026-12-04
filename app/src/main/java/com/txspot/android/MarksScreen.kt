package com.txspot.android

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Everything needed to start one marks walk, handed to the permission callback. */
private data class MarksWalkRequest(
    val templateId: String,
    val name: String,
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings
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
    var templates by remember { mutableStateOf(prefs.templates()) }
    var favorites by remember { mutableStateOf(prefs.favorites()) }
    var speedIndex by remember {
        mutableIntStateOf(
            when (disguise.speedMps) {
                SPEED_WALK_MPS -> 0
                SPEED_BIKE_MPS -> 1
                SPEED_CAR_MPS -> 2
                else -> 3
            }
        )
    }
    var customSpeedText by remember {
        mutableStateOf(if (speedIndex == 3) disguise.speedMps.toString() else "")
    }
    var customSpeedError by remember { mutableStateOf(false) }
    var templateName by remember {
        mutableStateOf(context.getString(R.string.marks_template_default_name, templates.size + 1))
    }
    var showClearConfirm by remember { mutableStateOf(false) }
    var deleteTemplate by remember { mutableStateOf<MarksTemplate?>(null) }
    var renameTemplate by remember { mutableStateOf<MarksTemplate?>(null) }
    var mockSelected by remember { mutableStateOf(MockManager.isMockAppSelected(context)) }
    var pendingWalk by remember { mutableStateOf<MarksWalkRequest?>(null) }
    // Ticks once a second so the walking progress below stays fresh.
    var walkTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        mockSelected = MockManager.isMockAppSelected(context)
        while (true) {
            delay(1000)
            walkTick++
        }
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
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
        MockService.startMarks(
            context, request.templateId, request.name,
            request.points, request.disguise
        )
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
                name = formatPoint(draftMarks.first()),
                points = draftMarks,
                disguise = effective
            )
        )
    }

    fun stopWalk() {
        MockService.stop(context)
        toast(R.string.marks_stopped)
    }

    fun saveTemplate() {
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
        val updated = addMarksTemplate(
            templates,
            newMarksTemplate(name, draftMarks, effective, System.currentTimeMillis())
        )
        if (updated == null) {
            toast(R.string.marks_templates_full)
            return
        }
        templates = updated
        prefs.saveTemplates(updated)
        templateName = context.getString(
            R.string.marks_template_default_name, updated.size + 1
        )
        toast(R.string.marks_template_saved)
    }

    fun loadTemplate(template: MarksTemplate) {
        persistDraft(template.points)
        applyDisguise(template.disguise)
        speedIndex = when (template.disguise.speedMps) {
            SPEED_WALK_MPS -> 0
            SPEED_BIKE_MPS -> 1
            SPEED_CAR_MPS -> 2
            else -> 3
        }
        customSpeedText =
            if (speedIndex == 3) template.disguise.speedMps.toString() else ""
        toast(R.string.marks_template_loaded)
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
                            LinearProgressIndicator(
                                progress = {
                                    ((walkIndex + 1).toFloat() / walkStops.size)
                                        .coerceIn(0f, 1f)
                                },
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
                        onMoveUp = { persistDraft(moveRouteStop(draftMarks, index, -1)) },
                        onMoveDown = { persistDraft(moveRouteStop(draftMarks, index, 1)) },
                        onDelete = { persistDraft(removeRouteStop(draftMarks, index)) }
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
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text(stringResource(R.string.marks_clear))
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

            // Start feeding in order.
            item {
                Button(
                    onClick = ::startDraftWalk,
                    enabled = draftMarks.isNotEmpty() && !walking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.marks_start))
                }
            }

            // Save the draft as a named template.
            item {
                Text(
                    text = stringResource(R.string.marks_save_template),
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
                    onClick = ::saveTemplate,
                    enabled = draftMarks.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.marks_save_template))
                }
            }

            // Saved templates: tap a row to load the whole set,
            // "Start" feeds it at once.
            item {
                Text(
                    text = stringResource(R.string.marks_templates_title),
                    style = MaterialTheme.typography.titleMedium
                )
                if (templates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.marks_no_templates),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            itemsIndexed(templates, key = { _, template -> template.id }) { _, template ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { loadTemplate(template) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.marks_template_summary,
                                template.points.size,
                                disguiseSummaryText(template.disguise)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { renameTemplate = template }) {
                                Text(stringResource(R.string.rename_place_title))
                            }
                            IconButton(onClick = { deleteTemplate = template }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                            }
                            FilledTonalButton(onClick = {
                                startMarksWalk(
                                    MarksWalkRequest(
                                        templateId = template.id,
                                        name = template.name,
                                        points = template.points,
                                        disguise = template.disguise
                                    )
                                )
                                val used = replaceMarksTemplate(
                                    templates,
                                    template.copy(lastUsedAt = System.currentTimeMillis())
                                )
                                templates = used
                                prefs.saveTemplates(used)
                            }) {
                                Text(stringResource(R.string.marks_start))
                            }
                        }
                    }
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
            text = { Text(stringResource(R.string.marks_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    persistDraft(emptyList())
                    showClearConfirm = false
                    toast(R.string.marks_cleared)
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

    deleteTemplate?.let { template ->
        AlertDialog(
            onDismissRequest = { deleteTemplate = null },
            title = { Text(stringResource(R.string.delete_template_title)) },
            text = { Text(template.name) },
            confirmButton = {
                TextButton(onClick = {
                    templates = removeMarksTemplate(templates, template.id)
                    prefs.saveTemplates(templates)
                    deleteTemplate = null
                    toast(R.string.place_deleted)
                }) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTemplate = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    renameTemplate?.let { template ->
        NamePlaceDialog(
            titleRes = R.string.rename_place_title,
            initialName = template.name,
            onDismiss = { renameTemplate = null },
            onConfirm = { name ->
                templates = renameMarksTemplate(templates, template.id, name)
                prefs.saveTemplates(templates)
                renameTemplate = null
                toast(R.string.name_saved)
            }
        )
    }
}
