package com.txspot.android

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.txspot.android.ui.theme.TXSpotTheme

/** Six screens, no navigation library needed at this size. */
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapContextWithLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TXSpotTheme {
                var screen by remember { mutableStateOf("home") }
                // Route edit mode: long-pressing the map adds a
                // stop to the draft route instead of moving the
                // pin. Turned on from the route page's "add stops
                // on the map" button; only lives for this run.
                var routeEditMode by remember { mutableStateOf(false) }
                // Marks edit mode: the same idea for multi-mark
                // mode — a long-press adds a mark (up to 100)
                // instead of moving the pin.
                var marksEditMode by remember { mutableStateOf(false) }
                // Opening Settings from the marks page jumps
                // straight to the disguise sub-page.
                var settingsDisguise by remember { mutableStateOf(false) }
                // A point picked on the Favorites / History page,
                // handed to the home screen to move the pin (and
                // maybe start mocking) when we navigate back.
                var pending by remember { mutableStateOf<PendingPoint?>(null) }
                fun go(next: String) {
                    screen = next
                }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        // Leaving home slides the new page in
                        // from the right; coming back home slides
                        // it in from the left.
                        val inFrom = if (targetState != "home") 1 else -1
                        (slideInHorizontally(tween(250)) { it * inFrom } + fadeIn(tween(250)))
                            .togetherWith(
                                slideOutHorizontally(tween(250)) { -it * inFrom } +
                                    fadeOut(tween(250))
                            )
                    },
                    label = "screenSwitch"
                ) { current ->
                    when (current) {
                    "settings" -> SettingsScreen(
                        onBack = {
                            settingsDisguise = false
                            go("home")
                        },
                        onLanguageChanged = { recreate() },
                        onOpenTimers = { go("timers") },
                        openDisguise = settingsDisguise
                    )
                    "favorites" -> FavoritesScreen(
                        onBack = { go("home") },
                        onUsePoint = {
                            pending = it
                            go("home")
                        }
                    )
                    "history" -> HistoryScreen(
                        onBack = { go("home") },
                        onUsePoint = {
                            pending = it
                            go("home")
                        }
                    )
                    "timers" -> TimerScreen(
                        onBack = { go("home") }
                    )
                    "routes" -> RouteScreen(
                        onBack = { go("home") },
                        onEditOnMap = {
                            routeEditMode = true
                            go("home")
                        }
                    )
                    "marks" -> MarksScreen(
                        onBack = { go("home") },
                        onEditOnMap = {
                            marksEditMode = true
                            go("home")
                        },
                        onOpenDisguise = {
                            settingsDisguise = true
                            go("settings")
                        }
                    )
                    else -> MapScreen(
                        onOpenSettings = {
                            settingsDisguise = false
                            go("settings")
                        },
                        onOpenFavorites = { go("favorites") },
                        onOpenHistory = { go("history") },
                        onOpenTimers = { go("timers") },
                        onOpenRoutes = { go("routes") },
                        onOpenMarks = { go("marks") },
                        routeEditMode = routeEditMode,
                        onRouteEditModeChange = { routeEditMode = it },
                        marksEditMode = marksEditMode,
                        onMarksEditModeChange = { marksEditMode = it },
                        pendingPoint = pending,
                        onPendingConsumed = { pending = null }
                    )
                    }
                }
            }
        }
    }
}
