package com.debarshiputatunda.tvpdfdisplay.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.debarshiputatunda.tvpdfdisplay.core.model.SlideshowBackground

val DisplayBlue = Color(0xFF2F7DE1)
val DisplayNavy = Color(0xFF0B172A)
val DisplayTeal = Color(0xFF2AB7A9)
val DisplayPale = Color(0xFFEEF4FA)
val AccentOrange = Color(0xFFF39A23)
val AccentRed = Color(0xFF9D2235)
val PlayerBackground = Color(0xFF111D2F)

fun SlideshowBackground.toComposeColor(): Color = when (this) {
    SlideshowBackground.WHITE -> Color.White
    SlideshowBackground.BLACK -> Color.Black
    SlideshowBackground.DARK_GRAY -> Color(0xFF303030)
    SlideshowBackground.LIGHT_GRAY -> Color(0xFFD9D9D9)
    SlideshowBackground.ACCENT_ORANGE -> AccentOrange
    SlideshowBackground.ACCENT_RED -> AccentRed
}

private val DisplayColors = darkColorScheme(
    primary = DisplayBlue,
    onPrimary = Color.White,
    secondary = DisplayTeal,
    onSecondary = DisplayNavy,
    background = DisplayNavy,
    onBackground = Color.White,
    surface = Color(0xFF15243A),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF24364D),
    onSurfaceVariant = DisplayPale,
    error = Color(0xFFFFB4AB),
)

@Composable
fun TvPdfDisplayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DisplayColors,
        typography = Typography(),
        content = content,
    )
}
