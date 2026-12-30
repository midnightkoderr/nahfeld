package com.nahfeld.ui

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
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
    outline = Color(0xFF8D9199),
)

/** For all outlines, so that they stay neutral with dynamic colour too. */
private val OutlineGrey = Color(0xFF47474A)

/** Always dark, with every surface in pure black. Outlines tell surfaces apart; only buttons are filled. */
@Composable
fun NahfeldTheme(dynamicColor: Boolean, content: @Composable () -> Unit) {
    val colors = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        IconColors
    }
    MaterialTheme(
        colors.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color.Black,
            surfaceContainer = Color.Black,
            surfaceContainerHigh = Color.Black,
            surfaceContainerHighest = Color.Black,
            outlineVariant = OutlineGrey,
        ),
        content = content,
    )
}
