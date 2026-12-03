package com.txspot.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
private const val SUB_CITIES = "cities"
private const val SUB_INTERVAL = "interval"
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
fun SettingsScreen(onBack: () -> Unit, onLanguageChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var sub by remember { mutableStateOf(SUB_MAIN) }
    var language by remember { mutableStateOf(prefs.language) }
    var tileLayer by remember { mutableStateOf(prefs.tileLayer) }
    var interval by remember { mutableStateOf(prefs.intervalSeconds) }
    var hiddenCities by remember { mutableStateOf(prefs.hiddenCities) }
    var cacheMb by remember {
        mutableStateOf(formatCacheMb(dirSizeBytes(osmdroidCacheDir(context))))
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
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
            SUB_CITIES -> SubPage(
                title = stringResource(R.string.common_cities),
                onBack = { sub = SUB_MAIN }
            ) {
                SubNote(stringResource(R.string.cities_note))
                defaultCities().forEach { city ->
                    val shown = city.key !in hiddenCities
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = stringResource(city.nameRes),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        CapsuleRow(
                            options = listOf(
                                stringResource(R.string.show) to shown,
                                stringResource(R.string.hide) to !shown
                            ),
                            onSelect = { index ->
                                hiddenCities = if (index == 0) {
                                    hiddenCities - city.key
                                } else {
                                    hiddenCities + city.key
                                }
                                prefs.hiddenCities = hiddenCities
                            }
                        )
                    }
                }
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
                hiddenCities = hiddenCities,
                onBack = onBack,
                onOpen = { sub = it }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsMainPage(
    language: String,
    tileLayer: String,
    interval: Int,
    hiddenCities: Set<String>,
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
    val shownCities = visibleCities(hiddenCities).size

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
                    icon = Icons.Filled.LocationCity,
                    title = stringResource(R.string.common_cities),
                    summary = stringResource(R.string.cities_summary, shownCities),
                    onClick = { onOpen(SUB_CITIES) }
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
                    icon = Icons.Filled.Cached,
                    title = stringResource(R.string.tile_cache),
                    summary = stringResource(R.string.tile_cache),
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
                Text(label)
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
