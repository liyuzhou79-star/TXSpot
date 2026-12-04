package com.txspot.android

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * First launch after an update: terms first, then what's
 * new (v1.0.4). A floating card, not full screen; it cannot
 * be dismissed by back or by tapping outside — only by
 * walking through it. The record is written only when the
 * second step is closed, so killing the app mid-way shows
 * it again next launch.
 */
@Composable
fun TermsPopup(onDone: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.8f),
            shape = RoundedCornerShape(28.dp)
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(240, easing = FastOutSlowInEasing))
                },
                label = "terms-step"
            ) { targetStep ->
                if (targetStep == 0) {
                    TermsStep(onAgreed = { step = 1 })
                } else {
                    WhatsNewStep(onDone = onDone)
                }
            }
        }
    }
}

/** Step 1: read for 5 seconds, tick the box, confirm. */
@Composable
private fun TermsStep(onAgreed: () -> Unit) {
    val scrollState = rememberScrollState()
    var secondsLeft by rememberSaveable { mutableIntStateOf(5) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            text = stringResource(R.string.terms_title),
            style = MaterialTheme.typography.titleLarge
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = stringResource(R.string.terms_text),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            VerticalScrollbar(
                state = scrollState,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        if (secondsLeft > 0) {
            Text(
                text = stringResource(R.string.terms_read_seconds, secondsLeft),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Checkbox(
                checked = agreed,
                onCheckedChange = { agreed = it },
                enabled = secondsLeft == 0
            )
            Text(
                text = stringResource(R.string.terms_agree),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        Button(
            onClick = onAgreed,
            enabled = agreed,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Text(stringResource(R.string.confirm))
        }
    }
}

/** Step 2: this version's changes. One tap closes it. */
@Composable
private fun WhatsNewStep(onDone: () -> Unit) {
    val scrollState = rememberScrollState()
    val entry = CHANGELOG.first()
    val isZh = Locale.getDefault().language.startsWith("zh")
    val bullets = if (isZh) entry.zh else entry.en
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            text = stringResource(R.string.update_whats_new, entry.version),
            style = MaterialTheme.typography.titleLarge
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                bullets.forEach { bullet ->
                    Text(
                        text = "• $bullet",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            VerticalScrollbar(
                state = scrollState,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Text(stringResource(R.string.update_got_it))
        }
    }
}
