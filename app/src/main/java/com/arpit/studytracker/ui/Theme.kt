package com.arpit.studytracker.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.arpit.studytracker.data.ThemeMode

/**
 * Material 3 Expressive theme for Study Tracker, matching the dark-first
 * look of Arpit's reference screenshot: deep charcoal surfaces, vivid
 * subject-colour accents, large rounded cards. Supports System/Light/Dark.
 */

val StudyBlue = Color(0xFF42A5F5)
val StudyPurple = Color(0xFFAB47BC)
val StudyAmber = Color(0xFFFFB86B)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FB8FF),
    onPrimary = Color(0xFF06233F),
    primaryContainer = Color(0xFF123A5E),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = Color(0xFFCE93D8),
    onSecondary = Color(0xFF3A0A42),
    secondaryContainer = Color(0xFF4A235A),
    onSecondaryContainer = Color(0xFFF3D9F7),
    tertiary = StudyAmber,
    onTertiary = Color(0xFF472A00),
    tertiaryContainer = Color(0xFF6B4300),
    onTertiaryContainer = Color(0xFFFFDDB3),
    background = Color(0xFF0B0D10),
    onBackground = Color(0xFFF4F6F8),
    surface = Color(0xFF15181D),
    onSurface = Color(0xFFF4F6F8),
    surfaceVariant = Color(0xFF1E2229),
    onSurfaceVariant = Color(0xFFA7B0BA),
    surfaceDim = Color(0xFF0B0D10),
    surfaceBright = Color(0xFF272D36),
    surfaceContainerLowest = Color(0xFF08090C),
    surfaceContainerLow = Color(0xFF101317),
    surfaceContainer = Color(0xFF15181D),
    surfaceContainerHigh = Color(0xFF1E2229),
    surfaceContainerHighest = Color(0xFF272D36),
    outline = Color(0xFF3C454F),
    outlineVariant = Color(0xFF2A313A),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3D0A06),
    errorContainer = Color(0xFF5C1A14),
    onErrorContainer = Color(0xFFFFDAD4),
    inverseSurface = Color(0xFFF4F6F8),
    inverseOnSurface = Color(0xFF10141A),
    inversePrimary = Color(0xFF1565C0),
    scrim = Color.Black
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = Color(0xFF06233F),
    secondary = Color(0xFF7B1FA2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3D9F7),
    onSecondaryContainer = Color(0xFF3A0A42),
    tertiary = Color(0xFFB26A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3B8),
    onTertiaryContainer = Color(0xFF3A2400),
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF10141A),
    surface = Color.White,
    onSurface = Color(0xFF10141A),
    surfaceVariant = Color(0xFFE8EDF3),
    onSurfaceVariant = Color(0xFF57636F),
    surfaceDim = Color(0xFFDDE4EC),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F3F8),
    surfaceContainer = Color(0xFFE8EDF3),
    surfaceContainerHigh = Color(0xFFDFE6EF),
    surfaceContainerHighest = Color(0xFFD3DCE7),
    outline = Color(0xFFB9C4D1),
    outlineVariant = Color(0xFFD3DCE7),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF10141A),
    inverseOnSurface = Color(0xFFF4F6F8),
    inversePrimary = Color(0xFF7FB8FF),
    scrim = Color.Black
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StudyTrackerTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    MaterialExpressiveTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        typography = Typography(),
        content = content
    )
}
