package com.txspot.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/**
 * Settings page. v0.1.0 scope: language, map layer, mock
 * interval, tile cache, about. No switch here is allowed to
 * do nothing — auto-resume on boot lands in v0.5.0, so it is
 * not listed yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onLanguageChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var language by remember { mutableStateOf(prefs.language) }
    var tileLayer by remember { mutableStateOf(prefs.tileLayer) }
    var interval by remember { mutableStateOf(prefs.intervalSeconds) }
    var hiddenCities by remember { mutableStateOf(prefs.hiddenCities) }
    var cacheMb by remember {
        mutableStateOf(formatCacheMb(dirSizeBytes(osmdroidCacheDir(context))))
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
                SectionTitle(stringResource(R.string.language))
                RadioRow(
                    text = stringResource(R.string.language_system),
                    selected = language == Prefs.LANGUAGE_SYSTEM,
                    onClick = {
                        language = Prefs.LANGUAGE_SYSTEM
                        prefs.language = language
                        onLanguageChanged()
                    }
                )
                RadioRow(
                    text = stringResource(R.string.language_zh),
                    selected = language == Prefs.LANGUAGE_ZH,
                    onClick = {
                        language = Prefs.LANGUAGE_ZH
                        prefs.language = language
                        onLanguageChanged()
                    }
                )
                RadioRow(
                    text = stringResource(R.string.language_en),
                    selected = language == Prefs.LANGUAGE_EN,
                    onClick = {
                        language = Prefs.LANGUAGE_EN
                        prefs.language = language
                        onLanguageChanged()
                    }
                )
            }
            item {
                SectionTitle(stringResource(R.string.map_layer))
                RadioRow(
                    text = stringResource(R.string.layer_standard),
                    selected = tileLayer == Prefs.LAYER_OSM,
                    onClick = {
                        tileLayer = Prefs.LAYER_OSM
                        prefs.tileLayer = tileLayer
                    }
                )
                RadioRow(
                    text = stringResource(R.string.layer_satellite),
                    selected = tileLayer == Prefs.LAYER_ESRI,
                    onClick = {
                        tileLayer = Prefs.LAYER_ESRI
                        prefs.tileLayer = tileLayer
                    }
                )
            }
            item {
                SectionTitle(stringResource(R.string.common_cities))
                defaultCities().forEach { city ->
                    val shown = city.key !in hiddenCities
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = {
                                hiddenCities = if (shown) {
                                    hiddenCities + city.key
                                } else {
                                    hiddenCities - city.key
                                }
                                prefs.hiddenCities = hiddenCities
                            })
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(city.nameRes),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        androidx.compose.material3.Switch(
                            checked = shown,
                            onCheckedChange = { checked ->
                                hiddenCities = if (checked) {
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
            item {
                SectionTitle(stringResource(R.string.mock_interval))
                RadioRow(
                    text = stringResource(R.string.interval_5s),
                    selected = interval == 5,
                    onClick = {
                        interval = 5
                        prefs.intervalSeconds = 5
                    }
                )
                RadioRow(
                    text = stringResource(R.string.interval_10s),
                    selected = interval == 10,
                    onClick = {
                        interval = 10
                        prefs.intervalSeconds = 10
                    }
                )
            }
            item {
                SectionTitle(stringResource(R.string.tile_cache))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.tile_cache_used, cacheMb),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(R.string.tile_cache_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = {
                        val dir = osmdroidCacheDir(context)
                        dir.listFiles()?.forEach { it.deleteRecursively() }
                        cacheMb = formatCacheMb(dirSizeBytes(dir))
                        Toast.makeText(
                            context,
                            context.getString(R.string.cache_cleared),
                            Toast.LENGTH_SHORT
                        ).show()
                    }) {
                        Text(stringResource(R.string.clear_cache))
                    }
                }
            }
            item {
                SectionTitle(stringResource(R.string.about))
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
                        Toast.makeText(
                            context,
                            context.getString(R.string.copied),
                            Toast.LENGTH_SHORT
                        ).show()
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
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 24.dp, bottom = 4.dp)
    )
}

@Composable
fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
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
