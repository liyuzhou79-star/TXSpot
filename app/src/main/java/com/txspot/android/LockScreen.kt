package com.txspot.android

import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The app lock screen (v1.0.8 F9). It covers every page
 * until the PIN (or fingerprint) opens it.
 *
 * PIN pad is custom keys, not the system keyboard. A wrong
 * PIN shakes the dots, buzzes hard and says so; five wrong
 * in a row locks the pad for 30 seconds. Lock-screen
 * vibration ignores the haptics switch on purpose — a
 * security warning must not be switchable off.
 */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    val activity = context as? FragmentActivity

    var entered by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    var lockoutLeft by remember { mutableStateOf(0) }
    // The forgot-PIN dialog survives a rotation (v1.0.37
    // F1): it used to vanish mid-confirm.
    var showForgot by rememberSaveable { mutableStateOf(false) }
    val shakeX = remember { Animatable(0f) }

    // Countdown while the pad is locked out.
    LaunchedEffect(lockoutLeft) {
        if (lockoutLeft > 0) {
            delay(1000)
            val left = ((prefs.lockoutUntilMillis - System.currentTimeMillis()) / 1000)
                .toInt().coerceAtLeast(0)
            lockoutLeft = left
            if (left == 0) {
                prefs.failedAttempts = 0
                // Clear the stale "wrong PIN" line too (v1.0.83
                // F1): without this, the countdown ending
                // un-hides the error from the 5th wrong
                // attempt even though nothing was typed since.
                // The protection page's PIN dialog already
                // does this on its own countdown.
                error = false
            }
        }
    }
    LaunchedEffect(Unit) {
        lockoutLeft = ((prefs.lockoutUntilMillis - System.currentTimeMillis()) / 1000)
            .toInt().coerceAtLeast(0)
    }

    val biometricReady = prefs.biometricEnabled && activity != null &&
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == BiometricManager.BIOMETRIC_SUCCESS

    fun showBiometric() {
        val host = activity ?: return
        val prompt = BiometricPrompt(
            host,
            ContextCompat.getMainExecutor(host),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    prefs.failedAttempts = 0
                    prefs.lockoutUntilMillis = 0
                    onUnlocked()
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(context.getString(R.string.protection_biometric_title))
                .setSubtitle(context.getString(R.string.protection_biometric_subtitle))
                .setNegativeButtonText(
                    context.getString(R.string.protection_biometric_negative)
                )
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG
                )
                .build()
        )
    }

    // Fingerprint first: one tap less when it is on.
    LaunchedEffect(biometricReady) {
        if (biometricReady) showBiometric()
    }

    fun submit(pin: String) {
        if (lockoutLeft > 0) return
        if (verifyPin(pin, prefs.pinSalt, prefs.pinHash)) {
            prefs.failedAttempts = 0
            prefs.lockoutUntilMillis = 0
            entered = ""
            onUnlocked()
        } else {
            val now = System.currentTimeMillis()
            val outcome = pinFailureOutcome(now, prefs.failedAttempts)
            prefs.failedAttempts = outcome.failures
            entered = ""
            error = true
            hapticAlert(context)
            scope.launch {
                shakeX.animateTo(14f, tween(60))
                shakeX.animateTo(-14f, tween(60))
                shakeX.animateTo(10f, tween(60))
                shakeX.animateTo(-10f, tween(60))
                shakeX.animateTo(0f, tween(60))
            }
            val until = outcome.lockoutUntilMillis
            if (until > 0) {
                prefs.lockoutUntilMillis = until
                lockoutLeft = ((until - now) / 1000)
                    .toInt().coerceAtLeast(0)
            }
        }
    }

    fun pressDigit(digit: String) {
        if (lockoutLeft > 0) return
        error = false
        if (entered.length >= PIN_MAX_LENGTH) return
        val next = entered + digit
        entered = next
        if (next.length == PIN_MAX_LENGTH) submit(next)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Text(
                text = stringResource(R.string.lock_screen_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.lock_screen_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            Spacer(Modifier.height(32.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.offset {
                    IntOffset(shakeX.value.roundToInt(), 0)
                }
            ) {
                repeat(PIN_MAX_LENGTH) { index ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                if (index < entered.length) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                    )
                }
            }
            if (error && lockoutLeft <= 0) {
                Text(
                    text = stringResource(R.string.protection_pin_wrong),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
            if (lockoutLeft > 0) {
                Text(
                    text = stringResource(R.string.protection_lockout, lockoutLeft),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
            Spacer(Modifier.height(32.dp))
            val enabled = lockoutLeft <= 0
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9").chunked(3)
                .forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        row.forEach { digit ->
                            PinKey(
                                label = digit,
                                enabled = enabled,
                                onClick = { pressDigit(digit) }
                            )
                        }
                    }
                }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                if (biometricReady) {
                    IconButton(
                        onClick = { showBiometric() },
                        enabled = enabled,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Icon(
                            Icons.Filled.Fingerprint,
                            contentDescription = stringResource(
                                R.string.lock_screen_fingerprint
                            ),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.size(72.dp))
                }
                PinKey(label = "0", enabled = enabled, onClick = { pressDigit("0") })
                IconButton(
                    onClick = {
                        if (entered.isNotEmpty()) {
                            entered = entered.dropLast(1)
                            error = false
                        }
                    },
                    enabled = enabled,
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        Icons.Filled.Backspace,
                        contentDescription = stringResource(R.string.delete),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { submit(entered) },
                enabled = enabled && entered.length in PIN_MIN_LENGTH..PIN_MAX_LENGTH,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.confirm))
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { showForgot = true }) {
                Text(stringResource(R.string.protection_forgot_pin))
            }
        }
    }

    if (showForgot) {
        AlertDialog(
            onDismissRequest = { showForgot = false },
            title = { Text(stringResource(R.string.protection_forgot_title)) },
            text = { Text(stringResource(R.string.protection_forgot_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showForgot = false
                    wipeAppDataAndRestart(context)
                }) {
                    Text(stringResource(R.string.protection_forgot_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgot = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun PinKey(label: String, enabled: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    Button(
        onClick = {
            hapticClick(context)
            onClick()
        },
        enabled = enabled,
        modifier = Modifier.size(72.dp),
        shape = CircleShape
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge)
    }
}

/**
 * Erase everything — prefs, files, cache — and restart as
 * if freshly installed. This is the only way back from a
 * forgotten PIN: there is no account and no recovery.
 */
fun wipeAppDataAndRestart(context: Context) {
    try {
        context.getSharedPreferences("txspot", Context.MODE_PRIVATE)
            .edit().clear().apply()
        context.filesDir.deleteRecursively()
        context.cacheDir.deleteRecursively()
    } catch (_: Exception) {
    }
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
    context.startActivity(intent)
    Process.killProcess(Process.myPid())
}
