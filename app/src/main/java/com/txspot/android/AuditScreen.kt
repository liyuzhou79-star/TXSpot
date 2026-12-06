package com.txspot.android

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Permission audit page (v1.0.11 F4): what was asked,
 * what got blocked, and what cannot be worked around.
 *
 * Three groups, one screen, always scrollable:
 *  1. Permission requests — counts per permission.
 *     Counting started with v1.0.11; anything older was
 *     never recorded and says so instead of inventing a
 *     number. A row whose outcome is still unknown (the
 *     user is in the system settings page right now)
 *     says "waiting for you to come back".
 *  2. Blocked — every time a gate closed on the user,
 *     newest first, at most 50, with what they were
 *     doing when it happened.
 *  3. Usage stats (v1.0.33 F3) — screenshots counted,
 *     mock deliveries succeeded / partial / failed.
 *     Counts only; nothing here blocks or stops
 *     anything. Counting started with v1.0.33.
 *  4. Permissions you cannot work around — the two hard
 *     gates (location permission, mock-app selection)
 *     with a red lock, and the five degradable ones
 *     with a grey info icon.
 *
 * The page never claims to know whether a denial was
 * the user's tap or the system deciding for them: the
 * system only reports "denied", and the page says so.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var records by remember { mutableStateOf(prefs.permissionAudit()) }
    var events by remember { mutableStateOf(prefs.permissionGateEvents()) }
    var screenshotStats by remember { mutableStateOf(prefs.screenshotStats()) }
    var mockFeedStats by remember { mutableStateOf(prefs.mockFeedStats()) }
    var gpsRecords by remember { mutableStateOf(prefs.gpsRequestRecords()) }
    var samplingGps by remember { mutableStateOf(false) }
    var gpsSampleFailure by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        records = prefs.permissionAudit()
        events = prefs.permissionGateEvents()
        screenshotStats = prefs.screenshotStats()
        mockFeedStats = prefs.mockFeedStats()
        gpsRecords = prefs.gpsRequestRecords()
    }

    // GPS attribution (v1.0.35): one AppOps sample per
    // entry, via the Shizuku UserService. Silent on
    // failure — the card just keeps its fallback content
    // and, if anything, one line saying why.
    LaunchedEffect(Unit) {
        samplingGps = true
        val result = AppOpsSampler.sampleFineLocationOps(context)
        samplingGps = false
        when (result) {
            is AppOpsSampleResult.Ok -> {
                if (result.entries.isNotEmpty()) {
                    prefs.recordGpsSample(result.entries) { pkg ->
                        runCatching {
                            val info = context.packageManager
                                .getApplicationInfo(pkg, 0)
                            context.packageManager
                                .getApplicationLabel(info).toString()
                        }.getOrNull()
                    }
                    refresh()
                }
            }
            is AppOpsSampleResult.Failed -> {
                gpsSampleFailure = result.reason
            }
        }
    }

    // The user can leave for the system settings page and
    // come back: re-read on resume, and settle any rows
    // left pending, from the live state.
    val auditActivity = context as? ComponentActivity
    DisposableEffect(auditActivity) {
        val lifecycle = auditActivity?.lifecycle
            ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_OVERLAY, canDrawOverlays(context)
                )
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_BATTERY, isBatteryWhitelisted(context)
                )
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_EXACT_ALARM, canScheduleExactAlarms(context)
                )
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_MEDIA, mediaPermissionGranted(context)
                )
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_NOTIFICATION,
                    notificationPermissionGranted(context)
                )
                refresh()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    BackHandler(onBack = onBack)
    SwipeBackPage(onBack = onBack) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(R.string.audit_title)) },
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
                // ---- 1. Permission requests ----
                item {
                    AuditSectionTitle(stringResource(R.string.audit_requests_title))
                    Text(
                        text = stringResource(R.string.audit_requests_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                items(records) { record ->
                    AuditPermissionCard(record)
                    Spacer(Modifier.height(8.dp))
                }

                // ---- 2. Blocked ----
                item {
                    AuditSectionTitle(stringResource(R.string.audit_blocked_title))
                    if (events.isEmpty()) {
                        Text(
                            text = stringResource(R.string.audit_blocked_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
                items(events) { event ->
                    AuditGateCard(event)
                    Spacer(Modifier.height(8.dp))
                }

                // ---- 3. Usage stats (v1.0.33 F3) ----
                item {
                    AuditSectionTitle(stringResource(R.string.audit_stats_title))
                    AuditStatsScreenshotCard(screenshotStats)
                    Spacer(Modifier.height(8.dp))
                    AuditStatsGpsCard(
                        records = gpsRecords,
                        stats = mockFeedStats,
                        sampling = samplingGps,
                        failureReason = gpsSampleFailure
                    )
                    Spacer(Modifier.height(8.dp))
                    AuditStatsMockCard(mockFeedStats)
                    Spacer(Modifier.height(8.dp))
                }

                // ---- 4. Permissions you cannot work around ----
                item {
                    AuditSectionTitle(stringResource(R.string.audit_hard_title))
                    AuditHardRow(
                        text = stringResource(R.string.audit_hard_location),
                        hard = true
                    )
                    AuditHardRow(
                        text = stringResource(R.string.audit_hard_mock),
                        hard = true
                    )
                    AuditHardRow(
                        text = stringResource(R.string.audit_hard_overlay),
                        hard = false
                    )
                    AuditHardRow(
                        text = stringResource(R.string.audit_hard_notification),
                        hard = false
                    )
                    AuditHardRow(
                        text = stringResource(R.string.audit_hard_exact_alarm),
                        hard = false
                    )
                    AuditHardRow(
                        text = stringResource(R.string.audit_hard_battery),
                        hard = false
                    )
                    AuditHardRow(
                        text = stringResource(R.string.audit_hard_media),
                        hard = false
                    )
                    Text(
                        text = stringResource(R.string.audit_system_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp, bottom = 24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
    )
}

@Composable
private fun auditPermissionName(id: String): String = when (id) {
    AUDIT_PERMISSION_LOCATION -> stringResource(R.string.audit_perm_location)
    AUDIT_PERMISSION_NOTIFICATION -> stringResource(R.string.audit_perm_notification)
    AUDIT_PERMISSION_MEDIA -> stringResource(R.string.audit_perm_media)
    AUDIT_PERMISSION_OVERLAY -> stringResource(R.string.audit_perm_overlay)
    AUDIT_PERMISSION_EXACT_ALARM -> stringResource(R.string.audit_perm_exact_alarm)
    AUDIT_PERMISSION_BATTERY -> stringResource(R.string.audit_perm_battery)
    else -> id
}

@Composable
private fun AuditPermissionCard(record: PermissionAuditRecord) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 2.dp, end = 12.dp)
                    .size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = auditPermissionName(record.id),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                if (record.requests == 0) {
                    Text(
                        text = stringResource(R.string.audit_no_record),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.audit_requests_line,
                            record.requests, record.granted, record.denied
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (record.pending) {
                        Text(
                            text = stringResource(R.string.audit_pending),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (record.lastRequestAtMillis > 0L) {
                        Text(
                            text = stringResource(
                                R.string.audit_last_line,
                                auditTimeText(record.lastRequestAtMillis)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun auditGateName(kind: String): String = when (kind) {
    AUDIT_GATE_MOCK_MISSING -> stringResource(R.string.audit_gate_mock_missing)
    AUDIT_GATE_LOCATION_MISSING -> stringResource(R.string.audit_gate_location_missing)
    AUDIT_GATE_OVERLAY_BLOCKED -> stringResource(R.string.audit_gate_overlay_blocked)
    AUDIT_GATE_EXACT_ALARM_MISSING ->
        stringResource(R.string.audit_gate_exact_alarm_missing)
    else -> kind
}

@Composable
private fun auditTriggerName(trigger: String): String = when (trigger) {
    AUDIT_TRIGGER_START -> stringResource(R.string.audit_trigger_start)
    AUDIT_TRIGGER_TIMER -> stringResource(R.string.audit_trigger_timer)
    AUDIT_TRIGGER_RESUME -> stringResource(R.string.audit_trigger_resume)
    AUDIT_TRIGGER_BALL -> stringResource(R.string.audit_trigger_ball)
    else -> trigger
}

@Composable
private fun AuditGateCard(event: AuditGateEvent) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                Icons.Filled.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(top = 2.dp, end = 12.dp)
                    .size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = auditGateName(event.kind),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = auditTriggerName(event.trigger) + " · " +
                        auditTimeText(event.atMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (event.detail.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = event.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun auditMockFailName(kind: String): String = when (kind) {
    MOCK_FAIL_NOT_SELECTED -> stringResource(R.string.audit_stats_mock_fail_not_selected)
    MOCK_FAIL_PERMISSION -> stringResource(R.string.audit_stats_mock_fail_permission)
    MOCK_FAIL_EXCEPTION -> stringResource(R.string.audit_stats_mock_fail_exception)
    else -> kind
}

/**
 * One usage-stats card: same Card + Row + grey icon
 * shape as the permission cards, so the section reads
 * as part of the audit page, not a new design.
 */
@Composable
private fun AuditStatsCardShell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    note: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 2.dp, end = 12.dp)
                    .size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                content()
                Spacer(Modifier.height(4.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AuditStatsScreenshotCard(stats: ScreenshotStats) {
    AuditStatsCardShell(
        icon = Icons.Filled.PhotoCamera,
        title = stringResource(R.string.audit_stats_screenshot_title),
        note = stringResource(R.string.audit_stats_screenshot_note)
    ) {
        if (stats.count == 0) {
            Text(
                text = stringResource(R.string.audit_stats_screenshot_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = stringResource(R.string.audit_stats_screenshot_line, stats.count),
                style = MaterialTheme.typography.bodyMedium
            )
            if (stats.lastAtMillis > 0L) {
                Text(
                    text = stringResource(
                        R.string.audit_stats_screenshot_last,
                        auditTimeText(stats.lastAtMillis)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AuditStatsGpsCard(
    records: List<GpsRequestRecord>,
    stats: MockFeedStats,
    sampling: Boolean,
    failureReason: String?
) {
    // GPS attribution (v1.0.35): with a Shizuku sample the
    // card lists which app used location, about when, and
    // whether it got mock or real location. Without any
    // sample yet it keeps the v1.0.33 fallback — this app's
    // own deliveries — and says so in the note below.
    val total = mockFeedTotal(stats)
    val noteRes = if (records.isEmpty()) {
        R.string.audit_stats_gps_note
    } else {
        R.string.audit_stats_gps_note_sampling
    }
    AuditStatsCardShell(
        icon = Icons.Filled.LocationOn,
        title = stringResource(R.string.audit_stats_gps_title),
        note = stringResource(noteRes)
    ) {
        if (sampling) {
            Text(
                text = stringResource(R.string.audit_stats_gps_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (records.isEmpty()) {
            if (total == 0) {
                Text(
                    text = stringResource(R.string.audit_stats_gps_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.audit_stats_gps_line, total),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (stats.lastFeedAtMillis > 0L) {
                    Text(
                        text = stringResource(
                            R.string.audit_stats_gps_last,
                            auditTimeText(stats.lastFeedAtMillis)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            for (record in records) {
                Text(
                    text = record.appLabel ?: record.packageName,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(
                        R.string.audit_stats_gps_approx,
                        auditTimeText(record.atMillis)
                    ) + " · " + gpsTagText(record.mocked),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
            }
        }
        if (failureReason != null) {
            Text(
                text = stringResource(
                    R.string.audit_stats_gps_failed,
                    gpsFailureText(failureReason)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun gpsTagText(mocked: String): String {
    return stringResource(
        when (mocked) {
            GPS_MOCKED -> R.string.audit_stats_gps_tag_mock
            GPS_REAL -> R.string.audit_stats_gps_tag_real
            else -> R.string.audit_stats_gps_tag_unknown
        }
    )
}

@Composable
private fun gpsFailureText(reason: String): String {
    return stringResource(
        when (reason) {
            "no_context" -> R.string.audit_stats_gps_fail_no_context
            "permission" -> R.string.audit_stats_gps_fail_permission
            "timeout" -> R.string.audit_stats_gps_fail_timeout
            "bind_failed" -> R.string.audit_stats_gps_fail_bind
            else -> R.string.audit_stats_gps_fail_error
        }
    )
}

@Composable
private fun AuditStatsMockCard(stats: MockFeedStats) {
    AuditStatsCardShell(
        icon = Icons.Filled.MyLocation,
        title = stringResource(R.string.audit_stats_mock_title),
        note = stringResource(R.string.audit_stats_mock_note)
    ) {
        Text(
            text = stringResource(R.string.audit_stats_mock_success, stats.success),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = stringResource(R.string.audit_stats_mock_partial, stats.partial),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = stringResource(R.string.audit_stats_mock_failed, stats.failed),
            style = MaterialTheme.typography.bodyMedium
        )
        if (stats.failed == 0) {
            Text(
                text = stringResource(R.string.audit_stats_mock_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (stats.lastFailureAtMillis > 0L) {
            Text(
                text = stringResource(
                    R.string.audit_stats_mock_last_fail,
                    auditMockFailName(stats.lastFailureKind),
                    auditTimeText(stats.lastFailureAtMillis)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AuditHardRow(text: String, hard: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            if (hard) Icons.Filled.Lock else Icons.Filled.Info,
            contentDescription = null,
            tint = if (hard) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier
                .padding(top = 2.dp, end = 12.dp)
                .size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun auditTimeText(millis: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
