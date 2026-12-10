package com.txspot.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Switch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

fun osmdroidCacheDir(context: Context): File = File(context.filesDir, "osmdroid")

/** "Not downloaded", or how much offline map is on the phone in total. */
fun offlineSummaryText(context: Context, prefs: Prefs): String {
    val downloaded = prefs.offlineStates()
        .filter { it.status == OfflinePackageStatus.DOWNLOADED }
        .sumOf { it.downloadedBytes }
    return if (downloaded <= 0) {
        context.getString(R.string.offline_summary_none)
    } else {
        context.getString(
            R.string.offline_summary_downloaded,
            formatOfflineSize(downloaded)
        )
    }
}

/** Everything the backup zip carries, read out of prefs. */
fun collectBackupData(prefs: Prefs): BackupData = BackupData(
    favorites = prefs.favorites(),
    history = prefs.history(),
    routes = prefs.savedRoutes(),
    templates = prefs.templates(),
    walkConfigs = prefs.walkConfigs(),
    timers = prefs.timers(),
    draftRoute = prefs.draftRoute(),
    draftRouteSpeedMps = prefs.draftSpeedMps,
    draftRouteEndMode = prefs.draftEndMode,
    draftMarks = prefs.draftMarks(),
    settings = BackupSettings(
        language = prefs.language,
        tileLayer = prefs.tileLayer,
        intervalSeconds = prefs.intervalSeconds,
        hapticsEnabled = prefs.hapticsEnabled,
        disguise = prefs.disguiseSettings(),
        defaultAutoStopMinutes = prefs.defaultAutoStopMinutes,
        autoResumeOnBoot = prefs.autoResumeOnBoot
    ),
    offlineStates = prefs.offlineStates(),
    offlineCustomRegion = prefs.offlineCustomRegion(),
    lastPoint = prefs.lastPoint(),
    lastZoom = prefs.lastZoom
)

/** Write a merged backup back into prefs, every section. */
fun applyBackupData(prefs: Prefs, merged: BackupData) {
    prefs.saveFavorites(merged.favorites)
    prefs.saveHistory(merged.history)
    prefs.saveSavedRoutes(merged.routes)
    prefs.saveTemplates(merged.templates)
    prefs.saveWalkConfigs(merged.walkConfigs)
    prefs.saveTimers(merged.timers)
    prefs.saveDraftRoute(merged.draftRoute)
    prefs.draftSpeedMps = merged.draftRouteSpeedMps
    prefs.draftEndMode = merged.draftRouteEndMode
    prefs.saveDraftMarks(merged.draftMarks)
    val settings = merged.settings
    prefs.language = settings.language
    prefs.tileLayer = settings.tileLayer
    prefs.intervalSeconds = settings.intervalSeconds
    prefs.hapticsEnabled = settings.hapticsEnabled
    prefs.defaultAutoStopMinutes = settings.defaultAutoStopMinutes
    prefs.autoResumeOnBoot = settings.autoResumeOnBoot
    prefs.saveDisguiseSettings(settings.disguise)
    // The hand-drawn custom region travels with the
    // backup (v1.0.70 F1): without it an imported
    // custom pack hides from the offline page. The
    // merge already resolved empty-incoming to the
    // local region, so this write never wipes one.
    prefs.saveOfflineCustomRegion(merged.offlineCustomRegion)
    merged.lastPoint?.let { prefs.saveLastPoint(it) }
    prefs.lastZoom = merged.lastZoom
}

private const val SUB_MAIN = "main"
private const val SUB_LANGUAGE = "language"
private const val SUB_LAYER = "layer"
private const val SUB_MOCK = "mock"
private const val SUB_TIMER = "timer"
private const val SUB_BACKGROUND = "background"
private const val SUB_DISGUISE = "disguise"
private const val SUB_OFFLINE = "offline"
private const val SUB_ABOUT = "about"
private const val SUB_BACKUP = "backup"
private const val SUB_CHANGELOG = "changelog"
private const val SUB_PROTECTION = "protection"

/**
 * Settings, rebuilt as a list of rows that each open their own
 * sub-page. Options on a sub-page are pill segmented buttons,
 * never a bare switch or a dropdown. Cache and About have no
 * option to pick, so their sub-pages show the action and the
 * info instead of capsules.
 */
/**
 * Value saver (Saver<LatestRelease, String>, v1.0.37 F1):
 * the update dialog survives a rotation — the dialog only
 * renders the rate-limited distinction, so the saver keeps
 * just that (see encodeLatestRelease).
 */
private val latestReleaseSaver = Saver<LatestRelease?, String>(
    save = { it?.let { encodeLatestRelease(it) } },
    restore = { decodeLatestRelease(it) }
)

/**
 * Value saver (Saver<BackupData, String>, v1.0.37 F1):
 * the import conflict dialog survives a rotation with the
 * file it is asking about.
 */
private val backupDataSaver = Saver<BackupData?, String>(
    save = { it?.let { buildBackupJson(it) } },
    restore = { parseBackupJson(it) }
)

/**
 * Value saver (Saver<List<BackupConflict>, String>,
 * v1.0.37 F1): the conflict list survives a rotation with
 * the dialog that lists it.
 */
