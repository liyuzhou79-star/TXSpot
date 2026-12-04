package com.txspot.android

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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

/** "3 min ago" style label for a history row. Pure, unit-tested. */
fun relativeTimeParts(lastUsedAt: Long, now: Long): Pair<Long, Int> {
    val minutes = ((now - lastUsedAt) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> Pair(0, 0)
        minutes < 60 -> Pair(minutes, 1)
        minutes < 60 * 24 -> Pair(minutes / 60, 2)
        else -> Pair(minutes / (60 * 24), 3)
    }
}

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
    onUsePoint: (PendingPoint) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var favorites by remember { mutableStateOf(prefs.favorites()) }
    var frequentPlaces by remember { mutableStateOf(prefs.frequentPlaces()) }
    var renaming by remember { mutableStateOf<SavedPlace?>(null) }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun addFrequent(place: SavedPlace) {
        if (isFrequentPlace(frequentPlaces, place.point)) {
            toast(R.string.frequent_already)
            return
        }
        val added = addFrequentPlace(frequentPlaces, place)
        if (added == null) {
            toast(R.string.frequent_full)
        } else {
            frequentPlaces = added
            prefs.saveFrequentPlaces(added)
            toast(R.string.frequent_added)
        }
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
        if (favorites.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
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
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }
                items(favorites, key = { it.id }) { place ->
                    PlaceRow(
                        place = place,
                        subtitle = formatPoint(place.point),
                        onTap = { onUsePoint(PendingPoint(place.point, place.name, false)) },
                        onUse = { onUsePoint(PendingPoint(place.point, place.name, true)) },
                        onDelete = {
                            favorites = removeFavorite(favorites, place.id)
                            prefs.saveFavorites(favorites)
                            toast(R.string.place_deleted)
                        },
                        onRename = { renaming = place },
                        isFrequent = isFrequentPlace(frequentPlaces, place.point),
                        onFrequent = { addFrequent(place) }
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
    }

    renaming?.let { place ->
        NamePlaceDialog(
            titleRes = R.string.rename_place_title,
            initialName = place.name,
            onDismiss = { renaming = null },
            onConfirm = { name ->
                favorites = renameFavorite(favorites, place.id, name)
                prefs.saveFavorites(favorites)
                renaming = null
                toast(R.string.name_saved)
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
    var frequentPlaces by remember { mutableStateOf(prefs.frequentPlaces()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun addFrequent(place: SavedPlace) {
        if (isFrequentPlace(frequentPlaces, place.point)) {
            toast(R.string.frequent_already)
            return
        }
        val added = addFrequentPlace(frequentPlaces, place)
        if (added == null) {
            toast(R.string.frequent_full)
        } else {
            frequentPlaces = added
            prefs.saveFrequentPlaces(added)
            toast(R.string.frequent_added)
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
                        onTap = { onUsePoint(PendingPoint(place.point, place.name, false)) },
                        onUse = { onUsePoint(PendingPoint(place.point, place.name, true)) },
                        onDelete = {
                            history = history.filterNot { it.id == place.id }
                            prefs.saveHistory(history)
                            toast(R.string.place_deleted)
                        },
                        onRename = null,
                        isFrequent = isFrequentPlace(frequentPlaces, place.point),
                        onFrequent = { addFrequent(place) }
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

@Composable
fun PlaceRow(
    place: SavedPlace,
    subtitle: String,
    onTap: () -> Unit,
    onUse: () -> Unit,
    onDelete: () -> Unit,
    onRename: (() -> Unit)?,
    isFrequent: Boolean = false,
    onFrequent: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = place.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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
                if (onFrequent != null) {
                    PressIconButton(onClick = onFrequent) {
                        Icon(
                            if (isFrequent) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = stringResource(R.string.frequent_add)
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

@Composable
fun NamePlaceDialog(
    titleRes: Int,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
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
