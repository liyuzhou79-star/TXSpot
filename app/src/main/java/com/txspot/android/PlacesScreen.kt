package com.txspot.android

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * What the home screen does with a picked place. The list
 * screens never touch the map or the mock service themselves:
 * they hand the point back and the home screen applies it.
 */
data class PendingPoint(
    val point: LocationPoint,
    val name: String?,
    val startAfter: Boolean
)

/** A walk handed to the home screen to start or load. */
data class PendingWalk(
    val kind: String, // KIND_ROUTE | KIND_MARKS
    val name: String,
    val points: List<LocationPoint>,
    val disguise: DisguiseSettings,
    /**
     * The saved config this walk came from, if any
     * (v1.0.60 F1). The home screen marks it used only
     * once the walk really starts, after both gates pass;
     * a load carries null and is never marked used.
     */
    val configId: String? = null
)

@Composable
fun relativeTimeText(lastUsedAt: Long): String {
    val (amount, unit) = relativeTimeParts(lastUsedAt, System.currentTimeMillis())
    return when (unit) {
        1 -> stringResource(R.string.used_minutes_ago, amount.toInt())
        2 -> stringResource(R.string.used_hours_ago, amount.toInt())
        3 -> stringResource(R.string.used_days_ago, amount.toInt())
        else -> stringResource(R.string.used_just_now)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onUsePoint: (PendingPoint) -> Unit,
    onStartWalk: (PendingWalk) -> Unit,
    onLoadWalk: (PendingWalk) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var favorites by remember { mutableStateOf(prefs.favorites()) }
    var walkConfigs by remember { mutableStateOf(prefs.walkConfigs()) }
    // 0 = 座标 (one point), 1 = 路线 (a whole walk).
    // Both survive a rotation (v1.0.21 F1): the tab and the
    // search text are where the user was, not a reset.
    var tab by rememberSaveable { mutableStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Rename targets survive rotation as ids (v1.0.28 F1):
    // the dialog reopens and the typed name is kept by
    // NamePlaceDialog's own rememberSaveable below.
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var renamingWalkId by rememberSaveable { mutableStateOf<String?>(null) }
    val renaming = favorites.firstOrNull { it.id == renamingId }
    val renamingWalk = walkConfigs.firstOrNull { it.id == renamingWalkId }
    // A walk start waiting on the "GPS may pause" confirm
    // dialog, held as the walk config id (v1.0.37 F1): a
    // lambda cannot survive a rotation, so the dialog used
    // to vanish mid-confirm and the tap was lost.
    var pendingStartWalkId by rememberSaveable { mutableStateOf<String?>(null) }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    /** A tap that would move the pin is locked while a walk is running. */
    fun tryUsePoint(pending: PendingPoint) {
        if (MockService.isRouteWalking || MockService.isMarksWalking) {
            toast(R.string.walk_add_locked)
        } else {
            onUsePoint(pending)
        }
    }

    /**
     * Loading a saved walk replaces the draft (v1.0.53 F1):
     * the route/marks page would show the newly loaded draft
     * while the service keeps walking the old snapshot, so
     * the list and the progress card would disagree. Same
     * rule as every other draft edit with no confirm dialog:
     * lock it while a walk is running, don't stop the walk
     * behind the user's back.
     */
    fun tryLoadWalk(walk: PendingWalk) {
        if (MockService.isRouteWalking || MockService.isMarksWalking) {
            toast(R.string.walk_add_locked)
        } else {
            onLoadWalk(walk)
        }
    }

    /**
     * Start one saved walk: hand it to the home screen.
     * The "last used" time is only written when the walk
     * really starts (v1.0.60 F1): marking it here would
     * also mark taps the mock-app or location gate refused
     * and never walked. The config id rides along in the
     * PendingWalk so MapScreen can mark it inside
     * begin*Walk, after both gates pass.
     */
    fun startWalkConfig(config: WalkConfig) {
        onStartWalk(
            PendingWalk(
                config.kind, config.name,
                config.points, config.disguise,
                configId = config.id
            )
        )
    }

    /** Run now, or after the user confirms the GPS may pause. */
    fun runOrConfirm(config: WalkConfig) {
        if (MockService.isRunning) {
            pendingStartWalkId = config.id
        } else {
            startWalkConfig(config)
        }
    }

    fun switchTab(index: Int) {
        // Switching tabs only changes which list is shown:
        // nothing is interrupted, so no confirm dialog —
        // asking "GPS may pause" here was a false alarm
        // (v1.0.12 S3). The confirm stays on the actions
        // that really interrupt a feed (starting a walk).
        if (index == tab) return
        tab = index
    }

    fun deleteWalk(config: WalkConfig) {
        walkConfigs = removeWalkConfig(walkConfigs, config.id)
        prefs.saveWalkConfigs(walkConfigs)
        toast(R.string.place_deleted)
    }

    BackHandler(onBack = onBack)

    SwipeBackPage(onBack = onBack) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.favorites)) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // The sliding capsule: Coordinates on the left, Routes on the right.
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = tab == 0,
                    onClick = { switchTab(0) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    label = { Text(stringResource(R.string.fav_tab_coords)) }
                )
                SegmentedButton(
                    selected = tab == 1,
                    onClick = { switchTab(1) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    label = { Text(stringResource(R.string.fav_tab_routes)) }
                )
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.fav_search_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
            if (tab == 0) {
                val shown = sortFavoritesByPin(favorites.filter {
                    searchQuery.isBlank() ||
                        it.name.contains(searchQuery, ignoreCase = true)
                })
                if (favorites.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.favorites_empty_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(R.string.favorites_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        FilledTonalButton(onClick = onBack) {
                            Text(stringResource(R.string.go_pick_point))
                        }
                    }
                } else if (shown.isEmpty()) {
                    Text(
                        text = stringResource(R.string.fav_no_match),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { Spacer(Modifier.height(4.dp)) }
                        items(shown, key = { it.id }) { place ->
                            PlaceRow(
                                place = place,
                                subtitle = formatPoint(place.point),
                                pinned = place.pinned,
                                onTogglePin = {
                                    val now = System.currentTimeMillis()
                                    favorites = setFavoritePinned(
                                        favorites, place.id, !place.pinned, now
                                    )
                                    prefs.saveFavorites(favorites)
                                    toast(
                                        if (place.pinned) R.string.fav_unpinned
                                        else R.string.fav_pinned
                                    )
                                },
                                onTap = { tryUsePoint(PendingPoint(place.point, place.name, false)) },
                                onUse = { tryUsePoint(PendingPoint(place.point, place.name, true)) },
                                onDelete = {
                                    favorites = removeFavorite(favorites, place.id)
                                    prefs.saveFavorites(favorites)
                                    toast(R.string.place_deleted)
                                },
                                onRename = { renamingId = place.id }
                            )
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            } else {
                val shown = sortWalkConfigsByPin(walkConfigs.filter {
                    searchQuery.isBlank() ||
                        it.name.contains(searchQuery, ignoreCase = true)
                })
                if (walkConfigs.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Filled.Route,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.fav_routes_empty_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(R.string.fav_routes_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else if (shown.isEmpty()) {
                    Text(
                        text = stringResource(R.string.fav_no_match),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { Spacer(Modifier.height(4.dp)) }
                        items(shown, key = { it.id }) { config ->
                            WalkConfigRow(
                                config = config,
                                pinned = config.pinned,
                                onTogglePin = {
                                    val now = System.currentTimeMillis()
                                    walkConfigs = setWalkConfigPinned(
                                        walkConfigs, config.id, !config.pinned, now
                                    )
                                    prefs.saveWalkConfigs(walkConfigs)
                                    toast(
                                        if (config.pinned) R.string.fav_unpinned
                                        else R.string.fav_pinned
                                    )
                                },
                                onStart = { runOrConfirm(config) },
                                onLoad = {
                                    tryLoadWalk(
                                        PendingWalk(
                                            config.kind, config.name,
                                            config.points, config.disguise
                                        )
                                    )
                                },
                                onDelete = { deleteWalk(config) },
                                onRename = { renamingWalkId = config.id }
                            )
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
    }

    renaming?.let { place ->
        NamePlaceDialog(
            titleRes = R.string.rename_place_title,
            initialName = place.name,
            onDismiss = { renamingId = null },
            onConfirm = { name ->
                favorites = renameFavorite(favorites, place.id, name)
                prefs.saveFavorites(favorites)
                // The history row at the same place follows
                // the new name too (v1.0.79 F1): v1.0.48 F1
                // only made the *next* use follow it, so the
                // old name sat in history until then.
                prefs.saveHistory(renameHistoryPlace(prefs.history(), place.point, name))
                renamingId = null
                toast(R.string.name_saved)
            }
        )
    }

    renamingWalk?.let { config ->
        NamePlaceDialog(
            titleRes = R.string.rename_place_title,
            initialName = config.name,
            onDismiss = { renamingWalkId = null },
            onConfirm = { name ->
                val oldName = config.name
                walkConfigs = renameWalkConfig(walkConfigs, config.id, name)
                prefs.saveWalkConfigs(walkConfigs)
                // The history row the walk left behind
                // follows the new name too (v1.0.88 F2):
                // starting a walk records its first stop
                // under the walk's name, so the old name sat
                // in history until the walk ran again — the
                // same gap v1.0.79 F1 closed for favorites.
                config.points.firstOrNull()?.let { first ->
                    prefs.saveHistory(
                        renameHistoryWalk(prefs.history(), first, oldName, name)
                    )
                }
                renamingWalkId = null
                toast(R.string.name_saved)
            }
        )
    }

    val pendingStartWalk = walkConfigs.firstOrNull { it.id == pendingStartWalkId }
    pendingStartWalk?.let { config ->
        AlertDialog(
            onDismissRequest = { pendingStartWalkId = null },
            title = { Text(stringResource(R.string.fav_interrupt_title)) },
            text = { Text(stringResource(R.string.fav_interrupt_body)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingStartWalkId = null
                    startWalkConfig(config)
                }) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStartWalkId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onUsePoint: (PendingPoint) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var history by remember { mutableStateOf(prefs.history()) }
    // Clear confirm survives a rotation (v1.0.37 F1):
    // the dialog used to vanish mid-confirm.
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    /** A tap that would move the pin is locked while a walk is running. */
    fun tryUsePoint(pending: PendingPoint) {
        if (MockService.isRouteWalking || MockService.isMarksWalking) {
            toast(R.string.walk_add_locked)
        } else {
            onUsePoint(pending)
        }
    }

    BackHandler(onBack = onBack)

    SwipeBackPage(onBack = onBack) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.history)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text(stringResource(R.string.clear_history))
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (history.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.History,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.history_empty_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = stringResource(R.string.history_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }
                items(history, key = { it.id }) { place ->
                    val subtitle = if (place.lastUsedAt != null) {
                        "${formatPoint(place.point)} · ${relativeTimeText(place.lastUsedAt)}"
                    } else {
                        formatPoint(place.point)
                    }
                    PlaceRow(
                        place = place,
                        subtitle = subtitle,
                        onTap = { tryUsePoint(PendingPoint(place.point, place.name, false)) },
                        onUse = { tryUsePoint(PendingPoint(place.point, place.name, true)) },
                        onDelete = {
                            history = history.filterNot { it.id == place.id }
                            prefs.saveHistory(history)
                            toast(R.string.place_deleted)
                        },
                        onRename = null
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.clear_history)) },
            text = { Text(stringResource(R.string.clear_history_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    history = emptyList()
                    prefs.saveHistory(history)
                    showClearConfirm = false
                    toast(R.string.history_cleared)
                }) {
                    Text(stringResource(R.string.clear_history))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaceRow(
    place: SavedPlace,
    subtitle: String,
    onTap: () -> Unit,
    onUse: () -> Unit,
    onDelete: () -> Unit,
    onRename: (() -> Unit)?,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onTogglePin != null) {
                    // Long-press pins / unpins; the pin
                    // button in the action row does the same
                    // (v1.0.9 F13). History rows pass no
                    // toggle, so they keep the plain tap.
                    Modifier.combinedClickable(
                        onClick = onTap,
                        onLongClick = onTogglePin
                    )
                } else {
                    Modifier.clickable(onClick = onTap)
                }
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = stringResource(R.string.fav_pinned_label),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.fav_pinned_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Text(
                text = subtitle,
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
                if (onTogglePin != null) {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = stringResource(
                                if (pinned) R.string.fav_unpin else R.string.fav_pin
                            ),
                            tint = if (pinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                if (onRename != null) {
                    IconButton(onClick = onRename) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.rename_place_title))
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                }
                FilledTonalButton(onClick = onUse) {
                    Text(stringResource(R.string.use_this_point))
                }
            }
        }
    }
}

/** One saved walk in the favorites route tab. */
@Composable
fun WalkConfigRow(
    config: WalkConfig,
    onStart: () -> Unit,
    onLoad: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onTogglePin != null) {
                    // Long-press pins / unpins. The card
                    // itself has no tap action, so only the
                    // long-press is detected — a tap must
                    // stay a no-op here (v1.0.9 F13).
                    Modifier.pointerInput(onTogglePin) {
                        detectTapGestures(onLongPress = { onTogglePin() })
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = stringResource(R.string.fav_pinned_label),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.fav_pinned_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = config.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Text(
                text = stringResource(
                    R.string.fav_walk_summary,
                    config.points.size,
                    stringResource(
                        if (config.disguise.moveMode == MOVE_SMOOTH) {
                            R.string.disguise_move_smooth
                        } else {
                            R.string.disguise_move_jump
                        }
                    ),
                    String.format(
                        java.util.Locale.US, "%.1f", config.disguise.speedMps
                    )
                ) + " · " + if (config.lastUsedAt != null) {
                    relativeTimeText(config.lastUsedAt)
                } else {
                    // Never walked: the created time is not a
                    // "last used" time, so say so instead of
                    // showing it as one (v1.0.69 F2).
                    stringResource(R.string.fav_walk_never_used)
                },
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
                if (onTogglePin != null) {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = stringResource(
                                if (pinned) R.string.fav_unpin else R.string.fav_pin
                            ),
                            tint = if (pinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                IconButton(onClick = onRename) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.rename_place_title)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.delete)
                    )
                }
                TextButton(onClick = onLoad) {
                    Text(stringResource(R.string.fav_walk_load))
                }
                FilledTonalButton(onClick = onStart) {
                    Text(stringResource(R.string.fav_walk_start))
                }
            }
        }
    }
}

@Composable
fun NamePlaceDialog(
    titleRes: Int,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var error by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = false
                    },
                    placeholder = { Text(stringResource(R.string.place_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error) {
                    Text(
                        text = stringResource(R.string.name_length_error),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = name.trim()
                if (trimmed.length !in 1..20) {
                    error = true
                } else {
                    onConfirm(trimmed)
                }
            }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