private val backupConflictsSaver = Saver<List<BackupConflict>?, String>(
    save = { it?.let { encodeBackupConflicts(it) } },
    restore = { decodeBackupConflicts(it) }
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLanguageChanged: () -> Unit,
    onOpenTimers: () -> Unit = {},
    openDisguise: Boolean = false,
    openOffline: Boolean = false,
    onPickOfflineRegion: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    // The sub-page survives a rotation (v1.0.39 F1):
    // a plain keyed remember re-derived it from the
    // entry params and threw the user back to the main
    // list. The params only change when navigating
    // into Settings, never while the page is open, so
    // nothing re-derives it afterwards.
    var sub by rememberSaveable {
        mutableStateOf(
            when {
                openDisguise -> SUB_DISGUISE
                openOffline -> SUB_OFFLINE
                else -> SUB_MAIN
            }
        )
    }
    var language by remember { mutableStateOf(prefs.language) }
    var tileLayer by remember { mutableStateOf(prefs.tileLayer) }
    var interval by remember { mutableStateOf(prefs.intervalSeconds) }
    var hapticsEnabled by remember { mutableStateOf(prefs.hapticsEnabled) }
    var disguiseHelpTopic by rememberSaveable { mutableStateOf<String?>(null) }
    var defaultAutoStop by remember { mutableStateOf(prefs.defaultAutoStopMinutes) }
    var timerCount by remember { mutableStateOf(prefs.timers().size) }
    var autoResume by remember { mutableStateOf(prefs.autoResumeOnBoot) }
    var batteryWhitelisted by remember { mutableStateOf(isBatteryWhitelisted(context)) }
    var feedRunning by remember { mutableStateOf(MockService.isRunning) }
    // Exact-alarm grant (v1.0.22 F1): a plain val in the
    // timer sub-page would freeze at composition time, so
    // it lives here as state, refreshed on entry and on
    // resume like the two rows above.
    var exactAlarmOk by remember { mutableStateOf(canScheduleExactAlarms(context)) }
    // Floating status ball (v1.0.7 F6).
    var floatBallEnabled by remember { mutableStateOf(prefs.floatBallEnabled) }
    var overlayGranted by remember { mutableStateOf(canDrawOverlays(context)) }
    var ballError by remember { mutableStateOf(prefs.floatBallLastError) }
    // Disguise knobs, shared with the marks page.
    var disguise by remember { mutableStateOf(prefs.disguiseSettings()) }
    var disguiseSpeedIndex by rememberSaveable {
        mutableIntStateOf(
            when (disguise.speedMps) {
                SPEED_WALK_MPS -> 0
                SPEED_BIKE_MPS -> 1
                SPEED_CAR_MPS -> 2
                else -> 3
            }
        )
    }
    var disguiseCustomSpeedText by rememberSaveable {
        mutableStateOf(if (disguiseSpeedIndex == 3) disguise.speedMps.toString() else "")
    }
    var disguiseCustomSpeedError by rememberSaveable { mutableStateOf(false) }
    var disguiseDwellIndex by rememberSaveable {
        mutableIntStateOf(
            when (disguise.dwellSeconds) {
                0 -> 0
                5 -> 1
                10 -> 2
                30 -> 3
                else -> 4
            }
        )
    }
    var disguiseCustomDwellText by rememberSaveable {
        mutableStateOf(if (disguiseDwellIndex == 4) disguise.dwellSeconds.toString() else "")
    }
    var disguiseCustomDwellError by rememberSaveable { mutableStateOf(false) }

    /**
     * Re-derive the speed / dwell capsule indices and the
     * custom input boxes from an applied disguise
     * (v1.0.65 F1): the two custom boxes are typed first
     * and only written on confirm, so their index + text
     * + error live in saveable state — and must only be
     * re-derived when the applied disguise really
     * changed, never as a side effect of a rotation or
     * a sub-page switch.
     */
    fun syncDisguiseIndices(next: DisguiseSettings) {
        disguiseSpeedIndex = when (next.speedMps) {
            SPEED_WALK_MPS -> 0
            SPEED_BIKE_MPS -> 1
            SPEED_CAR_MPS -> 2
            else -> 3
        }
        disguiseCustomSpeedText =
            if (disguiseSpeedIndex == 3) next.speedMps.toString() else ""
        disguiseCustomSpeedError = false
        disguiseDwellIndex = when (next.dwellSeconds) {
            0 -> 0
            5 -> 1
            10 -> 2
            30 -> 3
            else -> 4
        }
        disguiseCustomDwellText =
            if (disguiseDwellIndex == 4) next.dwellSeconds.toString() else ""
        disguiseCustomDwellError = false
    }

    var cacheMb by remember { mutableStateOf(formatCacheMb(0)) }
    // Offline packs: how much is downloaded in total.
    var offlineSummary by remember {
        mutableStateOf(offlineSummaryText(context, prefs))
    }
    // Update check (GitHub Releases) and backup page state.
    // The dialogs and their choices survive a rotation
    // (v1.0.37 F1): the update dialog, the conflict dialog
    // and the export "include tiles" tick used to vanish
    // mid-confirm.
    var updateChecking by remember { mutableStateOf(false) }
    // A check killed by a rotation must not vanish
    // silently (v1.0.39 F2): the pending flag survives
    // the turn, and the effect below re-runs the check
    // in the new composition.
    var updateCheckPending by rememberSaveable { mutableStateOf(false) }
    var updateDialog by rememberSaveable(stateSaver = latestReleaseSaver) {
        mutableStateOf<LatestRelease?>(null)
    }
    var backupIncludeCache by rememberSaveable { mutableStateOf(false) }
    var backupDataBytes by remember { mutableStateOf(0L) }
    var backupCacheBytes by remember { mutableStateOf(0L) }
    var backupConflicts by rememberSaveable(stateSaver = backupConflictsSaver) {
        mutableStateOf<List<BackupConflict>?>(null)
    }
    var pendingImport by rememberSaveable(stateSaver = backupDataSaver) {
        mutableStateOf<BackupData?>(null)
    }
    // Tiles staged from an imported backup, waiting for the
    // user to confirm the import. Nothing is written to the
    // live cache until applyImport runs — cancelling the
    // conflict dialog must leave the cache untouched
    // (v1.0.7 F1). Held as a path string (v1.0.37 F1): a
    // File cannot survive a rotation, and losing it meant
    // confirming the import brought the data but silently
    // skipped the tiles.
    var pendingTilesPath by rememberSaveable { mutableStateOf<String?>(null) }
    // One import at a time (v1.1.30 F1): two overlapping
    // imports each stage tiles in their own dir (v1.1.11
    // F2), then both write pendingTilesPath / pendingImport
    // / backupConflicts on Main — the second overwrites
    // the first, whose data is silently dropped and whose
    // staged dir is never deleted. A plain AtomicBoolean,
    // not saveable state: a rotation mid-import must not
    // resurrect a stale "running" flag.
    val importInFlight = remember { AtomicBoolean(false) }
    val ioScope = rememberCoroutineScope()

    /**
     * Cache size, off the main thread (v1.0.16 F1): the tile
     * cache is a full recursive walk, and it used to run
     * during composition, on entering the backup page, and
     * after every import — freezing the page on a full
     * cache. One scan refreshes both displays.
     */
    fun refreshCacheSize() {
        ioScope.launch(Dispatchers.IO) {
            val bytes = dirSizeBytes(osmdroidCacheDir(context))
            withContext(Dispatchers.Main) {
                cacheMb = formatCacheMb(bytes)
                backupCacheBytes = bytes
            }
        }
    }

    // The timer count can change on the timer pages, so
    // refresh it every time the settings page changes.
    LaunchedEffect(sub) {
        refreshCacheSize()
        if (sub == SUB_BACKUP) {
            backupDataBytes = buildBackupJson(collectBackupData(prefs))
                .toByteArray(Charsets.UTF_8).size.toLong()
        }
        timerCount = prefs.timers().size
        defaultAutoStop = prefs.defaultAutoStopMinutes
        offlineSummary = offlineSummaryText(context, prefs)
        autoResume = prefs.autoResumeOnBoot
        batteryWhitelisted = isBatteryWhitelisted(context)
        feedRunning = MockService.isRunning
        exactAlarmOk = canScheduleExactAlarms(context)
        // The overlay permission can be granted in the
        // system page and back, so re-read it on entry.
        overlayGranted = canDrawOverlays(context)
        floatBallEnabled = prefs.floatBallEnabled
        ballError = prefs.floatBallLastError
        // The speed / dwell capsules keep their own index
        // state: re-derive it from the reloaded disguise, or
        // the capsules show the old selection after the marks
        // page changed the same knobs. But only when the
        // reloaded disguise actually changed (v1.0.65 F1):
        // this effect also re-runs on a rotation and on
        // every sub-page switch, and an unconditional
        // re-derive wiped a custom speed / dwell the user
        // had typed but not confirmed yet — the saveable
        // text survived the turn, then the effect
        // overwrote it with the old applied value and
        // flipped the capsule back.
        val freshDisguise = prefs.disguiseSettings()
        if (freshDisguise != disguise) {
            disguise = freshDisguise
            syncDisguiseIndices(freshDisguise)
        }
    }

    // The ball can fail while this page is already open
    // (a retry in the background service writes a new
    // reason): without a resume refresh the user would
    // have to leave and re-enter to see it (v1.0.9 ball
    // follow-up). Same pattern as MapScreen.
    val settingsActivity = context as? ComponentActivity
    DisposableEffect(settingsActivity) {
        val lifecycle = settingsActivity?.lifecycle
            ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = canDrawOverlays(context)
                floatBallEnabled = prefs.floatBallEnabled
                ballError = prefs.floatBallLastError
                // The battery whitelist, the running state
                // and the exact-alarm grant can all change
                // in a system page and back (v1.0.22 F1):
                // re-read them here, or the rows keep
                // saying "not granted" until the page is
                // left and re-entered.
                batteryWhitelisted = isBatteryWhitelisted(context)
                feedRunning = MockService.isRunning
                exactAlarmOk = canScheduleExactAlarms(context)
                // Audit (v1.0.11 F4): settle the rows the
                // three settings-page buttons above left
                // pending, from the live state just read.
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_OVERLAY, overlayGranted
                )
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_BATTERY, isBatteryWhitelisted(context)
                )
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_EXACT_ALARM, canScheduleExactAlarms(context)
                )
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun toastText(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun applyDisguise(next: DisguiseSettings) {
        disguise = next
        prefs.saveDisguiseSettings(next)
    }

    /**
     * Move staged tiles into the live cache, if any
     * (v1.0.15 F3). The old code did this on the main
     * thread: a backup carrying tiles can be hundreds
     * of MB, so the import froze the screen — and a
     * failure mid-copy crashed the app after the live
     * cache was already deleted. Now the move runs on
     * Dispatchers.IO, staged -> temp dir first, then a
     * swap, so a failed copy leaves the live cache
     * untouched and only says so with a toast. The
     * temp and backup dirs sit next to the live cache
     * (same parent), so the renames never cross a
     * filesystem boundary.
     *
     * The [states] are the imported backup's offline
     * rows (v1.0.63 F1): they are written only here,
     * after the swap lands — the rows must describe
     * the tiles that are actually on disk. No staged
     * tiles means no swap and no write; a failed swap
     * restores the old cache, so the old rows stay
     * right too.
     */
    fun applyPendingTiles(states: List<OfflinePackageState>) {
        val staged = pendingTilesPath?.let { File(it) } ?: return
        pendingTilesPath = null
        ioScope.launch(Dispatchers.IO) {
            // Only this call may clear the swap flag (v1.1.0
            // F1): the gate below can now bail because
            // ANOTHER swap raised it, and the finally must
            // not clear a flag this call never raised — or
            // a third swap would walk straight through the
            // open gate while the first is still copying.
            var raisedFlag = false
            try {
                if (staged.exists() && staged.listFiles()?.isNotEmpty() == true) {
                    if (!canStartTileSwap(
                            OfflineDownloadService.currentJob,
                            OfflineDownloadService.deletingJob,
                            OfflineDownloadService.tilesSwapping
                        )
                    ) {
                        // A download, a delete, or another
                        // import's swap is running: swapping
                        // the live cache under any of them
                        // mixes the two trees (v1.0.81 F1 /
                        // v1.1.0 F1). The download keeps
                        // writing into the imported tree
                        // while its pre-swap tiles are
                        // deleted with the old tree, and its
                        // final row still claims the pack
                        // complete; a delete eats the
                        // just-imported tiles by path; a
                        // second swap deletes the shared tmp
                        // dir this swap is still copying
                        // into, and the first copy never
                        // revisits the files it already
                        // wrote. Skip the tiles this time —
                        // the data part of the import
                        // already landed, and the local rows
                        // stay true to the tiles actually on
                        // disk (v1.0.63 F1). Checked here,
                        // after the (slow) read of the zip,
                        // not at the call site: a job can
                        // start while the zip is read, and
                        // skipping here still saves the live
                        // tree it just wrote into. The
                        // finally below still clears the
                        // staged temp dir.
                        withContext(Dispatchers.Main) {
                            toast(R.string.backup_import_tiles_busy)
                        }
                        return@launch
                    }
                    val target = osmdroidCacheDir(context)
                    val tmpTarget = File(context.filesDir, "osmdroid-import-tmp")
                    val backupTarget = File(context.filesDir, "osmdroid-import-backup")
                    // Raise the swap flag BEFORE the slow
                    // copy (v1.1.0 F1): the flag is the
                    // only thing a second import checks at
                    // its gate, and two swaps share one tmp
                    // dir — the second one's delete would
                    // wipe the first copy's half-written
                    // tree. A download or an export that
                    // starts while the copy runs is refused
                    // at its own door the same way, with
                    // the same busy toast. The flag is
                    // cleared in the finally below, on
                    // every path out of here.
                    OfflineDownloadService.tilesSwapping = true
                    raisedFlag = true
                    tmpTarget.deleteRecursively()
                    backupTarget.deleteRecursively()
                    staged.copyRecursively(tmpTarget)
                    // The gate above ran before this slow copy
                    // (v1.0.81 F1): a download or a delete can
                    // have started while it ran, and the service
                    // has no idea a swap is coming. The flag
                    // went up before the copy, so a job that
                    // started after it is refused at the
                    // service door — only one that started
                    // before the flag is caught by this
                    // re-check (v1.0.89 F1). An export that
                    // started walking the tree while the copy
                    // ran is caught the same way.
                    if (OfflineDownloadService.currentJob != null ||
                        OfflineDownloadService.deletingJob != null ||
                        OfflineDownloadService.tilesExporting
                    ) {
                        // A job that started during the copy, or
                        // an export that started walking the tree
                        // while the copy ran: renaming now would
                        // pull the tree out from under either of
                        // them. The live cache stays untouched,
                        // the data part of the import already
                        // landed, and the user can import the
                        // tiles again once the tree is quiet.
                        OfflineDownloadService.tilesSwapping = false
                        tmpTarget.deleteRecursively()
                        withContext(Dispatchers.Main) {
                            toast(R.string.backup_import_tiles_busy)
                        }
                        return@launch
                    }
                    if (target.exists() && !target.renameTo(backupTarget)) {
                        throw IllegalStateException("tile swap failed")
                    }
                    if (!tmpTarget.renameTo(target)) {
                        // Put the old cache back: the toast
                        // below promises it is untouched.
                        backupTarget.renameTo(target)
                        throw IllegalStateException("tile swap failed")
                    }
                    backupTarget.deleteRecursively()
                    // The swap landed: the cache is now
                    // exactly the zip's tiles, so the rows
                    // are the zip's rows (v1.0.63 F1). An
                    // old backup carries no rows, so this
                    // clears them — honest, instead of
                    // leaving rows that claim packs whose
                    // tiles were just swapped away.
                    prefs.saveOfflineStates(states)
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    toast(R.string.backup_import_failed)
                }
            } finally {
                // The swap flag (v1.0.89 F1) is cleared on
                // every path out where this call raised it
                // — landed, skipped, or failed — or no
                // download could ever start again until the
                // process died. A call that bailed at the
                // gate never raised it, so it must not
                // clear another swap's flag (v1.1.0 F1).
                if (raisedFlag) OfflineDownloadService.tilesSwapping = false
                staged.deleteRecursively()
                // Already on IO here: scan the (possibly new)
                // cache on this thread, only the assignment
                // goes back to Main (v1.0.16 F1).
                val bytes = dirSizeBytes(osmdroidCacheDir(context))
                withContext(Dispatchers.Main) {
                    cacheMb = formatCacheMb(bytes)
                    backupCacheBytes = bytes
                }
            }
        }
    }

    /** Drop staged tiles without applying them (import cancelled). */
    fun discardPendingTiles() {
        val staged = pendingTilesPath?.let { File(it) } ?: return
        pendingTilesPath = null
        // Deleting staged tiles can also be hundreds of
        // MB — off the main thread too (v1.0.15 F3).
        ioScope.launch(Dispatchers.IO) {
            staged.deleteRecursively()
        }
    }

    /** Merge an imported backup in, then refresh what this page shows. */
    fun applyImport(incoming: BackupData, overwrite: Boolean) {
        val (merged, counts) = mergeBackup(collectBackupData(prefs), incoming, overwrite)
        val oldLanguage = prefs.language
        applyBackupData(prefs, merged)
        // The imported timers are only a list in prefs
        // until they are scheduled (v1.0.54 F1): without
        // this, an imported timer would sit in the list
        // with its switch on and never fire, until the
        // user edits any timer and persist() re-arms them
        // as a side effect. Switch off expired one-offs
        // first, or their switches would stay on for a
        // timer that can never fire; scheduleAll also
        // cancels the alarms of timers the import removed.
        disableExpiredOneOffTimers(context)
        TimerScheduler.scheduleAll(context)
        // The import is confirmed now: only here do the
        // staged tiles move into the live cache — and the
        // imported offline rows land with them (v1.0.63
        // F1), only if the swap succeeds.
        applyPendingTiles(merged.offlineStates)
        language = prefs.language
        tileLayer = prefs.tileLayer
        interval = prefs.intervalSeconds
        hapticsEnabled = prefs.hapticsEnabled
        defaultAutoStop = prefs.defaultAutoStopMinutes
        autoResume = prefs.autoResumeOnBoot
        // An imported backup can carry a different
        // disguise (v1.0.65 F1): the effect above no
        // longer re-derives unconditionally, so sync the
        // capsule indices here, or the disguise page
        // would keep showing the pre-import selection.
        val importedDisguise = prefs.disguiseSettings()
        disguise = importedDisguise
        syncDisguiseIndices(importedDisguise)
        // The tile swap (if any) is still moving in the
        // background: refresh the cache size async instead
        // of scanning the whole tree on the main thread
        // here (v1.0.16 F1).
        refreshCacheSize()
        backupDataBytes = buildBackupJson(collectBackupData(prefs))
            .toByteArray(Charsets.UTF_8).size.toLong()
        if (oldLanguage != prefs.language) onLanguageChanged()
        val total = counts.favorites + counts.history + counts.routes +
            counts.templates + counts.walkConfigs + counts.timers
        toastText(context.getString(R.string.backup_imported, total))
    }

    /** Read a backup zip: data first, then tiles if the zip carries any. */
    fun importBackup(uri: Uri) {
        // One import at a time (v1.1.30 F1): this runs on
        // Main from the picker callback, so the
        // compareAndSet is the gate — a second tap while
        // the first import is still reading the zip only
        // gets a toast, never a second import.
        if (!importInFlight.compareAndSet(false, true)) {
            toast(R.string.backup_import_busy)
            return
        }
        ioScope.launch(Dispatchers.IO) {
            // Tiles are only staged in a temp dir here; they
            // move into the live cache in applyImport, after
            // the user confirms — cancelling the conflict
            // dialog must change nothing at all (v1.0.7 F1).
            // One staging dir per import (v1.1.11 F2): two
            // imports used to share one dir, so the second
            // import's delete-and-restage could wipe the
            // first import's staged tiles while
            // applyPendingTiles was still copying them —
            // the swap then landed a tree with missing (or
            // mixed) tiles under rows claiming the packs
            // complete, the v1.1.0 F1 failure through the
            // staging dir instead of the swap tmp dir. A
            // unique dir per import means a second import
            // never touches the first one's staged files;
            // pendingTilesPath already carries the path, and
            // the cancel / exception paths delete exactly
            // this dir.
            val tmp = File(context.cacheDir, "txspot-import-tiles-${System.nanoTime()}")
            try {
                val json = context.contentResolver.openInputStream(uri)?.use { input ->
                    readBackupZip(input, null)
                }
                val incoming = json?.let { parseBackupJson(it) }
                if (incoming == null) {
                    withContext(Dispatchers.Main) { toast(R.string.backup_bad_file) }
                    return@launch
                }
                // Second pass, into a temp dir: a zip with tiles
                // stages them, a zip without tiles stages
                // nothing — the live cache is never touched here.
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.deleteRecursively()
                    readBackupZip(input, tmp)
                }
                val staged =
                    if (tmp.exists() && tmp.listFiles()?.isNotEmpty() == true) tmp else null
                if (staged == null) tmp.deleteRecursively()
                val conflicts = findConflicts(collectBackupData(prefs), incoming)
                withContext(Dispatchers.Main) {
                    pendingTilesPath = staged?.absolutePath
                    if (conflicts.isEmpty()) {
                        applyImport(incoming, overwrite = true)
                    } else {
                        pendingImport = incoming
                        backupConflicts = conflicts
                    }
                }
            } catch (_: Exception) {
                tmp.deleteRecursively()
                withContext(Dispatchers.Main) {
                    discardPendingTiles()
                    toast(R.string.backup_bad_file)
                }
            }
        }.invokeOnCompletion { importInFlight.set(false) }
    }

    /** Write the backup zip to the document the user picked. */
    fun exportBackup(uri: Uri) {
        ioScope.launch(Dispatchers.IO) {
            // A download writing tiles straight to their
            // final paths while the export walks the cache
            // would land half a tile in the zip (v1.0.89
            // F2) — and the rows were snapshotted before
            // the walk, so a download finishing mid-export
            // unpairs rows and tiles too. Raise the flag
            // FIRST, then re-check: a job that started
            // before the flag is caught here, one that
            // comes after it is refused at the service door.
            // A swap already renaming is caught the same
            // way. Only this call may clear the flag in the
            // finally below (v1.1.11 F1, same ownership
            // rule as the swap flag in applyPendingTiles,
            // v1.1.0 F1): the export button has no busy
            // state and a tile export takes seconds, so two
            // exports can overlap — the second one's
            // finally used to clear the flag while the first
            // was still walking the tree, letting a download
            // start mid-walk and land a half-written tile
            // in the first zip.
            var carryTiles = backupIncludeCache
            var tilesSkipped = false
            var raisedFlag = false
            try {
                if (carryTiles) {
                    if (OfflineDownloadService.tilesExporting) {
                        // Another export is already walking
                        // the tree: export the data only, the
                        // same "tiles this time" shape as the
                        // busy skip below.
                        carryTiles = false
                        tilesSkipped = true
                    } else {
                        OfflineDownloadService.tilesExporting = true
                        raisedFlag = true
                        if (!canCarryTilesInExport(
                            OfflineDownloadService.currentJob,
                            OfflineDownloadService.deletingJob,
                            OfflineDownloadService.tilesSwapping
                        )
                        ) {
                            // The cache is busy: export the data
                            // only, the same "tiles this time"
                            // shape as the import busy skip
                            // (v1.0.81 F1). The data is the part
                            // that cannot be re-downloaded.
                            OfflineDownloadService.tilesExporting = false
                            raisedFlag = false
                            carryTiles = false
                            tilesSkipped = true
                        }
                    }
                }
                val json = buildBackupJson(
                    collectBackupData(prefs).copy(exportedAt = System.currentTimeMillis())
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writeBackupZip(
                        out, json,
                        if (carryTiles) osmdroidCacheDir(context) else null
                    )
                } ?: throw IllegalStateException("no output stream")
                withContext(Dispatchers.Main) {
                    toast(R.string.backup_exported)
                    if (tilesSkipped) toast(R.string.backup_export_tiles_busy)
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) { toast(R.string.backup_export_failed) }
            } finally {
                // Only clear a flag this call raised
                // (v1.1.11 F1): a second export that found
                // the flag already up — or that bailed at the
                // busy check — must not clear the first
                // export's flag while it is still walking.
                if (raisedFlag) OfflineDownloadService.tilesExporting = false
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) importBackup(uri)
    }

    /** Check GitHub Releases for a newer version. Never fails silently. */
    fun checkUpdate() {
        if (updateChecking) return
        updateChecking = true
        updateCheckPending = true
        ioScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { fetchLatestRelease() }
                val release = result.getOrNull()
                if (release != null) {
                    if (isNewerVersion(release.tag, BuildConfig.VERSION_NAME)) {
                        // The redirect only carries the tag:
                        // one API call fetches the changelog
                        // for the dialog, only now that an
                        // update really exists. If that call
                        // is rate-limited the update is still
                        // real — the dialog says so, and the
                        // notes just say they could not load.
                        val notes = withContext(Dispatchers.IO) {
                            fetchReleaseNotes(release.tag)
                        }
                        val full = notes.getOrNull()
                        updateDialog = if (full != null) {
                            full
                        } else {
                            release.copy(
                                notesFailure = notes.exceptionOrNull()
                                    as? UpdateCheckFailure
                            )
                        }
                    } else {
                        toast(R.string.update_latest)
                    }
                } else {
                    // Say the real reason, not one blanket
                    // line: no network, a timeout, GitHub's
                    // own error (rate limit above all — the
                    // check itself no longer eats API quota,
                    // but a shared outgoing IP can still be
                    // over the limit) and a bad response are
                    // four different problems.
                    when (val failure = result.exceptionOrNull()) {
                        is UpdateCheckFailure.RateLimited ->
                            toast(R.string.update_check_rate_limit)
                        is UpdateCheckFailure.HttpStatus ->
                            if (isRateLimitMessage(failure.githubMessage)) {
                                toast(R.string.update_check_rate_limit)
                            } else {
                                toastText(
                                    context.getString(
                                        R.string.update_check_github, failure.code
                                    )
                                )
                            }
                        is UpdateCheckFailure.NoNetwork ->
                            toast(R.string.update_check_no_network)
                        is UpdateCheckFailure.Timeout ->
                            toast(R.string.update_check_timeout)
                        else -> toast(R.string.update_check_failed)
                    }
                }
            } finally {
                // Reset even when the check is cancelled
                // mid-flight (leaving Settings while it runs):
                // without this the flags stick and later taps
                // silently do nothing.
                updateChecking = false
                updateCheckPending = false
            }
        }
    }

    // A check killed by a rotation must not vanish
    // silently (v1.0.39 F2): the pending flag survives
    // the turn, and this effect re-runs the check in
    // the new composition. Placed after checkUpdate:
    // a local function must be declared before any
    // lambda that calls it.
    LaunchedEffect(updateCheckPending) {
        if (updateCheckPending && !updateChecking) checkUpdate()
    }

    // System back: a sub-page goes back to the settings list,
    // the list itself goes back to the map.
    BackHandler {
        if (sub != SUB_MAIN) sub = SUB_MAIN else onBack()
    }

    val goBack: () -> Unit = {
        if (sub != SUB_MAIN) sub = SUB_MAIN else onBack()
    }

    SwipeBackPage(onBack = goBack) {
        SharedTransitionLayout {
            AnimatedContent(
                targetState = sub,
                transitionSpec = {
                    (fadeIn(
                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                    ) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                    )).togetherWith(
                        fadeOut(animationSpec = tween(200)) +
                            scaleOut(
                                targetScale = 0.96f,
                                animationSpec = tween(200)
                            )
                    )
                },
                label = "settings-sub"
            ) { targetSub ->
                when (targetSub) {
            SUB_LANGUAGE -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-language"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.language),
                onBack = { sub = SUB_MAIN }
            ) {
                // v1.1.39: the three-way capsule is now a radio
                // list — one row per shipped language, in its
                // own name, plus "follow the system" on top.
                // Tapping a row applies it at once.
                LanguageRadioRow(
                    label = stringResource(R.string.language_system),
                    selected = language == Prefs.LANGUAGE_SYSTEM,
                    onSelect = {
                        language = Prefs.LANGUAGE_SYSTEM
                        prefs.language = language
                        onLanguageChanged()
                    }
                )
                for (appLanguage in APP_LANGUAGES) {
                    LanguageRadioRow(
                        label = appLanguage.autonym,
                        selected = language == appLanguage.code,
                        onSelect = {
                            language = appLanguage.code
                            prefs.language = language
                            onLanguageChanged()
                        }
                    )
                }
                SubNote(stringResource(R.string.language_note))
            }
            SUB_LAYER -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-layer"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.map_layer),
                onBack = { sub = SUB_MAIN }
            ) {
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.layer_standard) to (tileLayer == Prefs.LAYER_OSM),
                        stringResource(R.string.layer_satellite) to (tileLayer == Prefs.LAYER_ESRI)
                    ),
                    onSelect = { index ->
                        tileLayer = if (index == 0) Prefs.LAYER_OSM else Prefs.LAYER_ESRI
                        prefs.tileLayer = tileLayer
                    }
                )
                SubNote(stringResource(R.string.layer_note))
            }
            SUB_MOCK -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-mock"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.mock_settings),
                onBack = { sub = SUB_MAIN }
            ) {
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.interval_5s) to (interval == 5),
                        stringResource(R.string.interval_10s) to (interval == 10)
                    ),
                    onSelect = { index ->
                        interval = if (index == 0) 5 else 10
                        prefs.intervalSeconds = interval
                    }
                )
                SubNote(stringResource(R.string.interval_note))
                Text(
                    text = stringResource(R.string.default_auto_stop),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.auto_stop_none) to (defaultAutoStop == 0),
                        "5" to (defaultAutoStop == 5),
                        "10" to (defaultAutoStop == 10)
                    ),
                    onSelect = { index ->
                        defaultAutoStop = when (index) {
                            0 -> 0
                            1 -> 5
                            else -> 10
                        }
                        prefs.defaultAutoStopMinutes = defaultAutoStop
                    }
                )
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        "30" to (defaultAutoStop == 30),
                        "60" to (defaultAutoStop == 60)
                    ),
                    onSelect = { index ->
                        defaultAutoStop = if (index == 0) 30 else 60
                        prefs.defaultAutoStopMinutes = defaultAutoStop
                    }
                )
                SubNote(stringResource(R.string.default_auto_stop_note))
            }
            SUB_TIMER -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-timer"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.timer),
                onBack = { sub = SUB_MAIN }
            ) {
                val exactOk = exactAlarmOk
                Text(
                    text = if (exactOk) {
                        stringResource(R.string.exact_alarm_granted)
                    } else {
                        stringResource(R.string.exact_alarm_not_granted)
                    },
                    style = MaterialTheme.typography.bodyLarge
                )
                SubNote(stringResource(R.string.exact_alarm_note))
                Spacer(Modifier.height(12.dp))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Button(
                        onClick = {
                            // Audit (v1.0.11 F4): the outcome
                            // is read back on resume — the
                            // settings page reports nothing.
                            prefs.recordPermissionRequest(
                                AUDIT_PERMISSION_EXACT_ALARM, null
                            )
                            // Guarded like the other "go to
                            // settings" buttons (v1.0.13 F1): a
                            // bare startActivity crashes with
                            // ActivityNotFoundException on a ROM
                            // that has no page for this action.
                            // And when no page opens, say so
                            // instead of going quiet (v1.0.15
                            // F2): a button that does nothing
                            // and says nothing looks broken.
                            try {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                                )
                                if (intent.resolveActivity(context.packageManager) != null) {
                                    context.startActivity(intent)
                                } else {
                                    toast(R.string.open_settings_failed)
                                }
                            } catch (_: Exception) {
                                toast(R.string.open_settings_failed)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.open_settings))
                    }
                } else {
                    SubNote(stringResource(R.string.exact_alarm_not_needed))
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.timers_summary, timerCount),
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onOpenTimers,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.go_to_timers))
                }
            }
            SUB_BACKGROUND -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-background"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.background_keep_alive),
                onBack = { sub = SUB_MAIN }
            ) {
                SubNote(stringResource(R.string.background_note))
                Text(
                    text = stringResource(R.string.background_auto_resume),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.background_on) to autoResume,
                        stringResource(R.string.background_off) to !autoResume
                    ),
                    onSelect = { index ->
                        autoResume = index == 0
                        prefs.autoResumeOnBoot = autoResume
                    }
                )
                SubNote(stringResource(R.string.background_auto_resume_note))
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.background_battery) + "：" +
                        stringResource(
                            if (batteryWhitelisted) {
                                R.string.background_battery_granted
                            } else {
                                R.string.background_battery_not_granted
                            }
                        ),
                    style = MaterialTheme.typography.bodyLarge
                )
                SubNote(stringResource(R.string.background_battery_note))
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        // Audit (v1.0.11 F4): pending until
                        // the live state is read back on resume.
                        prefs.recordPermissionRequest(
                            AUDIT_PERMISSION_BATTERY, null
                        )
                        try {
                            context.startActivity(batteryWhitelistIntent(context))
                        } catch (_: Exception) {
                            // A button that does nothing and
                            // says nothing looks broken
                            // (v1.0.15 F2).
                            toast(R.string.open_settings_failed)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.background_battery_open))
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.background_status) + "：" +
                        stringResource(
                            if (feedRunning) {
                                R.string.background_running
                            } else {
                                R.string.background_not_running
                            }
                        ),
                    style = MaterialTheme.typography.bodyLarge
                )
                // Floating status ball (v1.0.7 F6): a dark
                // glass ball on the desktop while a feed is
                // running. Without the overlay permission
                // it simply does not show — no error, no
                // prompt, only this entry.
                Text(
                    text = stringResource(R.string.float_ball_title),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.background_on) to floatBallEnabled,
                        stringResource(R.string.background_off) to !floatBallEnabled
                    ),
                    onSelect = { index ->
                        floatBallEnabled = index == 0
                        prefs.floatBallEnabled = floatBallEnabled
                        if (floatBallEnabled) {
                            // Fresh attempt: an old failure
                            // note is stale.
                            prefs.floatBallLastError = ""
                            prefs.floatBallLastErrorAtMillis = 0L
                            ballError = ""
                        }
                        // v1.0.43 F1: poke the running service
                        // so the ball shows / hides at once
                        // instead of waiting for the next feed
                        // tick (up to 10 s on the 10 s single
                        // point interval). No feed running,
                        // refreshBall() sends nothing.
                        MockService.refreshBall(context)
                    }
                )
                SubNote(stringResource(R.string.float_ball_note))
                if (ballError.isNotBlank()) {
                    // A failed open used to switch the ball
                    // off and leave no trace; now the reason
                    // is shown here, and the switch stays
                    // as the user left it.
                    SubNote(stringResource(R.string.float_ball_error, ballError))
                }
                // v1.0.14 F2: the guide + button used to
                // appear only while a failure was recorded
                // — but Flyme's silent window block records
                // no failure at all, so the fix was
                // unreachable exactly when it was needed.
                // On a Meizu / Flyme phone, with the ball
                // on and the overlay permission granted,
                // show it always (with a line saying when
                // it matters). A recorded failure still
                // shows through the old vendor-hint path
                // below; there is no API to read whether
                // the "background pop-up" switch is on, so
                // nothing here pretends to know.
                val isMeizuPhone =
                    android.os.Build.MANUFACTURER.equals("meizu", ignoreCase = true) ||
                        android.os.Build.DISPLAY.contains("flyme", ignoreCase = true)
                val showPopupButton = if (ballError.isNotBlank()) {
                    // v1.0.9: on Meizu / Flyme any failure is
                    // most plausibly the "background pop-up"
                    // gate, which refuses the window without
                    // a SecurityException (or accepts it and
                    // never shows it) — so the hint is no
                    // longer limited to SecurityException.
                    shouldShowBallVendorHint(
                        ballError,
                        android.os.Build.MANUFACTURER,
                        android.os.Build.DISPLAY
                    )
                } else {
                    floatBallEnabled && overlayGranted && isMeizuPhone
                }
                if (showPopupButton) {
                    if (ballError.isBlank()) {
                        SubNote(stringResource(R.string.float_ball_popup_always))
                    } else {
                        SubNote(stringResource(R.string.float_ball_error_security))
                    }
                    // v1.0.12 F1: the hint alone left the
                    // user to dig through settings on
                    // their own — show the exact steps
                    // and a button that tries to jump
                    // straight to the Flyme permission
                    // page (private vendor intent first,
                    // public app-details page as the
                    // fallback; both guarded, and a toast
                    // when neither opens).
                    SubNote(stringResource(R.string.float_ball_popup_guide))
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (!openMeizuBackgroundPopupSettings(context)) {
                                toast(R.string.float_ball_popup_no_page)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.float_ball_open_popup))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(
                        if (overlayGranted) {
                            R.string.float_ball_permission_granted
                        } else {
                            R.string.float_ball_permission_missing
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                if (!overlayGranted) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            // Audit (v1.0.11 F4): pending
                            // until the live state is read
                            // back on resume.
                            prefs.recordPermissionRequest(
                                AUDIT_PERMISSION_OVERLAY, null
                            )
                            try {
                                context.startActivity(overlayPermissionIntent(context))
                            } catch (_: Exception) {
                                // A button that does nothing
                                // and says nothing looks broken
                                // (v1.0.15 F2).
                                toast(R.string.open_settings_failed)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.float_ball_open_permission))
                    }
                }
            }
            SUB_DISGUISE -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-disguise"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.disguise),
                onBack = { sub = SUB_MAIN }
            ) {
                SubNote(stringResource(R.string.disguise_note))
                DisguiseOptionRow(
                    labelRes = R.string.disguise_move_mode,
                    onHelp = { disguiseHelpTopic = "move" }
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.disguise_move_smooth) to (disguise.moveMode == MOVE_SMOOTH),
                        stringResource(R.string.disguise_move_jump) to (disguise.moveMode == MOVE_JUMP)
                    ),
                    onSelect = { index ->
                        applyDisguise(
                            disguise.copy(
                                moveMode = if (index == 0) MOVE_SMOOTH else MOVE_JUMP
                            )
                        )
                    }
                )
                SubNote(stringResource(R.string.disguise_move_mode_note))
                DisguiseOptionRow(
                    labelRes = R.string.disguise_jitter,
                    onHelp = { disguiseHelpTopic = "jitter" }
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.background_on) to disguise.jitterEnabled,
                        stringResource(R.string.background_off) to !disguise.jitterEnabled
                    ),
                    onSelect = { index ->
                        applyDisguise(disguise.copy(jitterEnabled = index == 0))
                    }
                )
                SubNote(stringResource(R.string.disguise_jitter_note))
                DisguiseOptionRow(
                    labelRes = R.string.disguise_jitter_level,
                    onHelp = { disguiseHelpTopic = "jitter_level" }
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.disguise_jitter_small) to (disguise.jitterLevel == JITTER_SMALL),
                        stringResource(R.string.disguise_jitter_medium) to (disguise.jitterLevel == JITTER_MEDIUM),
                        stringResource(R.string.disguise_jitter_large) to (disguise.jitterLevel == JITTER_LARGE)
                    ),
                    onSelect = { index ->
                        val level = when (index) {
                            1 -> JITTER_MEDIUM
                            2 -> JITTER_LARGE
                            else -> JITTER_SMALL
                        }
                        applyDisguise(disguise.copy(jitterLevel = level))
                    }
                )
                DisguiseOptionRow(
                    labelRes = R.string.disguise_dwell,
                    onHelp = { disguiseHelpTopic = "dwell" }
                )
                CapsuleRow(
                    options = listOf(
                        "0" to (disguiseDwellIndex == 0),
                        "5" to (disguiseDwellIndex == 1),
                        "10" to (disguiseDwellIndex == 2)
                    ),
                    onSelect = { index ->
                        disguiseDwellIndex = index
                        val seconds = when (index) {
                            0 -> 0
                            1 -> 5
                            else -> 10
                        }
                        applyDisguise(disguise.copy(dwellSeconds = seconds))
                    }
                )
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        "30" to (disguiseDwellIndex == 3),
                        stringResource(R.string.auto_stop_custom) to (disguiseDwellIndex == 4)
                    ),
                    onSelect = { index ->
                        disguiseDwellIndex = index + 3
                        if (index == 0) {
                            applyDisguise(disguise.copy(dwellSeconds = 30))
                        }
                    }
                )
                if (disguiseDwellIndex == 4) {
                    OutlinedTextField(
                        value = disguiseCustomDwellText,
                        onValueChange = {
                            disguiseCustomDwellText = it
                            disguiseCustomDwellError = false
                        },
                        label = { Text(stringResource(R.string.disguise_dwell_custom_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                    if (disguiseCustomDwellError) {
                        Text(
                            text = stringResource(R.string.disguise_dwell_invalid),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val seconds = disguiseCustomDwellText.toIntOrNull()
                                ?.takeIf { it in 1..300 }
                            if (seconds == null) {
                                disguiseCustomDwellError = true
                            } else {
                                applyDisguise(disguise.copy(dwellSeconds = seconds))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.confirm))
                    }
                }
                DisguiseOptionRow(
                    labelRes = R.string.route_speed,
                    onHelp = { disguiseHelpTopic = "speed" }
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.speed_walk) to (disguiseSpeedIndex == 0),
                        stringResource(R.string.speed_bike) to (disguiseSpeedIndex == 1)
                    ),
                    onSelect = { index ->
                        disguiseSpeedIndex = index
                        val mps = if (index == 0) SPEED_WALK_MPS else SPEED_BIKE_MPS
                        applyDisguise(disguise.copy(speedMps = mps))
                    }
                )
                Spacer(Modifier.height(8.dp))
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.speed_car) to (disguiseSpeedIndex == 2),
                        stringResource(R.string.speed_custom) to (disguiseSpeedIndex == 3)
                    ),
                    onSelect = { index ->
                        disguiseSpeedIndex = if (index == 0) 2 else 3
                        if (index == 0) {
                            applyDisguise(disguise.copy(speedMps = SPEED_CAR_MPS))
                        }
                    }
                )
                if (disguiseSpeedIndex == 3) {
                    OutlinedTextField(
                        value = disguiseCustomSpeedText,
                        onValueChange = {
                            disguiseCustomSpeedText = it
                            disguiseCustomSpeedError = false
                        },
                        label = { Text(stringResource(R.string.speed_custom_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                    if (disguiseCustomSpeedError) {
                        Text(
                            text = stringResource(R.string.speed_custom_invalid),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val mps = disguiseCustomSpeedText.toDoubleOrNull()
                                ?.takeIf { isValidSpeedMps(it) }
                            if (mps == null) {
                                disguiseCustomSpeedError = true
                            } else {
                                applyDisguise(disguise.copy(speedMps = mps))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.confirm))
                    }
                }
                DisguiseOptionRow(
                    labelRes = R.string.disguise_speed_jitter,
                    onHelp = { disguiseHelpTopic = "speed_jitter" }
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.background_on) to disguise.speedJitterEnabled,
                        stringResource(R.string.background_off) to !disguise.speedJitterEnabled
                    ),
                    onSelect = { index ->
                        applyDisguise(disguise.copy(speedJitterEnabled = index == 0))
                    }
                )
                SubNote(stringResource(R.string.disguise_speed_jitter_note))
                DisguiseOptionRow(
                    labelRes = R.string.route_end,
                    onHelp = { disguiseHelpTopic = "end" }
                )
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
                DisguiseOptionRow(
                    labelRes = R.string.disguise_corner_arc,
                    onHelp = { disguiseHelpTopic = "corner_arc" }
                )
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.background_on) to disguise.cornerArc,
                        stringResource(R.string.background_off) to !disguise.cornerArc
                    ),
                    onSelect = { index ->
                        applyDisguise(disguise.copy(cornerArc = index == 0))
                    }
                )
                SubNote(stringResource(R.string.disguise_corner_arc_note))
            }
            SUB_OFFLINE -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-offline"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.offline_title),
                onBack = { sub = SUB_MAIN }
            ) {
                OfflineContent(onPickRegion = onPickOfflineRegion)
            }
            SUB_PROTECTION -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-protection"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.protection_title),
                onBack = { sub = SUB_MAIN }
            ) {
                ProtectionContent()
            }
            SUB_ABOUT -> SubPage(
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-about"),
                    animatedVisibilityScope = this
                ),
                title = stringResource(R.string.about),
                onBack = { sub = SUB_MAIN }
            ) {
                InfoRow(
                    stringResource(R.string.version_current),
                    "v" + BuildConfig.VERSION_NAME
                )
                SettingsRow(
                    icon = Icons.Filled.SystemUpdate,
                    title = stringResource(R.string.update_check),
                    summary = if (updateChecking) {
                        stringResource(R.string.update_checking)
                    } else {
                        stringResource(R.string.update_check_summary)
                    },
                    onClick = { if (!updateChecking) checkUpdate() },
                    trailing = if (updateChecking) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    } else {
                        null
                    }
                )
                SettingsRow(
                    icon = Icons.Filled.History,
                    title = stringResource(R.string.changelog_title),
                    summary = stringResource(
                        R.string.changelog_summary,
                        BuildConfig.VERSION_NAME, CHANGELOG.size
                    ),
                    onClick = { sub = SUB_CHANGELOG }
                )
                InfoRow(stringResource(R.string.developer), "LZQ")
                InfoRow(
                    stringResource(R.string.repo_address),
                    "github.com/liyuzhou79-star/TXSpot",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                            as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                "repo",
                                "https://github.com/liyuzhou79-star/TXSpot"
                            )
                        )
                        toast(R.string.copied)
                    }
                )
                InfoRow(stringResource(R.string.license), "GPLv3")
                Text(
                    text = stringResource(R.string.about_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            SUB_BACKUP -> SubPage(
                title = stringResource(R.string.backup_title),
                onBack = { sub = SUB_MAIN },
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-backup"),
                    animatedVisibilityScope = this
                )
            ) {
                val totalBytes = backupDataBytes +
                    if (backupIncludeCache) backupCacheBytes else 0L
                Text(
                    text = stringResource(
                        R.string.backup_data_size, formatBackupSize(backupDataBytes)
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(
                        R.string.backup_cache_size, formatBackupSize(backupCacheBytes)
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = backupIncludeCache,
                        onCheckedChange = { backupIncludeCache = it }
                    )
                    Text(
                        text = stringResource(R.string.backup_include_cache),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Text(
                    text = stringResource(
                        R.string.backup_total, formatBackupSize(totalBytes)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        exportLauncher.launch(backupFileName(System.currentTimeMillis()))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.backup_export))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/zip")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.backup_import))
                }
                SubNote(stringResource(R.string.backup_note))
            }
            SUB_CHANGELOG -> SubPage(
                title = stringResource(R.string.changelog_title),
                onBack = { sub = SUB_MAIN },
                sharedBoundsModifier = Modifier.sharedBounds(
                    rememberSharedContentState(key = "settings-row-changelog"),
                    animatedVisibilityScope = this
                )
            ) {
                Text(
                    text = stringResource(R.string.changelog_current),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 8.dp)
                )
                ChangelogCard(entry = CHANGELOG.first(), expandedByDefault = true)
                Text(
                    text = stringResource(R.string.changelog_history),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 24.dp)
                )
                CHANGELOG.drop(1).forEach { entry ->
                    ChangelogCard(entry = entry, expandedByDefault = false)
                }
            }
            else -> SettingsMainPage(
                language = language,
                tileLayer = tileLayer,
                interval = interval,
                defaultAutoStop = defaultAutoStop,
                hapticsEnabled = hapticsEnabled,
                onHapticsChanged = {
                    hapticsEnabled = it
                    prefs.hapticsEnabled = it
                },
                timerCount = timerCount,
                autoResume = autoResume,
                disguise = disguise,
                offlineSummary = offlineSummary,
                scope = this,
                onBack = onBack,
                onOpen = { sub = it }
            )
                }
            }
        }
    }

    disguiseHelpTopic?.let { topic ->
        DisguiseHelpDialog(topic = topic, onDismiss = { disguiseHelpTopic = null })
    }

    updateDialog?.let { release ->
        AlertDialog(
            onDismissRequest = { updateDialog = null },
            title = {
                Text(stringResource(R.string.update_available_title, release.tag))
            },
            text = {
                if (release.body.isNotBlank()) {
                    Text(release.body.take(500))
                } else {
                    // The tag came from the redirect; the
                    // notes fetch failed, so say why instead
                    // of showing an empty box.
                    Text(
                        stringResource(
                            if (release.notesFailure is UpdateCheckFailure.RateLimited) {
                                R.string.update_notes_rate_limited
                            } else {
                                R.string.update_notes_unavailable
                            }
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    updateDialog = null
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))
                        )
                    } catch (_: Exception) {
                    }
                }) {
                    Text(stringResource(R.string.update_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { updateDialog = null }) {
                    Text(stringResource(R.string.update_later))
                }
            }
        )
    }

    val conflicts = backupConflicts
    val incoming = pendingImport
    if (conflicts != null && incoming != null) {
        AlertDialog(
            onDismissRequest = {
                // Cancelling changes nothing at all: the data
                // stays, and the staged tiles go away with it.
                backupConflicts = null
                pendingImport = null
                discardPendingTiles()
            },
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.backup_import_conflict_note))
                    conflicts.forEach { conflict ->
                        Text(
                            text = "• ${conflict.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    backupConflicts = null
                    pendingImport = null
                    applyImport(incoming, overwrite = true)
                }) {
                    Text(stringResource(R.string.backup_overwrite_all))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    backupConflicts = null
                    pendingImport = null
                    applyImport(incoming, overwrite = false)
                }) {
                    Text(stringResource(R.string.backup_skip_all))
                }
            }
        )
    }
}

