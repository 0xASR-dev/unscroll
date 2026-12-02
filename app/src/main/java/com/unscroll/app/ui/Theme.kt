package com.unscroll.app.ui

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.unscroll.app.data.Category
import com.unscroll.app.data.ThemeMode

@Immutable
data class UnscrollTokens(
    val isDark: Boolean,
    val brandAccent: Color,
    val positive: Color,
    val positiveBar: Color,
    val warning: Color,
    val warningLine: Color,
    val danger: Color,
    val dangerBar: Color,
    val lateNightTint: Color,
    val chartNeutralBar: Color,
    val chartTrack: Color,
    val chartGuide: Color,
    val tipContainer: Color,
    val tipBorder: Color,
    val onTipContainer: Color,
    val tipBenefit: Color,
    val tactileHighlight: Color,
    val tactileShadow: Color,
    val insetShadow: Color,
    val insetHighlight: Color,
)

private val LightTokens = UnscrollTokens(
    isDark = false,
    brandAccent = Color(0xFF158A52),
    positive = Color(0xFF158A52),
    positiveBar = Color(0xFF28C77B),
    warning = Color(0xFFB06500),
    warningLine = Color(0xFFE59424),
    danger = Color(0xFFC83748),
    dangerBar = Color(0xFFE65363),
    lateNightTint = Color(0x14E65363),
    chartNeutralBar = Color(0xFFC9D4DF),
    chartTrack = Color(0xFFDDE5EE),
    chartGuide = Color(0xFFD0DAE4),
    tipContainer = Color(0xFFE1F3EA),
    tipBorder = Color(0xFFBCE2CE),
    onTipContainer = Color(0xFF162720),
    tipBenefit = Color(0xFF11633B),
    tactileHighlight = Color(0xEBFFFFFF),
    tactileShadow = Color(0x1F1E3248),
    insetShadow = Color(0x1C1E3248),
    insetHighlight = Color(0xD9FFFFFF),
)

private val DarkTokens = UnscrollTokens(
    isDark = true,
    brandAccent = Color(0xFF52EA9E),
    positive = Color(0xFF52EA9E),
    positiveBar = Color(0xFF4BE398),
    warning = Color(0xFFFFB838),
    warningLine = Color(0xFFFFB838),
    danger = Color(0xFFFF6473),
    dangerBar = Color(0xFFFF6473),
    lateNightTint = Color(0x1AFF6473),
    chartNeutralBar = Color(0xFF2B3842),
    chartTrack = Color(0xFF1E2830),
    chartGuide = Color(0xFF26333D),
    tipContainer = Color(0xFF132920),
    tipBorder = Color(0xFF234B3A),
    onTipContainer = Color(0xFFE7EFF2),
    tipBenefit = Color(0xFFA2E8C3),
    tactileHighlight = Color(0x14FFFFFF),
    tactileShadow = Color(0x73000000),
    insetShadow = Color(0x66000000),
    insetHighlight = Color(0x0DFFFFFF),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF179258),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5F3E3),
    onPrimaryContainer = Color(0xFF063820),
    secondary = Color(0xFF4B6270),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E8F0),
    onSecondaryContainer = Color(0xFF1A2933),
    tertiary = Color(0xFFB06500),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFEAF0F6),
    onBackground = Color(0xFF141E26),
    surface = Color(0xFFF3F7FB),
    onSurface = Color(0xFF141E26),
    surfaceVariant = Color(0xFFE1E8F0),
    onSurfaceVariant = Color(0xFF526270),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFE1E8F0),
    surfaceContainer = Color(0xFFEFF4F9),
    surfaceContainerHigh = Color(0xFFF4F8FC),
    surfaceContainerHighest = Color(0xFFD8E1EA),
    outline = Color(0xFF98A9B8),
    outlineVariant = Color(0xFFD8E2EC),
    error = Color(0xFFC83748),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE6E9),
    onErrorContainer = Color(0xFF63151F),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF52EA9E),
    onPrimary = Color(0xFF042917),
    primaryContainer = Color(0xFF163829),
    onPrimaryContainer = Color(0xFFB5F7D4),
    secondary = Color(0xFF9ABAC9),
    onSecondary = Color(0xFF10242E),
    secondaryContainer = Color(0xFF1E2931),
    onSecondaryContainer = Color(0xFFD5E4EC),
    tertiary = Color(0xFFFFB838),
    onTertiary = Color(0xFF2C1900),
    background = Color(0xFF0F161B),
    onBackground = Color(0xFFECF1F4),
    surface = Color(0xFF162027),
    onSurface = Color(0xFFECF1F4),
    surfaceVariant = Color(0xFF1F2B34),
    onSurfaceVariant = Color(0xFF93A1AD),
    surfaceContainerLowest = Color(0xFF0A1014),
    surfaceContainerLow = Color(0xFF0E151A),
    surfaceContainer = Color(0xFF162027),
    surfaceContainerHigh = Color(0xFF1A262E),
    surfaceContainerHighest = Color(0xFF24313B),
    outline = Color(0xFF3C4C59),
    outlineVariant = Color(0xFF25323C),
    error = Color(0xFFFF6473),
    onError = Color(0xFF3E0810),
    errorContainer = Color(0xFF3B1920),
    onErrorContainer = Color(0xFFFFB4BC),
)

