package com.txspot.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

/**
 * App protection page (v1.0.8 F9): app lock (PIN +
 * fingerprint), auto-lock timeout, in-app screenshot
 * blocking, and the screen-recording reminder.
 *
 * The PIN dialog is a plain password field (the lock
 * screen itself uses the custom keypad). Turning the lock
 * off asks for the PIN first; forgetting the PIN is
 * handled on the lock screen, not here.
 */
@Composable
fun ProtectionContent() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var lockEnabled by remember { mutableStateOf(prefs.lockEnabled) }
    var biometricEnabled by remember { mutableStateOf(prefs.biometricEnabled) }
    var autoLockSeconds by remember { mutableStateOf(prefs.autoLockSeconds) }
    var blockScreenshots by remember { mutableStateOf(prefs.blockScreenshots) }
    var screenWatchEnabled by remember { mutableStateOf(prefs.screenWatchEnabled) }
    var mediaGranted by remember { mutableStateOf(mediaPermissionGranted(context)) }
    var notifyGranted by remember { mutableStateOf(notificationPermissionGranted(context)) }
    var pinDialog by rememberSaveable(stateSaver = pinDialogModeSaver) { mutableStateOf<PinDialogMode?>(null) }

    // The two rows below open the system settings page
    // and come back: re-read both states on resume, or
    // the rows would still say "not granted" after the
    // user just granted them (v1.0.11 F5).
    val protectionActivity = context as? ComponentActivity
    DisposableEffect(protectionActivity) {
        val lifecycle = protectionActivity?.lifecycle
            ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mediaGranted = mediaPermissionGranted(context)
                notifyGranted = notificationPermissionGranted(context)
                // Audit (v1.0.11 F4): settle the rows the
                // two buttons below left pending.
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_MEDIA, mediaGranted
                )
                prefs.resolvePermissionOutcome(
                    AUDIT_PERMISSION_NOTIFICATION, notifyGranted
                )
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val biometricReady = BiometricManager.from(context).canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG
    ) == BiometricManager.BIOMETRIC_SUCCESS

    // ---- App lock ----
    // (v1.0.13 F4): the section title used to repeat the
    // switch row's own title right above it — "应用锁"
    // twice in a row. The row title is the title now.
    ProtectionSwitchRow(
        title = stringResource(R.string.protection_lock_title),
        summary = stringResource(R.string.protection_lock_note),
        checked = lockEnabled,
        onCheckedChange = { on ->
            if (on) {
                pinDialog = PinDialogMode.SET
            } else {
                pinDialog = PinDialogMode.VERIFY_OFF
            }
        }
    )
    if (lockEnabled) {
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { pinDialog = PinDialogMode.CHANGE },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.protection_change_pin))
        }
    }
    Spacer(Modifier.height(16.dp))
    ProtectionSwitchRow(
        title = stringResource(R.string.protection_biometric),
        summary = if (biometricReady) {
            stringResource(R.string.protection_biometric_note)
        } else {
            stringResource(R.string.protection_biometric_unavailable)
        },
        checked = biometricEnabled,
        enabled = lockEnabled && biometricReady,
        onCheckedChange = { on ->
            biometricEnabled = on
            prefs.biometricEnabled = on
        }
    )

    // ---- Auto-lock timeout ----
    Text(
        text = stringResource(R.string.protection_autolock_title),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
    )
    CapsuleRow(
        options = listOf(
            stringResource(R.string.protection_autolock_now) to (autoLockSeconds == 0),
            stringResource(R.string.protection_autolock_30s) to (autoLockSeconds == 30),
            stringResource(R.string.protection_autolock_1m) to (autoLockSeconds == 60)
        ),
        onSelect = { index ->
            autoLockSeconds = when (index) {
                0 -> 0
                1 -> 30
                else -> 60
            }
            prefs.autoLockSeconds = autoLockSeconds
        }
    )
    Spacer(Modifier.height(8.dp))
    CapsuleRow(
        options = listOf(
            stringResource(R.string.protection_autolock_5m) to (autoLockSeconds == 300),
            stringResource(R.string.protection_autolock_15m) to (autoLockSeconds == 900)
        ),
        onSelect = { index ->
            autoLockSeconds = if (index == 0) 300 else 900
            prefs.autoLockSeconds = autoLockSeconds
        }
    )

    // ---- Block screenshots inside the app ----
    // (v1.0.13 F4): same duplicate title as the lock
    // section above — the row title is the title now.
    ProtectionSwitchRow(
        title = stringResource(R.string.protection_block_title),
        summary = stringResource(R.string.protection_block_note),
        checked = blockScreenshots,
        onCheckedChange = { on ->
            blockScreenshots = on
            prefs.blockScreenshots = on
            // Apply right now (v1.0.9 F3): waiting for the
            // next onResume meant a screenshot taken on
            // this very page still came out readable
            // after switching it on.
            (context as? android.app.Activity)?.let { activity ->
                applyBlockScreenshots(activity, on)
            }
        }
    )

    // ---- Screen recording reminder ----
    // (v1.0.13 F4): same duplicate title as the sections
    // above — the row title is the title now.
    ProtectionSwitchRow(
        title = stringResource(R.string.protection_watch_title),
        summary = stringResource(R.string.protection_watch_note),
        checked = screenWatchEnabled,
        onCheckedChange = { on ->
            screenWatchEnabled = on
            prefs.screenWatchEnabled = on
        }
    )
    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(
            if (mediaGranted) {
                R.string.protection_media_granted
            } else {
                R.string.protection_media_missing
            }
        ),
        style = MaterialTheme.typography.bodyLarge
    )
    if (!mediaGranted) {
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                // F5: the old runtime-permission request
                // crashed on this page instead of opening
                // anything. Open the system app-details
                // page instead — the same intent the
                // overlay and battery buttons already use.
                prefs.recordPermissionRequest(
                    AUDIT_PERMISSION_MEDIA, null
                )
                openAppDetailsSettings(context)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.protection_media_open))
        }
    }
    if (!notifyGranted) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.protection_notify_missing),
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                // Same fix as the media button above: the
                // runtime request is replaced by the system
                // app-details page.
                prefs.recordPermissionRequest(
                    AUDIT_PERMISSION_NOTIFICATION, null
                )
                openAppDetailsSettings(context)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.protection_notify_open))
        }
    }

    pinDialog?.let { mode ->
        PinDialog(
            mode = mode,
            onDone = {
                pinDialog = null
                lockEnabled = prefs.lockEnabled
                biometricEnabled = prefs.biometricEnabled
            },
            onDismiss = { pinDialog = null }
        )
    }
}

