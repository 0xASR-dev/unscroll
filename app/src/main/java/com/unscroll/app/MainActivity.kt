package com.unscroll.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.unscroll.app.ui.AppRoot
import com.unscroll.app.ui.UnscrollTheme

class MainActivity : ComponentActivity() {
    // Bumped on every resume so the screen re-checks permissions and reloads data
    // after the user returns from Settings.
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startOffset = intent.getIntExtra("dayOffset", 0)
        setContent {
            UnscrollTheme {
                AppRoot(resumeTick = resumeTick, startDayOffset = startOffset)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}