private val UnscrollTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

private val UnscrollShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

val LocalUnscrollTokens = staticCompositionLocalOf { DarkTokens }

object UnscrollTheme {
    val tokens: UnscrollTokens
        @Composable get() = LocalUnscrollTokens.current
}

@Composable
fun UnscrollTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val tokens = if (darkTheme) DarkTokens else LightTokens

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, darkTheme) {
            val activity = view.context as? ComponentActivity
            if (activity != null) {
                activity.enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, 0x33000000)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, 0x33000000)
                    },
                )
            }
            val window = activity?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            onDispose {}
        }
    }

    CompositionLocalProvider(LocalUnscrollTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UnscrollTypography,
            shapes = UnscrollShapes,
            content = content,
        )
    }
}

fun scoreColor(score: Int, tokens: UnscrollTokens): Color = when {
    score >= 75 -> tokens.positive
    score >= 50 -> tokens.warning
    else -> tokens.danger
}

fun scoreStatusLabel(score: Int): String = when {
    score >= 75 -> "Balanced"
    score >= 50 -> "Moderate"
    else -> "Heavy"
}

fun categoryColor(category: Category, isDark: Boolean): Color = when (category) {
    Category.SOCIAL -> if (isDark) Color(0xFFE84D84) else Color(0xFFC92861)
    Category.VIDEO -> if (isDark) Color(0xFFFF6B6B) else Color(0xFFD63B3B)
    Category.GAMES -> if (isDark) Color(0xFFB978FF) else Color(0xFF7D42C9)
    Category.COMMUNICATION -> if (isDark) Color(0xFF39D977) else Color(0xFF178D46)
    Category.AUDIO -> if (isDark) Color(0xFF2AC769) else Color(0xFF137C41)
    Category.NEWS -> if (isDark) Color(0xFFFFB838) else Color(0xFFC26B00)
    Category.PRODUCTIVITY -> if (isDark) Color(0xFF5EAEFF) else Color(0xFF1D6FC2)
    Category.OTHER -> if (isDark) Color(0xFF8E97A4) else Color(0xFF637069)
}

/**
 * Restrained tactile raised surface for primary cards and active controls.
 * Pairs a soft elevation shadow with a subtle top highlight and crisp hairline border
 * so edges remain legible even where shadows are faint.
 */
@Composable
fun Modifier.tactileRaised(
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 6.dp,
): Modifier {
    val tokens = UnscrollTheme.tokens
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = tokens.tactileShadow,
            spotColor = tokens.tactileShadow,
        )
        .clip(shape)
        .background(containerColor, shape)
        .border(1.dp, borderColor, shape)
        .drawWithContent {
            drawContent()
            val stroke = 1.dp.toPx()
            val r = cornerRadius.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(tokens.tactileHighlight, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.45f,
                ),
                topLeft = Offset(stroke * 0.5f, stroke * 0.5f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = stroke),
            )
        }
}

/**
 * Recessed tactile well for segmented tracks, ring wells, and bar tracks.
 */
@Composable
fun Modifier.tactileInset(
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
): Modifier {
    val tokens = UnscrollTheme.tokens
    return this
        .clip(shape)
        .background(containerColor, shape)
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(tokens.insetShadow, borderColor, tokens.insetHighlight),
            ),
            shape = shape,
        )
}

/** Standard calm card surface without heavy embossing. */
@Composable
fun Modifier.unscrollCard(
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
): Modifier = this
    .clip(shape)
    .background(containerColor, shape)
    .border(1.dp, borderColor, shape)