// An extension on SharedTransitionScope on purpose: the
// rows call Modifier.sharedBounds, which only resolves
// inside that scope. A plain @Composable body does not
// have the receiver, and the build fails.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.SettingsMainPage(
    language: String,
    tileLayer: String,
    interval: Int,
    defaultAutoStop: Int,
    hapticsEnabled: Boolean,
    onHapticsChanged: (Boolean) -> Unit,
    timerCount: Int,
    autoResume: Boolean,
    disguise: DisguiseSettings,
    offlineSummary: String,
    scope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onOpen: (String) -> Unit
) {
    val context = LocalContext.current
    val languageSummary = languageAutonym(language)
        ?: stringResource(R.string.language_system)
    val layerSummary = if (tileLayer == Prefs.LAYER_OSM) {
        stringResource(R.string.layer_standard)
    } else {
        stringResource(R.string.layer_satellite)
    }
    val intervalSummary = if (interval == 5) {
        stringResource(R.string.interval_5s)
    } else {
        stringResource(R.string.interval_10s)
    }
    val autoStopSummary = if (defaultAutoStop == 0) {
        stringResource(R.string.auto_stop_none)
    } else {
        stringResource(R.string.status_auto_stop, defaultAutoStop)
    }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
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
                .padding(horizontal = 24.dp)
        ) {
            item {
                SettingsGroupHeader(stringResource(R.string.settings_group_map))
                SettingsRow(
                    icon = Icons.Filled.Layers,
                    title = stringResource(R.string.map_layer),
                    summary = layerSummary,
                    onClick = { onOpen(SUB_LAYER) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-layer"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsRow(
                    icon = Icons.Filled.Download,
                    title = stringResource(R.string.offline_title),
                    summary = offlineSummary,
                    onClick = { onOpen(SUB_OFFLINE) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-offline"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsGroupHeader(stringResource(R.string.settings_group_mock))
                SettingsRow(
                    icon = Icons.Filled.Timer,
                    title = stringResource(R.string.mock_settings),
                    summary = stringResource(
                        R.string.mock_settings_summary,
                        intervalSummary, autoStopSummary
                    ),
                    onClick = { onOpen(SUB_MOCK) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-mock"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsRow(
                    icon = Icons.Filled.AutoFixHigh,
                    title = stringResource(R.string.disguise),
                    summary = disguiseSummaryText(disguise),
                    onClick = { onOpen(SUB_DISGUISE) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-disguise"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.timer),
                    summary = stringResource(R.string.timers_summary, timerCount),
                    onClick = { onOpen(SUB_TIMER) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-timer"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsGroupHeader(stringResource(R.string.settings_group_background))
                SettingsRow(
                    icon = Icons.Filled.BatteryFull,
                    title = stringResource(R.string.background_keep_alive),
                    summary = stringResource(
                        R.string.background_summary,
                        stringResource(
                            if (autoResume) {
                                R.string.background_on
                            } else {
                                R.string.background_off
                            }
                        )
                    ),
                    onClick = { onOpen(SUB_BACKGROUND) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-background"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsGroupHeader(stringResource(R.string.settings_group_general))
                SettingsRow(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.language),
                    summary = languageSummary,
                    onClick = { onOpen(SUB_LANGUAGE) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-language"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsSwitchRow(
                    icon = Icons.Filled.Vibration,
                    title = stringResource(R.string.haptics_title),
                    summary = stringResource(R.string.haptics_summary),
                    checked = hapticsEnabled,
                    onCheckedChange = onHapticsChanged,
                    onTestClick = {
                        hapticTest(context)
                        Toast.makeText(
                            context,
                            context.getString(R.string.haptics_tested),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                SettingsGroupHeader(stringResource(R.string.settings_group_data))
                SettingsRow(
                    icon = Icons.Filled.Save,
                    title = stringResource(R.string.backup_title),
                    summary = stringResource(R.string.backup_summary),
                    onClick = { onOpen(SUB_BACKUP) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-backup"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsRow(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.about),
                    summary = stringResource(R.string.about_intro),
                    onClick = { onOpen(SUB_ABOUT) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-about"),
                        animatedVisibilityScope = scope
                    )
                )
                SettingsGroupHeader(stringResource(R.string.settings_group_security))
                SettingsRow(
                    icon = Icons.Filled.Lock,
                    title = stringResource(R.string.protection_title),
                    summary = stringResource(R.string.protection_summary),
                    onClick = { onOpen(SUB_PROTECTION) },
                    modifier = Modifier.sharedBounds(
                        rememberSharedContentState(key = "settings-row-protection"),
                        animatedVisibilityScope = scope
                    )
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** One group header on the settings list. */
@Composable
private fun SettingsGroupHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
    )
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubPage(
    title: String,
    onBack: () -> Unit,
    sharedBoundsModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        modifier = sharedBoundsModifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(title) },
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
                .padding(horizontal = 24.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.padding(vertical = 16.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * One row of pill segmented buttons. Exactly one segment is
 * selected; tapping another applies it immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapsuleRow(
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit
) {
    val context = LocalContext.current
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth()
    ) {
        options.forEachIndexed { index, (label, selected) ->
            SegmentedButton(
                selected = selected,
                onClick = {
                    hapticClick(context)
                    onSelect(index)
                },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = options.size
                )
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * One row in the language picker (v1.1.39): an official M3
 * RadioButton plus the language's own name. The whole row
 * is tappable; tapping applies the language at once.
 */
@Composable
fun LanguageRadioRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                hapticClick(context)
                onSelect()
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = {
                hapticClick(context)
                onSelect()
            }
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
fun SubNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp)
    )
}

@Composable
fun InfoRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * One disguise option label with its "?" help button. The
 * button opens a dialog that says how to pick it, what
 * amounts to use, and the trade-offs — the key line in the
 * theme accent colour.
 */
@Composable
private fun DisguiseOptionRow(
    labelRes: Int,
    onHelp: () -> Unit,
    topPadding: Dp = 24.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPadding, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f)
        )
        PressIconButton(onClick = onHelp) {
            Icon(
                Icons.Filled.HelpOutline,
                contentDescription = stringResource(R.string.disguise_help)
            )
        }
    }
}

/** A settings row with a switch instead of a chevron. */
@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onTestClick: (() -> Unit)? = null
) {
    // Read the context here, at composition time — the
    // switch callback runs later, outside composition.
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onTestClick != null) {
            TextButton(onClick = {
                hapticClick(context)
                onTestClick()
            }) {
                Text(stringResource(R.string.haptics_test_button))
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                hapticClick(context)
                onCheckedChange(it)
            }
        )
    }
}

/**
 * The "?" dialog for one disguise option: one key line in
 * the accent colour, then how to pick it, what amounts to
 * use, and the trade-offs. Scrollable — the text is long.
 */
@Composable
private fun DisguiseHelpDialog(topic: String, onDismiss: () -> Unit) {
    val titleRes = when (topic) {
        "move" -> R.string.disguise_help_move_title
        "jitter" -> R.string.disguise_help_jitter_title
        "jitter_level" -> R.string.disguise_help_jitter_level_title
        "dwell" -> R.string.disguise_help_dwell_title
        "speed" -> R.string.disguise_help_speed_title
        "speed_jitter" -> R.string.disguise_help_speed_jitter_title
        "end" -> R.string.disguise_help_end_title
        else -> R.string.disguise_help_corner_arc_title
    }
    val keyRes = when (topic) {
        "move" -> R.string.disguise_help_move_key
        "jitter" -> R.string.disguise_help_jitter_key
        "jitter_level" -> R.string.disguise_help_jitter_level_key
        "dwell" -> R.string.disguise_help_dwell_key
        "speed" -> R.string.disguise_help_speed_key
        "speed_jitter" -> R.string.disguise_help_speed_jitter_key
        "end" -> R.string.disguise_help_end_key
        else -> R.string.disguise_help_corner_arc_key
    }
    val bodyRes = when (topic) {
        "move" -> R.string.disguise_help_move_body
        "jitter" -> R.string.disguise_help_jitter_body
        "jitter_level" -> R.string.disguise_help_jitter_level_body
        "dwell" -> R.string.disguise_help_dwell_body
        "speed" -> R.string.disguise_help_speed_body
        "speed_jitter" -> R.string.disguise_help_speed_jitter_body
        "end" -> R.string.disguise_help_end_body
        else -> R.string.disguise_help_corner_arc_body
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(keyRes),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(bodyRes),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        },
        confirmButton = {
            PressTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.confirm))
            }
        }
    )
}

/**
 * One version card in the changelog: tap to expand the
 * notes, tap again to collapse. The current version starts
 * open; older versions start closed.
 */
@Composable
fun ChangelogCard(entry: ChangelogEntry, expandedByDefault: Boolean) {
    var expanded by rememberSaveable { mutableStateOf(expandedByDefault) }
    val isZh = java.util.Locale.getDefault().language.startsWith("zh")
    val bullets = if (isZh) entry.zh else entry.en
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "v" + entry.version,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = entry.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    if (expanded) {
                        Icons.Filled.KeyboardArrowUp
                    } else {
                        Icons.Filled.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(240)),
                exit = shrinkVertically(
                    animationSpec = tween(200)
                ) + fadeOut(animationSpec = tween(200))
            ) {
                Column {
                    bullets.forEach { bullet ->
                        Text(
                            text = "• $bullet",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