private enum class PinDialogMode { SET, CHANGE, VERIFY_OFF }

/**
 * Value saver (Saver<PinDialogMode?, String>, v1.0.28 F1):
 * save by name, restore tolerates unknown names.
 */
private val pinDialogModeSaver = Saver<PinDialogMode?, String>(
    save = { it?.name },
    restore = { name -> name?.let { runCatching { PinDialogMode.valueOf(it) }.getOrNull() } }
)

/**
 * Open the system app-details page (v1.0.11 F5): the
 * page where the user flips any permission. Never
 * crashes if no app handles the intent — and says so
 * instead of going quiet (v1.0.15 F2).
 */
private fun openAppDetailsSettings(context: android.content.Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            Toast.makeText(
                context, R.string.open_settings_failed, Toast.LENGTH_SHORT
            ).show()
        }
    } catch (_: Exception) {
        Toast.makeText(
            context, R.string.open_settings_failed, Toast.LENGTH_SHORT
        ).show()
    }
}

/**
 * The media permission the screen watch needs (v1.1.36 F1):
 * every permission requiredMediaPermissions lists for this
 * SDK — on Android 13+ that is images AND video, not just
 * images. The protection page and the audit page share this
 * one check, so one fix covers both rows.
 */
fun mediaPermissionGranted(context: android.content.Context): Boolean =
    requiredMediaPermissions(Build.VERSION.SDK_INT).all { permission ->
        ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

fun notificationPermissionGranted(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun ProtectionSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = {
                hapticClick(context)
                onCheckedChange(it)
            }
        )
    }
}

