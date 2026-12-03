package com.txspot.android

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.txspot.android.ui.theme.TXSpotTheme

/** Four screens, no navigation library needed at this size. */
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapContextWithLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TXSpotTheme {
                var screen by remember { mutableStateOf("home") }
                // A point picked on the Favorites / History page,
                // handed to the home screen to move the pin (and
                // maybe start mocking) when we navigate back.
                var pending by remember { mutableStateOf<PendingPoint?>(null) }
                when (screen) {
                    "settings" -> SettingsScreen(
                        onBack = { screen = "home" },
                        onLanguageChanged = { recreate() },
                        onOpenTimers = { screen = "timers" }
                    )
                    "favorites" -> FavoritesScreen(
                        onBack = { screen = "home" },
                        onUsePoint = {
                            pending = it
                            screen = "home"
                        }
                    )
                    "history" -> HistoryScreen(
                        onBack = { screen = "home" },
                        onUsePoint = {
                            pending = it
                            screen = "home"
                        }
                    )
                    "timers" -> TimerScreen(
                        onBack = { screen = "home" }
                    )
                    else -> MapScreen(
                        onOpenSettings = { screen = "settings" },
                        onOpenFavorites = { screen = "favorites" },
                        onOpenHistory = { screen = "history" },
                        onOpenTimers = { screen = "timers" },
                        pendingPoint = pending,
                        onPendingConsumed = { pending = null }
                    )
                }
            }
        }
    }
}
