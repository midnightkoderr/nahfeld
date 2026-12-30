package com.nahfeld.ui

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val dynamicColorSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** The colours of the default app icon. */
private val IconColors = darkColorScheme(
    primary = Color(0xFF5CF2E3),
    onPrimary = Color(0xFF003732),
    primaryContainer = Color(0xFF005049),
    onPrimaryContainer = Color(0xFFA5FFF4),
    secondary = Color(0xFFABC7FF),
    onSecondary = Color(0xFF0B305F),
    secondaryContainer = Color(0xFF284777),
    onSecondaryContainer = Color(0xFFD7E3FF),
    tertiary = Color(0xFFDDB8FF),
    onTertiary = Color(0xFF451B70),
    tertiaryContainer = Color(0xFF5D3589),
    onTertiaryContainer = Color(0xFFF1DBFF),
    onBackground = Color(0xFFE2E2E6),
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF2B2D33),
    onSurfaceVariant = Color(0xFFC3C6CF),
    surfaceContainerLow = Color(0xFF101114),
    surfaceContainer = Color(0xFF15171A),
    surfaceContainerHigh = Color(0xFF1D1F23),
    surfaceContainerHighest = Color(0xFF282A2E),
    outline = Color(0xFF8D9199),
    outlineVariant = Color(0xFF43474E),
)

/** Always dark, on pure black. Without dynamic colour the cards are black too, with an outline. */
@Composable
fun NahfeldTheme(dynamicColor: Boolean, content: @Composable () -> Unit) {
    val dynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        IconColors
    }
    CompositionLocalProvider(LocalOutlinedCards provides !dynamic) {
        MaterialTheme(
            colors.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceDim = Color.Black,
                surfaceContainerLowest = Color.Black,
            ),
            content = content,
        )
    }
}