/**
 * Set / change / verify-off dialog. Steps: old PIN first
 * (change / verify-off), then the new PIN twice. The PIN
 * is only ever held in memory; what lands in Prefs is a
 * salted SHA-256 (see ProtectionLogic.kt).
 */
@Composable
private fun PinDialog(
    mode: PinDialogMode,
    onDone: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var step by rememberSaveable { mutableStateOf(if (mode == PinDialogMode.SET) 1 else 0) }
    var field by rememberSaveable { mutableStateOf("") }
    var firstNew by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    // Wrong-old-PIN lockout (v1.0.49 F1): the same counter
    // and 30-second lockout as the lock screen — the
    // dialog used to count nothing. Countdown mirrors
    // LockScreen: recompute from prefs every second.
    var lockoutLeft by remember { mutableStateOf(0) }
    LaunchedEffect(lockoutLeft) {
        if (lockoutLeft > 0) {
            delay(1000)
            val left = ((prefs.lockoutUntilMillis - System.currentTimeMillis()) / 1000)
                .toInt().coerceAtLeast(0)
            lockoutLeft = left
            if (left > 0) {
                error = context.getString(R.string.protection_lockout, left)
            } else {
                prefs.failedAttempts = 0
                error = null
            }
        }
    }
    LaunchedEffect(Unit) {
        lockoutLeft = ((prefs.lockoutUntilMillis - System.currentTimeMillis()) / 1000)
            .toInt().coerceAtLeast(0)
        if (lockoutLeft > 0) {
            error = context.getString(R.string.protection_lockout, lockoutLeft)
        }
    }

    val titleRes = when {
        mode == PinDialogMode.SET -> R.string.protection_set_pin
        mode == PinDialogMode.CHANGE -> R.string.protection_change_pin
        else -> R.string.protection_lock_title
    }
    val labelRes = when (step) {
        0 -> R.string.protection_pin_old
        1 -> R.string.protection_pin_title
        else -> R.string.protection_pin_confirm
    }

    fun submit() {
        when (step) {
            0 -> {
                if (lockoutLeft > 0) return
                if (verifyPin(field, prefs.pinSalt, prefs.pinHash)) {
                    prefs.failedAttempts = 0
                    prefs.lockoutUntilMillis = 0
                    if (mode == PinDialogMode.VERIFY_OFF) {
                        prefs.clearPin()
                        onDone()
                    } else {
                        field = ""
                        error = null
                        step = 1
                    }
                } else {
                    // Same failure counting as the lock
                    // screen (v1.0.49 F1): five wrong in a
                    // row locks the dialog for 30 seconds.
                    val now = System.currentTimeMillis()
                    val outcome = pinFailureOutcome(now, prefs.failedAttempts)
                    prefs.failedAttempts = outcome.failures
                    field = ""
                    error = context.getString(R.string.protection_pin_wrong)
                    hapticAlert(context)
                    val until = outcome.lockoutUntilMillis
                    if (until > 0) {
                        prefs.lockoutUntilMillis = until
                        lockoutLeft = ((until - now) / 1000).toInt().coerceAtLeast(0)
                        error = context.getString(
                            R.string.protection_lockout, lockoutLeft
                        )
                    }
                }
            }
            1 -> {
                if (!isValidPin(field)) {
                    error = context.getString(R.string.protection_pin_invalid)
                    return
                }
                firstNew = field
                field = ""
                error = null
                step = 2
            }
            else -> {
                if (field != firstNew) {
                    error = context.getString(R.string.protection_pin_mismatch)
                    return
                }
                val salt = generatePinSalt()
                prefs.setPin(salt, hashPin(field, salt))
                prefs.lockEnabled = true
                onDone()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column {
                OutlinedTextField(
                    value = field,
                    onValueChange = {
                        field = it.filter { c -> c.isDigit() }.take(PIN_MAX_LENGTH)
                        error = null
                    },
                    label = { Text(stringResource(labelRes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }, enabled = lockoutLeft <= 0) {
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
