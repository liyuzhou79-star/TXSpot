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

/** Two screens, no navigation library needed at this size. */
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapContextWithLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TXSpotTheme {
                var screen by remember { mutableStateOf("home") }
                if (screen == "settings") {
                    SettingsScreen(
                        onBack = { screen = "home" },
                        onLanguageChanged = { recreate() }
                    )
                } else {
                    MapScreen(onOpenSettings = { screen = "settings" })
                }
            }
        }
    }
}
