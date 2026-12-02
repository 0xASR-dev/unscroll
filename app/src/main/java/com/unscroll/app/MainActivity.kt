package com.unscroll.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.unscroll.app.data.AppSettings
import com.unscroll.app.data.ThemeMode
import com.unscroll.app.ui.AppRoot
import com.unscroll.app.ui.UnscrollTheme

class MainActivity : ComponentActivity() {
    // Bumped on every resume so the screen re-checks permissions and reloads data
    // after the user returns from Settings.
    private var resumeTick by mutableIntStateOf(0)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settings = AppSettings(this)
        themeMode = settings.themeMode
        val startOffset = intent.getIntExtra("dayOffset", 0)
        setContent {
            UnscrollTheme(themeMode = themeMode) {
                AppRoot(
                    resumeTick = resumeTick,
                    startDayOffset = startOffset,
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        settings.themeMode = mode
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}
