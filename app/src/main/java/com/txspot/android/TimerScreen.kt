package com.txspot.android

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.json.JSONObject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Saver for the timer being edited (v1.0.21 F1): the
 * editor stays open across a rotation, on the same
 * timer, instead of dropping back to the list.
 */
private val mockTimerStateSaver = Saver<MockTimer?, String>(
    save = { it?.let { timer -> mockTimerToJson(timer).toString() } },
    restore = { json ->
        json?.let {
            runCatching { mockTimerFromJson(JSONObject(it)) }.getOrNull()
        }
    }
)

/** Saver for a picked point inside the editor (v1.0.21 F1). */
private val locationPointStateSaver = Saver<LocationPoint, String>(
    save = { encodeLocationPoint(it) },
    restore = { decodeLocationPoint(it) ?: LocationPoint(0.0, 0.0) }
)

/**
 * Timer list + add/edit. A timer fires from AlarmManager
 * even with the app closed, so the list is the whole UI for
 * scheduling — the service itself never shows here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var timers by remember { mutableStateOf(prefs.timers()) }
    var editor by rememberSaveable(stateSaver = mockTimerStateSaver) {
        mutableStateOf<MockTimer?>(null)
    }
    var creating by rememberSaveable { mutableStateOf(false) }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    // The list on screen is a snapshot from when the page
    // opened, but the receiver changes prefs behind this
    // screen's back: a one-off timer it just fired is
    // already switched off in prefs while the row still
    // shows it on (v1.0.62 F1). Re-read the list every
    // couple of seconds so the row flips by itself, and
    // never write the stale snapshot back from the three
    // mutation paths below. Only assign when it actually
    // changed, so the list does not recompose every tick.
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            val fresh = prefs.timers()
            if (fresh != timers) timers = fresh
        }
    }

    fun refresh() {
        timers = prefs.timers()
    }

    fun persist(list: List<MockTimer>, changed: MockTimer) {
        prefs.saveTimers(list)
        TimerScheduler.rescheduleOne(context, changed)
        refresh()
    }

    fun saveTimer(timer: MockTimer) {
        // Start from a fresh read, not the snapshot on
        // screen (v1.0.62 F1): the receiver may have
        // switched a one-off off since this page opened,
        // and writing the stale list back would resurrect
        // it as switched on with no alarm behind it.
        val fresh = prefs.timers()
        val existing = fresh.firstOrNull { it.id == timer.id }
        val updated = if (existing != null) {
            replaceMockTimer(fresh, timer)
        } else {
            addMockTimer(fresh, timer)
        }
        if (updated == null) {
            toast(R.string.timers_full)
            return
        }
        if (existing != null && !timerScheduleChanged(existing, timer)) {
            // The alarm itself did not change (v1.0.78
            // F1): only the name / point / action changed,
            // and the receiver reads those fresh from prefs
            // when it fires — so leave the scheduled alarm
            // alone. Cancelling and re-scheduling it here
            // could kill an alarm that is already pending
            // delivery (held back a few seconds by Doze):
            // its fire time already passed, so scheduleOne
            // would roll it to tomorrow (a daily timer) or
            // drop it entirely (a one-off), and the day's
            // firing would be lost without a word.
            prefs.saveTimers(updated)
            refresh()
        } else {
            persist(updated, timer)
        }
        toast(R.string.timer_saved)
    }

    fun deleteTimer(timer: MockTimer) {
        // Fresh read (v1.0.62 F1): deleting from the stale
        // snapshot would resurrect a one-off the receiver
        // just switched off, the same way toggling would.
        val updated = removeMockTimer(prefs.timers(), timer.id)
        TimerScheduler.cancelOne(context, timer)
        prefs.saveTimers(updated)
        refresh()
        toast(R.string.timer_deleted)
    }

    fun toggleTimer(timer: MockTimer, enabled: Boolean) {
        // A one-off timer whose time today already passed
        // has no next fire time: scheduleOne() would
        // silently skip it and the switch would stay on for
        // a timer that can never fire (v1.0.54 F3). Refuse
        // it with the same text the editor shows, and keep
        // the switch off; the user can edit the time and
        // then switch it on. Daily timers always have a
        // next fire time, so they are never refused here.
        if (enabled && !canEnableTimer(timer, System.currentTimeMillis())) {
            toast(R.string.timer_time_passed)
            return
        }
        // Fresh read (v1.0.62 F1): the row's timer may be
        // stale — the receiver may have switched another
        // one-off off since this page opened — and writing
        // the stale list back would resurrect it.
        val toggled = timer.copy(enabled = enabled)
        persist(replaceMockTimer(prefs.timers(), toggled), toggled)
        toast(if (enabled) R.string.timer_on else R.string.timer_off)
    }

    // System back: the editor goes back to the list, the
    // list goes back to the map.
    BackHandler {
        if (editor != null) {
            editor = null
            creating = false
        } else {
            onBack()
        }
    }

    val editing = editor
    if (editing != null) {
        TimerEditorScreen(
            timer = editing,
            isNew = creating,
            favorites = prefs.favorites(),
            defaultPoint = prefs.lastPoint(),
            onSave = { saved ->
                saveTimer(saved)
                editor = null
                creating = false
            },
            onDelete = if (creating) null else ({
                deleteTimer(editing)
                editor = null
                creating = false
            }),
            onBack = {
                editor = null
                creating = false
            }
        )
    } else {
        SwipeBackPage(onBack = onBack) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text(stringResource(R.string.timer)) },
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
                        .padding(horizontal = 16.dp)
                ) {
                    if (timers.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = stringResource(R.string.timer_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.timer_empty_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                Button(
                                    onClick = {
                                        editor = newMockTimer(
                                            "",
                                            prefs.lastPoint(),
                                            TIMER_ACTION_START,
                                            8, 0, true,
                                            System.currentTimeMillis()
                                        )
                                        creating = true
                                    },
                                    modifier = Modifier.padding(top = 24.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Text(stringResource(R.string.add_timer))
                                }
                            }
                        }
                    } else {
                        items(timers, key = { it.id }) { timer ->
                            TimerRow(
                                timer = timer,
                                onEdit = {
                                    editor = timer
                                    creating = false
                                },
                                onToggle = { enabled -> toggleTimer(timer, enabled) },
                                onDelete = { deleteTimer(timer) }
                            )
                        }
                        item {
                            Button(
                                onClick = {
                                    editor = newMockTimer(
                                        "",
                                        prefs.lastPoint(),
                                        TIMER_ACTION_START,
                                        8, 0, true,
                                        System.currentTimeMillis()
                                    )
                                    creating = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Text(stringResource(R.string.add_timer))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimerRow(
    timer: MockTimer,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val whenText = if (timer.repeatDaily) {
        stringResource(R.string.timer_repeat_daily)
    } else {
        stringResource(R.string.timer_repeat_once)
    }
    val actionText = if (timer.isStart) {
        stringResource(R.string.timer_action_start)
    } else {
        stringResource(R.string.timer_action_stop)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(onClick = onEdit)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timerTitleName(
                        timer.name, timer.action, timer.point, actionText
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "$whenText ${formatTime(timer.hour, timer.minute)} · $actionText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = if (timer.isStart) {
                        formatPoint(timer.point)
                    } else {
                        stringResource(R.string.timer_stop_current)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = timer.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerEditorScreen(
    timer: MockTimer,
    isNew: Boolean,
    favorites: List<SavedPlace>,
    defaultPoint: LocationPoint,
    onSave: (MockTimer) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    // The editor's own inputs survive a rotation too
    // (v1.0.21 F1): a half-typed name or a picked point
    // must not vanish when the phone turns. The time
    // picker is saveable inside Material 3 already.
    var action by rememberSaveable { mutableStateOf(timer.action) }
    val timeState = rememberTimePickerState(
        initialHour = timer.hour,
        initialMinute = timer.minute,
        is24Hour = true
    )
    var repeatDaily by rememberSaveable { mutableStateOf(timer.repeatDaily) }
    var name by rememberSaveable { mutableStateOf(timer.name) }
    var point by rememberSaveable(stateSaver = locationPointStateSaver) {
        mutableStateOf(if (timer.isStart) timer.point else defaultPoint)
    }
    var showFavorites by rememberSaveable { mutableStateOf(false) }
    // Saveable (v1.0.62 F3): the inputs it warns about
    // (time / repeat / action) all survive a rotation, so
    // the warning must too — with plain remember it
    // vanished on rotation while the input that would fail
    // the save was still on screen.
    var timePassed by rememberSaveable { mutableStateOf(false) }

    // The "time already passed" warning clears the moment the
    // user fixes the input (v1.0.18 F1): a new time, a switch
    // to daily repeat, or a switch to "stop" all make the old
    // warning stale. Without this it stayed on screen until
    // the next save tap, even after the time was fine.
    LaunchedEffect(timeState.hour, timeState.minute, repeatDaily, action) {
        timePassed = false
    }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun save() {
        // A stop timer has no point of its own: store
        // (0, 0) and title it with the stop text, not the
        // map's last point (v1.0.20 F1).
        val stopText = context.getString(R.string.timer_action_stop)
        val storedPoint = timerStoredPoint(action, point)
        val finalName = if (action == TIMER_ACTION_STOP) {
            timerTitleName(name, action, timer.point, stopText)
        } else {
            name.trim().ifBlank { formatPoint(point) }
        }.take(20)
        val candidate = if (isNew) {
            newMockTimer(
                finalName, storedPoint, action,
                timeState.hour, timeState.minute, repeatDaily,
                System.currentTimeMillis()
            )
        } else {
            timer.copy(
                name = finalName,
                latitude = storedPoint.latitude,
                longitude = storedPoint.longitude,
                action = action,
                hour = timeState.hour,
                minute = timeState.minute,
                repeatDaily = repeatDaily
            )
        }
        // A spent one-off timer (switched off by the
        // receiver after it fired) has a past fire time
        // but can never fire again — refusing to save it
        // would make it un-renameable without also moving
        // its time (v1.1.31 F1). Only an enabled one-off
        // with a past time is refused: saving that would
        // resurrect a stale editor snapshot as switched on
        // with no alarm behind it (v1.0.78).
        if (!canSaveTimer(candidate, System.currentTimeMillis())) {
            timePassed = true
            toast(R.string.timer_time_passed)
            return
        }
        onSave(candidate)
    }

    BackHandler(onBack = onBack)

    SwipeBackPage(onBack = onBack) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            if (isNew) stringResource(R.string.add_timer)
                            else timerTitleName(
                                timer.name, timer.action, timer.point,
                                stringResource(R.string.timer_action_stop)
                            )
                        )
                    },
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
                    Text(
                        text = stringResource(R.string.timer),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                    CapsuleRow(
                        options = listOf(
                            stringResource(R.string.timer_action_start) to
                                (action == TIMER_ACTION_START),
                            stringResource(R.string.timer_action_stop) to
                                (action == TIMER_ACTION_STOP)
                        ),
                        onSelect = { index ->
                            action = if (index == 0) TIMER_ACTION_START else TIMER_ACTION_STOP
                        }
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.timer_time),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                    )
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TimePicker(state = timeState)
                        }
                    }
                    if (timePassed) {
                        Text(
                            text = stringResource(R.string.timer_time_passed),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.timer_repeat_daily),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                    )
                    CapsuleRow(
                        options = listOf(
                            stringResource(R.string.timer_repeat_daily) to repeatDaily,
                            stringResource(R.string.timer_repeat_once) to !repeatDaily
                        ),
                        onSelect = { index -> repeatDaily = index == 0 }
                    )
                }
                if (action == TIMER_ACTION_START) {
                    item {
                        Text(
                            text = stringResource(R.string.timer_point),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                        )
                        Text(
                            text = formatPoint(point),
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(stringResource(R.string.timer_name_hint)) },
                            placeholder = { Text(formatPoint(point)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        )
                        Row(
                            modifier = Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = {
                                point = defaultPoint
                                if (name.isBlank()) name = ""
                            }) {
                                Text(stringResource(R.string.timer_current_point))
                            }
                            OutlinedButton(onClick = { showFavorites = !showFavorites }) {
                                Text(stringResource(R.string.timer_pick_favorite))
                            }
                        }
                        if (showFavorites) {
                            if (favorites.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.timer_no_favorites),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        // Past ~5 favorites the list
                                        // used to be clipped here with
                                        // no way to reach the rest.
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 8.dp)
                                ) {
                                    favorites.forEach { favorite ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    point = favorite.point
                                                    name = favorite.name
                                                    showFavorites = false
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = samePlace(point, favorite.point),
                                                onClick = {
                                                    point = favorite.point
                                                    name = favorite.name
                                                    showFavorites = false
                                                }
                                            )
                                            Column(modifier = Modifier.padding(start = 8.dp)) {
                                                Text(
                                                    text = favorite.name,
                                                    style = MaterialTheme.typography.bodyLarge
                                                )
                                                Text(
                                                    text = formatPoint(favorite.point),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // A stop timer used to have nowhere to be
                // named at all: the name field only showed
                // for start timers, so every stop timer fell
                // back to coordinates (v1.0.20 F1). Same
                // field, same state, only shown for stop
                // timers — the start layout is untouched.
                if (action == TIMER_ACTION_STOP) {
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(stringResource(R.string.timer_name_hint)) },
                            placeholder = {
                                Text(stringResource(R.string.timer_action_stop))
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                        )
                    }
                }
                item {
                    Button(
                        onClick = ::save,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp)
                    ) {
                        Text(stringResource(R.string.timer_save))
                    }
                    if (onDelete != null) {
                        TextButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.timer_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
