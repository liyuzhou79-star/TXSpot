package com.txspot.android

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Offline maps page (v1.0.8 F8): seven continents, all at
 * once, and a hand-drawn custom region. Every row is a
 * banner capsule — full width, rounded 20dp, M3 semantic
 * colours only — that grows when tapped. Tapping Download
 * asks for the detail level first (low / medium / high,
 * each with its rough size); only confirming starts the
 * download.
 */
@Composable
fun OfflineContent(onPickRegion: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()

    var states by remember { mutableStateOf(prefs.offlineStates()) }
    // The cache total is a full recursive walk of the tile
    // cache: it starts at 0 and loads in the background, or
    // opening this page freezes while the tree is scanned
    // (v1.0.16 F1).
    var cacheMb by remember { mutableStateOf(formatCacheMb(0)) }
    /** A cache wipe is running (v1.0.16 F1): the button stays disabled until it lands. Survives a rotation (v1.0.39 F4): the wipe runs from the effect below, so a turn mid-wipe re-runs it to completion instead of silently dropping a half-wiped tree. */
    var clearingCache by rememberSaveable { mutableStateOf(false) }
    // A delete runs async in the service and only writes
    // its state at the end (v1.0.12 S2): refresh the rows
    // until this time after a delete confirm, or the row
    // keeps saying "downloaded" until the user leaves.
    // Survives a rotation (v1.0.39 F3): the timestamp is
    // absolute, so the remaining window still applies
    // after the turn instead of dropping to zero.
    var deleteRefreshUntilMillis by rememberSaveable { mutableStateOf(0L) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var levelDialogFor by rememberSaveable { mutableStateOf<String?>(null) }
    // The delete confirm survives a rotation (v1.0.37
    // F1): it used to vanish mid-confirm.
    var deleteConfirmFor by rememberSaveable { mutableStateOf<String?>(null) }
    var customRegion by remember { mutableStateOf(prefs.offlineCustomRegion()) }

    fun refreshStates() {
        states = prefs.offlineStates()
        customRegion = prefs.offlineCustomRegion()
    }

    /**
     * The cache total is a full recursive walk of the
     * tile cache: thousands of files. It must not run on
     * the main thread every second while a download runs
     * (v1.0.10 F2) — the states refresh stays at 1 s,
     * the size only every 10th tick — and it must not run
     * on the main thread at all: the scan itself moves to
     * Dispatchers.IO, only the assignment comes back
     * (v1.0.16 F1).
     */
    fun refreshCache() {
        scope.launch(Dispatchers.IO) {
            val bytes = dirSizeBytes(osmdroidCacheDir(context))
            withContext(Dispatchers.Main) {
                cacheMb = formatCacheMb(bytes)
            }
        }
    }

    fun refresh() {
        refreshStates()
        refreshCache()
    }

    // While a download runs, the states on disk change
    // under us: poll once a second so the progress bar
    // moves without leaving the page. The poll used to
    // refresh only while a job was running — when the
    // service wrote the final state (downloaded /
    // failed) the next tick saw no DOWNLOADING row and
    // skipped the refresh, so the row froze at the last
    // progress % and the Download button stayed greyed
    // out until the user left the page (v1.0.55 F1).
    // Now every tick compares a fresh read with the
    // shown states, and a job that just ended gets one
    // last refresh of the rows and the cache total.
    // A delete that finishes between two ticks never
    // trips the busy flag, so the cache total is also
    // refreshed on a slow cadence while the delete
    // window is open (v1.0.55 F2).
    LaunchedEffect(Unit) {
        // A kill mid-download leaves DOWNLOADING rows
        // behind (v1.0.63 F2): the service sweeps them to
        // FAILED on its next onCreate, but this page can
        // open before any service intent runs — leaving a
        // stuck spinner, and every Download button greyed
        // out, because anyDownloading() reads the rows.
        // A row is only written DOWNLOADING by the
        // service after currentJob is set, so DOWNLOADING
        // with no job in this process is stale by
        // definition. Mark it FAILED once, on entry —
        // progress kept, so the row offers a resume.
        // A download genuinely running has currentJob
        // set and is never touched here.
        val shown = prefs.offlineStates()
        if (shown.any { it.status == OfflinePackageStatus.DOWNLOADING } &&
            OfflineDownloadService.currentJob == null &&
            OfflineDownloadService.deletingJob == null
        ) {
            prefs.saveOfflineStates(
                shown.map {
                    if (it.status == OfflinePackageStatus.DOWNLOADING) {
                        it.copy(status = OfflinePackageStatus.FAILED)
                    } else {
                        it
                    }
                }
            )
            refreshStates()
        }
        refreshCache()
        var ticks = 0
        var wasBusy = false
        var lastWindowCacheRefreshMillis = 0L
        while (true) {
            delay(1000)
            val fresh = prefs.offlineStates()
            if (fresh != states) refreshStates()
            val busy = fresh.any {
                it.status == OfflinePackageStatus.DOWNLOADING
            } || OfflineDownloadService.deletingJob != null
            val now = System.currentTimeMillis()
            if (busy) {
                ticks++
                if (ticks % 10 == 0) refreshCache()
            } else if (wasBusy) {
                refreshStates()
                refreshCache()
            } else if (now < deleteRefreshUntilMillis) {
                refreshStates()
                if (now - lastWindowCacheRefreshMillis >= 3000) {
                    refreshCache()
                    lastWindowCacheRefreshMillis = now
                }
            }
            wasBusy = busy
        }
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun anyDownloading(): Boolean =
        states.any { it.status == OfflinePackageStatus.DOWNLOADING } ||
            // The service writes its state to disk with a
            // lag: a tap that slips through in the first
            // second must still see the running job, or it
            // starts a second download that the service
            // silently drops (v1.0.9 F7).
            OfflineDownloadService.currentJob != null ||
            // A delete is running too: downloads and
            // deletes share one foreground notification,
            // and a delete's stopForeground would yank a
            // download out of the foreground (v1.0.10 F1).
            OfflineDownloadService.deletingJob != null

    fun requestDownload(packageId: String) {
        if (anyDownloading()) {
            toast(R.string.offline_downloading_other)
            return
        }
        if (!OfflineDownloadService.hasNetwork(context)) {
            toast(R.string.offline_no_network)
            return
        }
        levelDialogFor = packageId
    }

    fun startDownload(packageId: String, level: OfflineLevel, layers: Set<String>) {
        levelDialogFor = null
        if (packageId == OFFLINE_PACKAGE_ALL) {
            OfflineDownloadService.startAll(context, level, layers)
        } else {
            OfflineDownloadService.startPackage(context, packageId, level, layers)
        }
        hapticHeavy(context)
        refresh()
    }

    fun stateOf(id: String): OfflinePackageState? =
        states.firstOrNull { it.id == id }

    fun estimateFor(
        id: String,
        level: OfflineLevel,
        layers: Set<String> = setOf(OFFLINE_LAYER_STANDARD)
    ): Long {
        val tiles = when (id) {
            OFFLINE_PACKAGE_ALL -> OFFLINE_CONTINENTS.sumOf { continent ->
                offlineTileCount(continent.bbox, level.zoomMin, level.zoomMax)
            }
            OFFLINE_PACKAGE_CUSTOM -> offlinePolygonTileCount(
                customRegion, level.zoomMin, level.zoomMax
            )
            else -> {
                val continent = OFFLINE_CONTINENTS.firstOrNull { it.id == id }
                    ?: return 0
                offlineTileCount(continent.bbox, level.zoomMin, level.zoomMax)
            }
        }
        return offlineEstimatedBytes(offlineTileLayerTotal(tiles, layers))
    }

    /** Layers a row already uses (or the standard map when it never downloaded). */
    fun layersOf(id: String): Set<String> =
        if (id == OFFLINE_PACKAGE_ALL) {
            // The "all" row has no state row of its own
            // (v1.0.93 F1): its layers are the union of
            // the seven continent rows.
            offlineAllLayers(states)
        } else {
            offlineLayersSet(stateOf(id)?.layers ?: "")
        }

    Text(
        text = stringResource(R.string.offline_cache_total, cacheMb),
        style = MaterialTheme.typography.bodyLarge
    )
    SubNote(stringResource(R.string.offline_note))
    Spacer(Modifier.height(16.dp))

    // One banner row per continent.
    OFFLINE_CONTINENTS.forEach { continent ->
        OfflinePackageRow(
            packageId = continent.id,
            title = stringResource(continentNameRes(continent.id)),
            state = stateOf(continent.id),
            expanded = expandedId == continent.id,
            onToggle = {
                expandedId = if (expandedId == continent.id) null else continent.id
            },
            onDownload = { requestDownload(continent.id) },
            onCancel = { OfflineDownloadService.cancel(context) },
            onDelete = { deleteConfirmFor = continent.id },
            estimateFor = { level ->
                estimateFor(continent.id, level, layersOf(continent.id))
            },
            downloading = anyDownloading() || clearingCache
        )
        Spacer(Modifier.height(12.dp))
    }

    // All at once: the progress is the sum of the seven.
    // The status comes from allOfflinePackageStatus
    // (v1.0.34 F1): the old inline check read "the rows
    // that exist are all downloaded" as "all seven are
    // downloaded", so one downloaded continent lit the
    // whole row green while its bar sat at ~1/7.
    val allState = OfflinePackageState(
        id = OFFLINE_PACKAGE_ALL,
        status = allOfflinePackageStatus(states),
        level = "",
        downloadedTiles = states.filter {
            it.id in OFFLINE_CONTINENTS.map { c -> c.id }
        }.sumOf { it.downloadedTiles },
        // v1.0.9 F2: the total used to be hard-coded at the
        // medium detail range (0–8), so a low-detail "all"
        // never reached 100% and a high-detail one hit
        // 100% before it was done. Use the totals the
        // service wrote at each pack's real level; a pack
        // that never started is estimated at its stored
        // level (medium when there is none).
        totalTiles = OFFLINE_CONTINENTS.sumOf { continent ->
            val row = states.firstOrNull { it.id == continent.id }
            if (row != null && row.totalTiles > 0) {
                row.totalTiles
            } else {
                val level = runCatching {
                    OfflineLevel.valueOf(row?.level ?: "")
                }.getOrNull() ?: OfflineLevel.MEDIUM
                offlineTileCount(continent.bbox, level.zoomMin, level.zoomMax)
            }
        },
        downloadedBytes = states.filter {
            it.id in OFFLINE_CONTINENTS.map { c -> c.id }
        }.sumOf { it.downloadedBytes }
    )
    OfflinePackageRow(
        packageId = OFFLINE_PACKAGE_ALL,
        title = stringResource(R.string.offline_all),
        subtitle = stringResource(R.string.offline_all_summary),
        state = allState,
        expanded = expandedId == OFFLINE_PACKAGE_ALL,
        onToggle = {
            expandedId =
                if (expandedId == OFFLINE_PACKAGE_ALL) null else OFFLINE_PACKAGE_ALL
        },
        onDownload = { requestDownload(OFFLINE_PACKAGE_ALL) },
        onCancel = { OfflineDownloadService.cancel(context) },
        onDelete = null,
        estimateFor = { level ->
            estimateFor(OFFLINE_PACKAGE_ALL, level, layersOf(OFFLINE_PACKAGE_ALL))
        },
        downloading = anyDownloading() || clearingCache
    )
    Spacer(Modifier.height(12.dp))

    // The hand-drawn region, when there is one.
    if (customRegion.size >= 3) {
        OfflinePackageRow(
            packageId = OFFLINE_PACKAGE_CUSTOM,
            title = stringResource(R.string.offline_custom),
            subtitle = stringResource(
                R.string.offline_custom_summary,
                customRegion.size,
                formatOfflineSize(estimateFor(OFFLINE_PACKAGE_CUSTOM, OfflineLevel.MEDIUM))
            ),
            state = stateOf(OFFLINE_PACKAGE_CUSTOM),
            expanded = expandedId == OFFLINE_PACKAGE_CUSTOM,
            onToggle = {
                expandedId =
                    if (expandedId == OFFLINE_PACKAGE_CUSTOM) null
                    else OFFLINE_PACKAGE_CUSTOM
            },
            onDownload = { requestDownload(OFFLINE_PACKAGE_CUSTOM) },
            onCancel = { OfflineDownloadService.cancel(context) },
            onDelete = { deleteConfirmFor = OFFLINE_PACKAGE_CUSTOM },
            estimateFor = { level ->
                estimateFor(OFFLINE_PACKAGE_CUSTOM, level, layersOf(OFFLINE_PACKAGE_CUSTOM))
            },
            downloading = anyDownloading() || clearingCache
        )
        Spacer(Modifier.height(12.dp))
    }

    // A cache wipe is slow on a full cache (v1.0.16
    // F1): a rotation mid-wipe cancels the old job,
    // leaving a half-wiped tree while the states still
    // claim the packs are there. The wipe runs from
    // this effect, so a rotation re-runs it to
    // completion instead of silently dropping it —
    // deleting twice is safe (deleteRecursively is
    // idempotent). Leaving the page mid-wipe cancels
    // this effect too, and the empty-states write
    // must come FIRST (v1.1.13 F1): the delete loop
    // below is blocking code with no suspension
    // point, so it still runs to completion after a
    // cancel, but the save after it never runs
    // (cancellation is delivered when withContext
    // returns) — the old order left the tree empty
    // while the rows still claimed DOWNLOADED. Placed
    // after the helper functions above: a local
    // function must be declared before any lambda
    // that calls it.
    LaunchedEffect(clearingCache) {
        if (!clearingCache) return@LaunchedEffect
        // Re-check the tile flags before touching
        // anything (v1.1.32 F1): an import's swap can
        // have started in the gap between the tap and
        // this effect, and the states-first write below
        // would then be overwritten by the swap's rows
        // while the delete still eats the new tree.
        if (!canStartCacheWipe(
                OfflineDownloadService.currentJob,
                OfflineDownloadService.deletingJob,
                OfflineDownloadService.tilesSwapping,
                OfflineDownloadService.tilesExporting
            )
        ) {
            toast(R.string.offline_tile_busy)
            clearingCache = false
            return@LaunchedEffect
        }
        // States first (v1.1.13 F1): an interrupted
        // wipe then leaves honest rows (NOT_DOWNLOADED)
        // with orphan tiles on disk — counted in the
        // cache total, shown on the map like any cache,
        // removed by the next clear — and a re-download
        // resumes from them.
        prefs.saveOfflineStates(emptyList())
        refreshStates()
        withContext(Dispatchers.IO) {
            osmdroidCacheDir(context).listFiles()
                ?.forEach { it.deleteRecursively() }
        }
        refreshCache()
        toast(R.string.cache_cleared)
        clearingCache = false
    }

    Button(
        onClick = onPickRegion,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.offline_draw_region))
    }
    Spacer(Modifier.height(16.dp))
    OutlinedButton(
        onClick = {
            // Wiping the cache also wipes the downloaded
            // packs, so their states go back to "not
            // downloaded" together — a cleared cache must
            // never claim a pack is still there. The wipe
            // itself runs from the LaunchedEffect above
            // (v1.0.39 F4): the button only raises the
            // flag, so a rotation mid-wipe re-runs it to
            // completion instead of silently dropping it.
            // The button stays disabled until it lands,
            // so a second tap cannot start a second wipe.
            // A backup import or export can be moving
            // the tile tree while this page is open
            // (v1.1.32 F1): the wipe snapshots the tree's
            // paths and deletes them, so a swap that
            // renames the tree in mid-wipe makes it delete
            // the freshly imported tiles while the swap
            // then writes rows claiming DOWNLOADED. Refuse
            // at the door, like downloads and deletes do
            // (v1.0.89 F1/F2) — the button is already
            // disabled while a job or a delete runs, so
            // only the two tile flags are new here.
            if (clearingCache) return@OutlinedButton
            if (!canStartCacheWipe(
                    OfflineDownloadService.currentJob,
                    OfflineDownloadService.deletingJob,
                    OfflineDownloadService.tilesSwapping,
                    OfflineDownloadService.tilesExporting
                )
            ) {
                toast(R.string.offline_tile_busy)
                return@OutlinedButton
            }
            clearingCache = true
        },
        // A running download would have the tiles pulled
        // out from under it (v1.0.9 F6).
        enabled = !anyDownloading() && !clearingCache,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.clear_cache))
    }

    levelDialogFor?.let { packageId ->
        OfflineLevelDialog(
            packageId = packageId,
            // The layers this row already has (v1.0.75
            // F1): the checkboxes used to default to
            // standard-only on every open, so re-downloading
            // a dual-layer pack silently dropped satellite
            // unless the user re-checked it.
            initialLayers = layersOf(packageId),
            estimateFor = { level, layers -> estimateFor(packageId, level, layers) },
            onConfirm = { level, layers -> startDownload(packageId, level, layers) },
            onDismiss = { levelDialogFor = null }
        )
    }

    deleteConfirmFor?.let { packageId ->
        AlertDialog(
            onDismissRequest = { deleteConfirmFor = null },
            title = { Text(stringResource(R.string.offline_delete_confirm_title)) },
            text = { Text(stringResource(R.string.offline_delete_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteConfirmFor = null
                    OfflineDownloadService.deletePackage(context, packageId)
                    deleteRefreshUntilMillis = System.currentTimeMillis() + 8_000
                    refresh()
                }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmFor = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

private fun continentNameRes(id: String): Int = when (id) {
    "asia" -> R.string.continent_asia
    "europe" -> R.string.continent_europe
    "north_america" -> R.string.continent_north_america
    "south_america" -> R.string.continent_south_america
    "africa" -> R.string.continent_africa
    "oceania" -> R.string.continent_oceania
    else -> R.string.continent_antarctica
}

/** One banner capsule row: status colour, expand, progress, actions. */
@Composable
private fun OfflinePackageRow(
    packageId: String,
    title: String,
    subtitle: String? = null,
    state: OfflinePackageState?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    estimateFor: (OfflineLevel) -> Long,
    downloading: Boolean
) {
    val context = LocalContext.current
    val status = state?.status ?: OfflinePackageStatus.NOT_DOWNLOADED
    val downloaded = state?.downloadedTiles ?: 0L
    val total = state?.totalTiles ?: 0L
    val percent = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else 0
    val progress by animateFloatAsState(
        targetValue = if (total > 0) {
            (downloaded.toFloat() / total).coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "offlineProgress"
    )
    val statusText = when (status) {
        OfflinePackageStatus.DOWNLOADING ->
            stringResource(R.string.offline_downloading, percent)
        OfflinePackageStatus.DOWNLOADED ->
            stringResource(
                R.string.offline_downloaded,
                formatOfflineSize(state?.downloadedBytes ?: 0L)
            )
        OfflinePackageStatus.FAILED ->
            if (downloaded > 0) {
                stringResource(
                    R.string.offline_partial,
                    formatOfflineSize(state?.downloadedBytes ?: 0L)
                )
            } else if (total > 0) {
                // The network gate already passed when this
                // started: zero tiles down means the tile
                // server did not answer — not "no network"
                // (v1.0.9 F11).
                stringResource(R.string.offline_server_unreachable)
            } else {
                stringResource(
                    R.string.offline_failed,
                    (total - downloaded).coerceAtLeast(0)
                )
            }
        OfflinePackageStatus.NOT_DOWNLOADED ->
            if (downloaded > 0) {
                stringResource(
                    R.string.offline_partial,
                    formatOfflineSize(state?.downloadedBytes ?: 0L)
                )
            } else {
                subtitle ?: stringResource(R.string.offline_summary_none)
            }
    }
    val containerColor = when (status) {
        OfflinePackageStatus.DOWNLOADING -> MaterialTheme.colorScheme.primaryContainer
        OfflinePackageStatus.DOWNLOADED -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            )
            .clickable {
                hapticClick(context)
                onToggle()
            }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (status == OfflinePackageStatus.DOWNLOADED) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp
                    else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (status == OfflinePackageStatus.DOWNLOADING ||
                (total > 0 && downloaded > 0)
            ) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200))
            ) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    OfflineLevel.values().forEach { level ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    when (level) {
                                        OfflineLevel.LOW -> R.string.offline_level_low
                                        OfflineLevel.MEDIUM -> R.string.offline_level_medium
                                        OfflineLevel.HIGH -> R.string.offline_level_high
                                    }
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "0–${level.zoomMax} · " +
                                    formatOfflineSize(estimateFor(level)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        if (status == OfflinePackageStatus.DOWNLOADING) {
                            PressOutlinedButton(
                                onClick = {
                                    hapticClick(context)
                                    onCancel()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.offline_cancel))
                            }
                        } else {
                            PressButton(
                                onClick = {
                                    hapticClick(context)
                                    onDownload()
                                },
                                enabled = !downloading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.offline_download))
                            }
                        }
                        if (onDelete != null &&
                            (status == OfflinePackageStatus.DOWNLOADED ||
                                (status != OfflinePackageStatus.DOWNLOADING &&
                                    downloaded > 0))
                        ) {
                            Spacer(Modifier.width(8.dp))
                            PressOutlinedButton(
                                onClick = {
                                    hapticClick(context)
                                    onDelete()
                                },
                                // A delete while another pack
                                // downloads used to vanish
                                // silently in the service
                                // (v1.0.10 F1): grey it out.
                                enabled = !downloading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.offline_delete))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The "pick a detail level" dialog: shown after tapping Download. */
/**
 * Value saver (Saver<OfflineLevel, String>, v1.0.28 F1):
 * save by name, unknown names fall back to MEDIUM.
 */
private val offlineLevelSaver = Saver<OfflineLevel, String>(
    save = { it.name },
    restore = { name -> runCatching { OfflineLevel.valueOf(name) }.getOrDefault(OfflineLevel.MEDIUM) }
)

@Composable
private fun OfflineLevelDialog(
    packageId: String,
    initialLayers: Set<String> = setOf(OFFLINE_LAYER_STANDARD),
    estimateFor: (OfflineLevel, Set<String>) -> Long,
    onConfirm: (OfflineLevel, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selected by rememberSaveable(stateSaver = offlineLevelSaver) { mutableStateOf(OfflineLevel.MEDIUM) }
    // Layers (v1.0.9 F12): standard map on by default,
    // satellite off; at least one must stay checked.
    // The starting point is the layers the row already
    // has (v1.0.75 F1), so a re-download keeps them
    // unless the user unchecks one.
    var standard by rememberSaveable { mutableStateOf(OFFLINE_LAYER_STANDARD in initialLayers) }
    var satellite by rememberSaveable { mutableStateOf(OFFLINE_LAYER_SATELLITE in initialLayers) }
    // Recomputed on every recomposition, so the estimate
    // follows the checkboxes as they change.
    val layers: Set<String> = buildSet {
        if (standard) add(OFFLINE_LAYER_STANDARD)
        if (satellite) add(OFFLINE_LAYER_SATELLITE)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.offline_level_dialog_title)) },
        text = {
            Column {
                OfflineLevel.values().forEach { level ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                hapticClick(context)
                                selected = level
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                when (level) {
                                    OfflineLevel.LOW -> R.string.offline_level_low
                                    OfflineLevel.MEDIUM -> R.string.offline_level_medium
                                    OfflineLevel.HIGH -> R.string.offline_level_high
                                }
                            ) + "  0–${level.zoomMax}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatOfflineSize(estimateFor(level, layers)),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // v1.0.12 S1: the rows used to show no
                        // selection at all — tapping low /
                        // medium / high changed `selected`
                        // silently, so the user could not tell
                        // what they had picked.
                        RadioButton(
                            selected = selected == level,
                            onClick = {
                                hapticClick(context)
                                selected = level
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            hapticClick(context)
                            if (satellite || !standard) standard = !standard
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = standard,
                        onCheckedChange = {
                            if (satellite || it) standard = it
                        }
                    )
                    Text(
                        text = stringResource(R.string.offline_layer_standard),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            hapticClick(context)
                            if (standard || !satellite) satellite = !satellite
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = satellite,
                        onCheckedChange = {
                            if (standard || it) satellite = it
                        }
                    )
                    Text(
                        text = stringResource(R.string.offline_layer_satellite),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.offline_level_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected, layers) },
                enabled = layers.isNotEmpty()
            ) {
                Text(stringResource(R.string.offline_download))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
