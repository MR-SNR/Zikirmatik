package com.mirac.zikirmatik.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldNightBg = Color(0xFF071A15)
val EmeraldSurface = Color(0xFF0F2922)
val EmeraldCard = Color(0xFF15372E)
val EmeraldPrimary = Color(0xFF28B88D)
val GoldAccent = Color(0xFFE7C267)
val TextOnDark = Color(0xFFF3F8F6)
val MutedOnDark = Color(0xFFA2BEB5)

val LightBg = Color(0xFFF4F8F6)
val LightSurface = Color(0xFFFFFFFF)
val LightCard = Color(0xFFE7F2EE)
val LightPrimary = Color(0xFF0F7A5B)
val GoldAccentLight = Color(0xFFB5851E)
val TextOnLight = Color(0xFF0E241E)
val MutedOnLight = Color(0xFF4D6B62)

private val DarkColors = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF042219),
    secondary = GoldAccent,
    onSecondary = Color(0xFF271D04),
    background = EmeraldNightBg,
    onBackground = TextOnDark,
    surface = EmeraldSurface,
    onSurface = TextOnDark,
    surfaceVariant = EmeraldCard,
    onSurfaceVariant = MutedOnDark,
    error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    secondary = GoldAccentLight,
    onSecondary = Color.White,
    background = LightBg,
    onBackground = TextOnLight,
    surface = LightSurface,
    onSurface = TextOnLight,
    surfaceVariant = LightCard,
    onSurfaceVariant = MutedOnLight,
    error = Color(0xFFD63B3B)
)

@Composable
fun ZikirmatikTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
