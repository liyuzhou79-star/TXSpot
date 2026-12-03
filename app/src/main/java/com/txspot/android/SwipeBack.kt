package com.txspot.android

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Edge swipe back, shared by every second-level page (settings
 * main, settings sub-pages, favorites, history). A drag that
 * starts within 32dp of the left edge pulls the whole page
 * along with the finger; letting go past 35% of the width goes
 * back, otherwise it springs back. Drags starting further in
 * or moving vertically are left alone, so lists keep scrolling.
 * The system back key / gesture still works via BackHandler
 * on each page — this is only the finger-following extra.
 */
@Composable
fun SwipeBackPage(
    onBack: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val edgePx = with(LocalDensity.current) { 32.dp.toPx() }
    var tracking by remember { mutableFloatStateOf(-1f) }

    Box(
        modifier = Modifier
            .onSizeChanged { widthPx = it.width.toFloat() }
            .graphicsLayer { translationX = offset.value }
            .pointerInput(onBack) {
                detectHorizontalDragGestures(
                    onDragStart = { pos ->
                        // Only a drag that starts at the left
                        // edge is a back gesture.
                        tracking = if (pos.x <= edgePx) 0f else -1f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        if (tracking >= 0f && widthPx > 0f) {
                            scope.launch {
                                offset.snapTo(
                                    (offset.value + dragAmount).coerceIn(0f, widthPx)
                                )
                            }
                        }
                    },
                    onDragEnd = {
                        if (tracking >= 0f && widthPx > 0f) {
                            scope.launch {
                                if (offset.value > widthPx * 0.35f) {
                                    offset.animateTo(widthPx, tween(150))
                                    onBack()
                                } else {
                                    offset.animateTo(
                                        0f,
                                        spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        }
                        tracking = -1f
                    },
                    onDragCancel = {
                        if (tracking >= 0f) {
                            scope.launch {
                                offset.animateTo(
                                    0f,
                                    spring(stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                        tracking = -1f
                    }
                )
            },
        content = content
    )
}
