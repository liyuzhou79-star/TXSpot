package com.txspot.android

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Shared motion + haptics (v1.0.1). The bouncy spring is the
 * TuxunDL feel — a little overshoot, damping below 1 — only
 * the parameter feel is borrowed, not the code.
 */
fun <T> bouncySpring() = spring<T>(dampingRatio = 0.5f, stiffness = 400f)

/** Light tap feedback, or nothing when the user switched haptics off in Settings. */
fun hapticClick(context: Context) {
    if (!Prefs(context).hapticsEnabled) return
    vibrateClick(context)
}

/** Heavier feedback for key actions: starting / stopping a feed. */
fun hapticHeavy(context: Context) {
    if (!Prefs(context).hapticsEnabled) return
    vibrateHeavy(context)
}

/**
 * Long-press feedback: a 50 ms pulse, the long-press
 * standard feel (the HapticFeedbackConstants.LONG_PRESS
 * short buzz), between the 30 ms tap and the 70 ms
 * start/stop buzz so the three are tellable apart.
 * Follows the Settings haptics switch like the others.
 */
fun hapticLongPress(context: Context) {
    if (!Prefs(context).hapticsEnabled) return
    vibrateLongPress(context)
}

/**
 * A hard buzz that ignores the haptics switch: the app
 * lock screen's wrong-PIN warning is a security signal,
 * and a security signal must not be switchable off.
 */
fun hapticAlert(context: Context) {
    vibrateHeavy(context)
}

/**
 * The Settings "test vibration" button: two clear pulses, so
 * the user can tell at once whether vibration works at all.
 * Ignores the haptics switch on purpose — it tests the
 * hardware path, not the setting.
 */
fun hapticTest(context: Context) {
    try {
        val vibrator = vibratorOf(context) ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 60, 60, 60),
                    intArrayOf(0, VibrationEffect.DEFAULT_AMPLITUDE, 0, VibrationEffect.DEFAULT_AMPLITUDE),
                    -1
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 60, 60, 60), -1)
        }
    } catch (_: Exception) {
    }
}

private fun vibratorOf(context: Context): Vibrator? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager)
                .defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * A light tap: a 30 ms pulse at full amplitude. The old code
 * used createPredefined(EFFECT_CLICK) only — a ~10 ms tick
 * that is easy to miss, and without the VIBRATE permission
 * the call was refused and the exception swallowed silently,
 * so the phone never buzzed at all (v1.0.4 F5).
 */
private fun vibrateClick(context: Context) {
    try {
        val vibrator = vibratorOf(context) ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                vibrator.vibrate(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                )
                return
            } catch (_: Exception) {
                // Fall through to the explicit pulse below.
            }
        }
        vibrator.vibrate(
            VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    } catch (_: Exception) {
    }
}

/** A heavy tap: a 70 ms pulse, clearly stronger than a click. */
private fun vibrateHeavy(context: Context) {
    try {
        val vibrator = vibratorOf(context) ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                vibrator.vibrate(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                )
                return
            } catch (_: Exception) {
                // Fall through to the explicit pulse below.
            }
        }
        vibrator.vibrate(
            VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    } catch (_: Exception) {
    }
}

/** A long-press pulse: 50 ms, between a click and a heavy tap. */
private fun vibrateLongPress(context: Context) {
    try {
        val vibrator = vibratorOf(context) ?: return
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(
            VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    } catch (_: Exception) {
    }
}

/**
 * Press feedback for a clickable row or card: shrink to 0.96
 * while pressed, spring back on release. The Material 3
 * ripple stays — this only adds the scale, and a light tap
 * buzz. Buttons use the Press* wrappers below instead, so
 * the click is never double-handled.
 */
fun Modifier.pressable(onClick: () -> Unit): Modifier = composed {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "pressScale"
    )
    this
        .scale(scale)
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current
        ) {
            hapticClick(context)
            onClick()
        }
}

@Composable
private fun pressScaleSource(): Pair<MutableInteractionSource, Float> {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "pressScale"
    )
    return interactionSource to scale
}

/** A filled button with press-scale + a light tap buzz. */
@Composable
fun PressButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val context = LocalContext.current
    val (interactionSource, scale) = pressScaleSource()
    Button(
        onClick = { hapticClick(context); onClick() },
        modifier = modifier.scale(scale),
        enabled = enabled,
        interactionSource = interactionSource,
        content = content
    )
}

/** An outlined button with press-scale + a light tap buzz. */
@Composable
fun PressOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val context = LocalContext.current
    val (interactionSource, scale) = pressScaleSource()
    OutlinedButton(
        onClick = { hapticClick(context); onClick() },
        modifier = modifier.scale(scale),
        enabled = enabled,
        interactionSource = interactionSource,
        contentPadding = contentPadding,
        content = content
    )
}

/** A text button with press-scale + a light tap buzz. */
@Composable
fun PressTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val context = LocalContext.current
    val (interactionSource, scale) = pressScaleSource()
    TextButton(
        onClick = { hapticClick(context); onClick() },
        modifier = modifier.scale(scale),
        enabled = enabled,
        interactionSource = interactionSource,
        content = content
    )
}

/** An icon button with press-scale + a light tap buzz. */
@Composable
fun PressIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val (interactionSource, scale) = pressScaleSource()
    IconButton(
        onClick = { hapticClick(context); onClick() },
        modifier = modifier.scale(scale),
        enabled = enabled,
        interactionSource = interactionSource,
        content = content
    )
}

/**
 * A thin scrollbar thumb for a scrollable column (terms,
 * changelog). The thumb height is the visible fraction of
 * the content; its position follows the scroll state.
 * Nothing is drawn when the content fits on screen.
 */
@Composable
fun VerticalScrollbar(
    state: ScrollState,
    modifier: Modifier = Modifier
) {
    if (state.maxValue <= 0) return
    BoxWithConstraints(modifier = modifier.fillMaxHeight()) {
        val density = LocalDensity.current
        val trackPx = with(density) { maxHeight.toPx() }
        // The bar fills the visible column, so the track
        // height is the viewport height in pixels.
        val viewport = trackPx
        val total = viewport + state.maxValue
        val fraction = (viewport / total).coerceIn(0.1f, 1f)
        val thumbPx = trackPx * fraction
        val offsetPx = (state.value.toFloat() / state.maxValue) * (trackPx - thumbPx)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, offsetPx.roundToInt()) }
                .width(4.dp)
                .height(with(density) { thumbPx.toDp() })
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        )
    }
}
