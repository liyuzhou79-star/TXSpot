package com.txspot.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/** Tile-cache folder size, in MB with one decimal. Pure, unit-tested. */
fun formatCacheMb(bytes: Long): String =
    String.format(java.util.Locale.US, "%.1f", bytes / 1024.0 / 1024.0)

fun dirSizeBytes(dir: File): Long {
    if (!dir.exists()) return 0
    if (dir.isFile) return dir.length()
    var total = 0L
    dir.listFiles()?.forEach { total += dirSizeBytes(it) }
    return total
}

fun osmdroidCacheDir(context: Context): File = File(context.filesDir, "osmdroid")

private const val SUB_MAIN = "main"
private const val SUB_LANGUAGE = "language"
private const val SUB_LAYER = "layer"
private const val SUB_INTERVAL = "interval"
private const val SUB_TIMER = "timer"
private const val SUB_BACKGROUND = "background"
private const val SUB_DISGUISE = "disguise"
private const val SUB_CACHE = "cache"
private const val SUB_ABOUT = "about"

/**
 * Settings, rebuilt as a list of rows that each open their own
 * sub-page. Options on a sub-page are pill segmented buttons,
 * never a bare switch or a dropdown. Cache and About have no
 * option to pick, so their sub-pages show the action and the
 * info instead of capsules.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLanguageChanged: () -> Unit,
    onOpenTimers: () -> Unit = {},
    openDisguise: Boolean = false
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var sub by remember(openDisguise) {
        mutableStateOf(if (openDisguise) SUB_DISGUISE else SUB_MAIN)
    }
    var language by remember { mutableStateOf(prefs.language) }
    var tileLayer by remember { mutableStateOf(prefs.tileLayer) }
    var interval by remember { mutableStateOf(prefs.intervalSeconds) }
    var hapticsEnabled by remember { mutableStateOf(prefs.hapticsEnabled) }
    var disguiseHelpTopic by remember { mutableStateOf<String?>(null) }
    var defaultAutoStop by remember { mutableStateOf(prefs.defaultAutoStopMinutes) }
    var timerCount by remember { mutableStateOf(prefs.timers().size) }
    var autoResume by remember { mutableStateOf(prefs.autoResumeOnBoot) }
    var batteryWhitelisted by remember { mutableStateOf(isBatteryWhitelisted(context)) }
    var feedRunning by remember { mutableStateOf(MockService.isRunning) }
    // Disguise knobs, shared with the marks page.
    var disguise by remember { mutableStateOf(prefs.disguiseSettings()) }
    var disguiseSpeedIndex by remember {
        mutableIntStateOf(
            when (disguise.speedMps) {
                SPEED_WALK_MPS -> 0
                SPEED_BIKE_MPS -> 1
                SPEED_CAR_MPS -> 2
                else -> 3
            }
        )
    }
    var disguiseCustomSpeedText by remember {
        mutableStateOf(if (disguiseSpeedIndex == 3) disguise.speedMps.toString() else "")
    }
    var disguiseCustomSpeedError by remember { mutableStateOf(false) }
    var disguiseDwellIndex by remember {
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
    var disguiseCustomDwellText by remember {
        mutableStateOf(if (disguiseDwellIndex == 4) disguise.dwellSeconds.toString() else "")
    }
    var disguiseCustomDwellError by remember { mutableStateOf(false) }
    var cacheMb by remember {
        mutableStateOf(formatCacheMb(dirSizeBytes(osmdroidCacheDir(context))))
    }

    // The timer count can change on the timer pages, so
    // refresh it every time the settings page changes.
    LaunchedEffect(sub) {
        timerCount = prefs.timers().size
        defaultAutoStop = prefs.defaultAutoStopMinutes
        autoResume = prefs.autoResumeOnBoot
        batteryWhitelisted = isBatteryWhitelisted(context)
        feedRunning = MockService.isRunning
        disguise = prefs.disguiseSettings()
        // The speed / dwell capsules keep their own index
        // state: re-derive it from the reloaded disguise, or
        // the capsules show the old selection after the marks
        // page changed the same knobs.
        disguiseSpeedIndex = when (disguise.speedMps) {
            SPEED_WALK_MPS -> 0
            SPEED_BIKE_MPS -> 1
            SPEED_CAR_MPS -> 2
            else -> 3
        }
        disguiseCustomSpeedText =
            if (disguiseSpeedIndex == 3) disguise.speedMps.toString() else ""
        disguiseCustomSpeedError = false
        disguiseDwellIndex = when (disguise.dwellSeconds) {
            0 -> 0
            5 -> 1
            10 -> 2
            30 -> 3
            else -> 4
        }
        disguiseCustomDwellText =
            if (disguiseDwellIndex == 4) disguise.dwellSeconds.toString() else ""
        disguiseCustomDwellError = false
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun applyDisguise(next: DisguiseSettings) {
        disguise = next
        prefs.saveDisguiseSettings(next)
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
        when (sub) {
            SUB_LANGUAGE -> SubPage(
                title = stringResource(R.string.language),
                onBack = { sub = SUB_MAIN }
            ) {
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.language_system) to (language == Prefs.LANGUAGE_SYSTEM),
                        stringResource(R.string.language_zh) to (language == Prefs.LANGUAGE_ZH),
                        stringResource(R.string.language_en) to (language == Prefs.LANGUAGE_EN)
                    ),
                    onSelect = { index ->
                        language = when (index) {
                            0 -> Prefs.LANGUAGE_SYSTEM
                            1 -> Prefs.LANGUAGE_ZH
                            else -> Prefs.LANGUAGE_EN
                        }
                        prefs.language = language
                        onLanguageChanged()
                    }
                )
                SubNote(stringResource(R.string.language_note))
            }
            SUB_LAYER -> SubPage(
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
            SUB_INTERVAL -> SubPage(
                title = stringResource(R.string.mock_interval),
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
            }
            SUB_TIMER -> SubPage(
                title = stringResource(R.string.timer),
                onBack = { sub = SUB_MAIN }
            ) {
                val exactOk = canScheduleExactAlarms(context)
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
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.open_settings))
                    }
                } else {
                    SubNote(stringResource(R.string.exact_alarm_not_needed))
                }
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
                        try {
                            context.startActivity(batteryWhitelistIntent(context))
                        } catch (_: Exception) {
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
            }
            SUB_DISGUISE -> SubPage(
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
            SUB_CACHE -> SubPage(
                title = stringResource(R.string.tile_cache),
                onBack = { sub = SUB_MAIN }
            ) {
                Text(
                    text = stringResource(R.string.tile_cache_used, cacheMb),
                    style = MaterialTheme.typography.bodyLarge
                )
                SubNote(stringResource(R.string.tile_cache_note))
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val dir = osmdroidCacheDir(context)
                        dir.listFiles()?.forEach { it.deleteRecursively() }
                        cacheMb = formatCacheMb(dirSizeBytes(dir))
                        toast(R.string.cache_cleared)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.clear_cache))
                }
            }
            SUB_ABOUT -> SubPage(
                title = stringResource(R.string.about),
                onBack = { sub = SUB_MAIN }
            ) {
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
                InfoRow(stringResource(R.string.version), BuildConfig.VERSION_NAME)
                Text(
                    text = stringResource(R.string.about_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            else -> SettingsMainPage(
                language = language,
                tileLayer = tileLayer,
                interval = interval,
                hapticsEnabled = hapticsEnabled,
                onHapticsChanged = {
                    hapticsEnabled = it
                    prefs.hapticsEnabled = it
                },
                timerCount = timerCount,
                autoResume = autoResume,
                disguise = disguise,
                cacheMb = cacheMb,
                onBack = onBack,
                onOpen = { sub = it }
            )
        }
    }

    disguiseHelpTopic?.let { topic ->
        DisguiseHelpDialog(topic = topic, onDismiss = { disguiseHelpTopic = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsMainPage(
    language: String,
    tileLayer: String,
    interval: Int,
    hapticsEnabled: Boolean,
    onHapticsChanged: (Boolean) -> Unit,
    timerCount: Int,
    autoResume: Boolean,
    disguise: DisguiseSettings,
    cacheMb: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit
) {
    val languageSummary = when (language) {
        Prefs.LANGUAGE_ZH -> stringResource(R.string.language_zh)
        Prefs.LANGUAGE_EN -> stringResource(R.string.language_en)
        else -> stringResource(R.string.language_system)
    }
    val layerSummary = if (tileLayer == Prefs.LAYER_OSM) {
        stringResource(R.string.layer_standard)
    } else {
        stringResource(R.string.layer_satellite)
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
                SettingsRow(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.language),
                    summary = languageSummary,
                    onClick = { onOpen(SUB_LANGUAGE) }
                )
                SettingsRow(
                    icon = Icons.Filled.Layers,
                    title = stringResource(R.string.map_layer),
                    summary = layerSummary,
                    onClick = { onOpen(SUB_LAYER) }
                )
                SettingsRow(
                    icon = Icons.Filled.Timer,
                    title = stringResource(R.string.mock_interval),
                    summary = if (interval == 5) {
                        stringResource(R.string.interval_5s)
                    } else {
                        stringResource(R.string.interval_10s)
                    },
                    onClick = { onOpen(SUB_INTERVAL) }
                )
                SettingsRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.timer),
                    summary = stringResource(R.string.timers_summary, timerCount),
                    onClick = { onOpen(SUB_TIMER) }
                )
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
                    onClick = { onOpen(SUB_BACKGROUND) }
                )
                SettingsRow(
                    icon = Icons.Filled.AutoFixHigh,
                    title = stringResource(R.string.disguise),
                    summary = disguiseSummaryText(disguise),
                    onClick = { onOpen(SUB_DISGUISE) }
                )
                SettingsSwitchRow(
                    icon = Icons.Filled.Vibration,
                    title = stringResource(R.string.haptics_title),
                    summary = stringResource(R.string.haptics_summary),
                    checked = hapticsEnabled,
                    onCheckedChange = onHapticsChanged
                )
                SettingsRow(
                    icon = Icons.Filled.Cached,
                    title = stringResource(R.string.tile_cache),
                    summary = stringResource(R.string.tile_cache_used, cacheMb),
                    onClick = { onOpen(SUB_CACHE) }
                )
                SettingsRow(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.about),
                    summary = stringResource(R.string.about_intro),
                    onClick = { onOpen(SUB_ABOUT) }
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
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
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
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
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth()
    ) {
        options.forEachIndexed { index, (label, selected) ->
            SegmentedButton(
                selected = selected,
                onClick = { onSelect(index) },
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
    onCheckedChange: (Boolean) -> Unit
) {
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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
