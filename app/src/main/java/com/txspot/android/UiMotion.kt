package com.txspot.android

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext

/**
 * Shared motion + haptics (v1.0.1). The bouncy spring is the
 * TuxunDL feel — a little overshoot, damping below 1 — only
 * the parameter feel is borrowed, not the code.
 */
fun <T> bouncySpring() = spring<T>(dampingRatio = 0.5f, stiffness = 400f)

/** Light tap feedback, or nothing when the user switched haptics off in Settings. */
fun hapticClick(context: Context) {
    if (!Prefs(context).hapticsEnabled) return
    vibrate(context, VibrationEffect.EFFECT_CLICK)
}

/** Heavier feedback for key actions: starting / stopping a feed. */
fun hapticHeavy(context: Context) {
    if (!Prefs(context).hapticsEnabled) return
    vibrate(context, VibrationEffect.EFFECT_HEAVY_CLICK)
}

private fun vibrate(context: Context, effectId: Int) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager)
                .defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(effectId)
        } else {
            @Suppress("DEPRECATION")
            VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        vibrator.vibrate(effect)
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
        // No explicit indication: clickable's default is
        // LocalIndication.current, so the Material 3 ripple
        // stays exactly as it is.
        .clickable(
            interactionSource = interactionSource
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
    content: @Composable RowScope.() -> Unit
) {
    val context = LocalContext.current
    val (interactionSource, scale) = pressScaleSource()
    OutlinedButton(
        onClick = { hapticClick(context); onClick() },
        modifier = modifier.scale(scale),
        enabled = enabled,
        interactionSource = interactionSource,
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
