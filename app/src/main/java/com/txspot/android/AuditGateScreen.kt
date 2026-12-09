package com.txspot.android

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The Shizuku app's package, for install checks and launching it. */
const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

/** Shizuku's official download page (README: shizuku.rikka.app/download/). */
const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"

/** Shizuku's official site, for the "what is Shizuku?" link. */
const val SHIZUKU_SITE_URL = "https://shizuku.rikka.app/"

/** Request code for Shizuku.requestPermission. */
private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001

/** True when the Shizuku app is installed (any version). */
fun isShizukuInstalled(context: Context): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                SHIZUKU_PACKAGE,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}

/**
 * Read the gate state right now (v1.0.34 F2). The order is
 * the one shizukuGateState demands: installed, binder
 * alive, pre-v11, authorized. checkSelfPermission throws
 * without a binder, so it is only read after pingBinder
 * says the binder is alive. A tap-time check only — the
 * page listens for binder life events instead of polling
 * (the Shizuku docs say the same about pingBinder).
 */
fun readShizukuState(context: Context): ShizukuGateState {
    if (!isShizukuInstalled(context)) return ShizukuGateState.NOT_INSTALLED
    return try {
        if (!Shizuku.pingBinder()) return ShizukuGateState.NOT_RUNNING
        if (Shizuku.isPreV11()) return ShizukuGateState.UNSUPPORTED
        if (Shizuku.checkSelfPermission() ==
            PackageManager.PERMISSION_GRANTED
        ) {
            ShizukuGateState.AUTHORIZED
        } else {
            ShizukuGateState.NOT_AUTHORIZED
        }
    } catch (_: Exception) {
        ShizukuGateState.NOT_RUNNING
    }
}

/**
 * True when the user denied Shizuku pairing with "don't
 * ask again": requestPermission will not show its dialog
 * any more, so the pill must send the user to the Shizuku
 * app instead of re-requesting into the void.
 */
fun shouldShowShizukuRationale(): Boolean {
    return try {
        Shizuku.shouldShowRequestPermissionRationale()
    } catch (_: Exception) {
        false
    }
}

