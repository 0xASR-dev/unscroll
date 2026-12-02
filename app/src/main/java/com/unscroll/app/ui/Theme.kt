package com.unscroll.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Mint = Color(0xFF7CF29C)
val Amber = Color(0xFFFFB020)
val Coral = Color(0xFFFF5A5A)
val Bg = Color(0xFF0E1116)
val Card = Color(0xFF171B22)
val CardHi = Color(0xFF20252E)
val Muted = Color(0xFF8A8F98)

private val scheme = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF00210E),
    secondary = Amber,
    background = Bg,
    onBackground = Color(0xFFE8EAED),
    surface = Card,
    onSurface = Color(0xFFE8EAED),
    surfaceVariant = CardHi,
    onSurfaceVariant = Muted,
    error = Coral,
)

@Composable
fun UnscrollTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}

fun scoreColor(score: Int): Color = when {
    score >= 75 -> Mint
    score >= 50 -> Amber
    else -> Coral
}
