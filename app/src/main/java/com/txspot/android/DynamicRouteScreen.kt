package com.txspot.android

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * The merged "dynamic route" page (v1.1.38): the old
 * route page and the old multi-mark page are one page
 * now, with a mode switch at the top. The two modes
 * keep their own content, drafts and walking behaviour
 * exactly — only the entry and the shell are shared.
 * The mode survives a rotation (rememberSaveable);
 * switching modes never stops a walk in progress.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicRouteScreen(
    initialMode: String,
    onBack: () -> Unit,
    onEditOnMap: () -> Unit,
    onOpenDisguise: () -> Unit,
    onModeChange: (String) -> Unit = {}
) {
    var mode by rememberSaveable {
        mutableStateOf(resolveDynamicMode(initialMode, KIND_ROUTE))
    }

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.dynamic_route)) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Mode switch: the same official M3 segmented
            // control the speed and end-mode capsules use.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 4.dp)
            ) {
                CapsuleRow(
                    options = listOf(
                        stringResource(R.string.route) to (mode == KIND_ROUTE),
                        stringResource(R.string.marks) to (mode == KIND_MARKS)
                    ),
                    onSelect = { index ->
                        val next = if (index == 0) KIND_ROUTE else KIND_MARKS
                        mode = next
                        // Write the flip back to the host
                        // (v1.1.44 F3): the mode used to live
                        // only in this page — the home button
                        // reopened the old half, and "add on
                        // the map" opened the wrong edit mode.
                        onModeChange(next)
                    }
                )
            }
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    val inFrom = if (targetState == KIND_MARKS) 1 else -1
                    (slideInHorizontally(tween(250)) { it * inFrom } + fadeIn(tween(250)))
                        .togetherWith(
                            slideOutHorizontally(tween(250)) { -it * inFrom } +
                                fadeOut(tween(250))
                        )
                },
                label = "dynamicModeSwitch",
                modifier = Modifier.weight(1f)
            ) { currentMode ->
                if (currentMode == KIND_ROUTE) {
                    RouteScreenContent(
                        modifier = Modifier.fillMaxSize(),
                        onBack = onBack,
                        onEditOnMap = onEditOnMap
                    )
                } else {
                    MarksScreenContent(
                        modifier = Modifier.fillMaxSize(),
                        onBack = onBack,
                        onEditOnMap = onEditOnMap,
                        onOpenDisguise = onOpenDisguise
                    )
                }
            }
        }
    }
}