/** Open the Shizuku app. False when it cannot be launched. */
fun openShizukuApp(context: Context): Boolean {
    return try {
        val intent = context.packageManager
            .getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        if (intent.resolveActivity(context.packageManager) == null) return false
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

/** Open a web page in the browser. False when nothing handles it. */
fun openWebPage(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        if (intent.resolveActivity(context.packageManager) == null) return false
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

private fun gateTimeText(millis: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))

/**
 * The audit page's explanation page (v1.0.34 F2): what the
 * page is, what it needs (Shizuku), and the pill that fits
 * the current Shizuku state. Shown instead of the full
 * audit page until Shizuku is installed, running and
 * authorized. The app lock (PIN) still sits above this
 * page like every other page — this gate is only about
 * the audit page itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditGateScreen(
    onEnterAudit: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var state by remember { mutableStateOf(readShizukuState(context)) }
    var pairing by rememberSaveable { mutableStateOf(false) }
    var deniedOnce by rememberSaveable { mutableStateOf(false) }
    var rationale by remember { mutableStateOf(shouldShowShizukuRationale()) }
    var screenshotStats by remember { mutableStateOf(prefs.screenshotStats()) }
    var mockFeedStats by remember { mutableStateOf(prefs.mockFeedStats()) }

    fun toast(res: Int) {
        Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    }

    fun refresh() {
        state = readShizukuState(context)
        rationale = shouldShowShizukuRationale()
        screenshotStats = prefs.screenshotStats()
        mockFeedStats = prefs.mockFeedStats()
    }

    // Authorized while this page is open (the user just
    // allowed TXSpot in Shizuku, or came back from the
    // Shizuku app): walk straight into the full page.
    LaunchedEffect(state) {
        if (state == ShizukuGateState.AUTHORIZED) onEnterAudit()
    }

    val gateActivity = context as? ComponentActivity
    DisposableEffect(gateActivity) {
        val lifecycle = gateActivity?.lifecycle
            ?: return@DisposableEffect onDispose {}
        // Back from the Shizuku app / the browser: the
        // state may have changed while we were away.
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycle.addObserver(observer)
        // The binder can arrive or die while this page is
        // open; refresh on both instead of polling.
        val binderListener = Shizuku.OnBinderReceivedListener { refresh() }
        val deadListener = Shizuku.OnBinderDeadListener { refresh() }
        val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            pairing = false
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                state = ShizukuGateState.AUTHORIZED
                onEnterAudit()
            } else {
                deniedOnce = true
                refresh()
            }
        }
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addBinderDeadListener(deadListener)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        onDispose {
            lifecycle.removeObserver(observer)
            Shizuku.removeBinderReceivedListener(binderListener)
            Shizuku.removeBinderDeadListener(deadListener)
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        }
    }

    // The pill's text: one primary action per state, and
    // the pairing flow's three shapes inside NOT_AUTHORIZED.
    val pillRes = when (state) {
        ShizukuGateState.NOT_INSTALLED -> R.string.audit_gate_install
        ShizukuGateState.UNSUPPORTED -> R.string.audit_gate_update
        ShizukuGateState.NOT_RUNNING -> R.string.audit_gate_open_shizuku
        ShizukuGateState.AUTHORIZED -> R.string.audit_gate_pair
        ShizukuGateState.NOT_AUTHORIZED -> when {
            pairing -> R.string.audit_gate_pairing
            rationale -> R.string.audit_gate_open_to_authorize
            deniedOnce -> R.string.audit_gate_pair_again
            else -> R.string.audit_gate_pair
        }
    }

    fun onPillClick() {
        when (state) {
            ShizukuGateState.NOT_INSTALLED,
            ShizukuGateState.UNSUPPORTED -> {
                if (!openWebPage(context, SHIZUKU_DOWNLOAD_URL)) {
                    toast(R.string.audit_gate_open_failed)
                }
            }
            ShizukuGateState.NOT_RUNNING -> {
                if (!openShizukuApp(context) &&
                    !openWebPage(context, SHIZUKU_DOWNLOAD_URL)
                ) {
                    toast(R.string.audit_gate_open_failed)
                }
            }
            ShizukuGateState.NOT_AUTHORIZED -> {
                if (rationale) {
                    // Denied with "don't ask again": asking
                    // again shows nothing — send the user to
                    // the Shizuku app to allow TXSpot there.
                    if (!openShizukuApp(context)) {
                        toast(R.string.audit_gate_open_failed)
                    }
                } else if (!pairing) {
                    pairing = true
                    try {
                        Shizuku.requestPermission(
                            SHIZUKU_PERMISSION_REQUEST_CODE
                        )
                    } catch (_: Exception) {
                        pairing = false
                        toast(R.string.audit_gate_open_failed)
                    }
                }
            }
            ShizukuGateState.AUTHORIZED -> onEnterAudit()
        }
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
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.audit_gate_what_title),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                    )
                    Text(
                        text = stringResource(R.string.audit_gate_what_text),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                item {
                    Text(
                        text = stringResource(
                            when (state) {
                                ShizukuGateState.NOT_INSTALLED ->
                                    R.string.audit_gate_state_not_installed
                                ShizukuGateState.UNSUPPORTED ->
                                    R.string.audit_gate_state_unsupported
                                ShizukuGateState.NOT_RUNNING ->
                                    R.string.audit_gate_state_not_running
                                ShizukuGateState.NOT_AUTHORIZED ->
                                    R.string.audit_gate_state_not_authorized
                                ShizukuGateState.AUTHORIZED ->
                                    R.string.audit_gate_state_not_authorized
                            }
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                    if (state == ShizukuGateState.NOT_RUNNING) {
                        Text(
                            text = stringResource(
                                R.string.audit_gate_state_not_running_note
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
                item {
                    Button(
                        onClick = ::onPillClick,
                        enabled = !pairing,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        if (pairing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(pillRes))
                    }
                    if (state == ShizukuGateState.NOT_AUTHORIZED &&
                        deniedOnce && !pairing
                    ) {
                        Text(
                            text = stringResource(R.string.audit_gate_pair_denied),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    TextButton(
                        onClick = {
                            if (!openWebPage(context, SHIZUKU_SITE_URL)) {
                                toast(R.string.audit_gate_open_failed)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Text(stringResource(R.string.audit_gate_what_is))
                    }
                }
                item {
                    // Usage stats summary (v1.0.34 F2): the
                    // counts are this app's own records, so
                    // they stay visible without Shizuku. No
                    // detail, no per-app rows — those stay
                    // behind the gate.
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.audit_gate_summary_title
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (screenshotStats.count == 0) {
                                Text(
                                    text = stringResource(
                                        R.string.audit_stats_screenshot_empty
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.audit_stats_screenshot_line,
                                        screenshotStats.count
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            val total = mockFeedTotal(mockFeedStats)
                            if (total == 0) {
                                Text(
                                    text = stringResource(
                                        R.string.audit_stats_gps_empty
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.audit_stats_mock_success,
                                        mockFeedStats.success
                                    ) + " · " + stringResource(
                                        R.string.audit_stats_mock_partial,
                                        mockFeedStats.partial
                                    ) + " · " + stringResource(
                                        R.string.audit_stats_mock_failed,
                                        mockFeedStats.failed
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                if (mockFeedStats.lastFeedAtMillis > 0L) {
                                    Text(
                                        text = stringResource(
                                            R.string.audit_stats_gps_last,
                                            gateTimeText(
                                                mockFeedStats.lastFeedAtMillis
                                            )
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.audit_gate_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp, bottom = 24.dp)
                    )
                }
            }
        }
    }
}
