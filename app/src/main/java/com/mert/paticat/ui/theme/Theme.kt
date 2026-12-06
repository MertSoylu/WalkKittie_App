package com.mert.paticat.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private fun materialScheme(c: KittieColors) = if (c.isDark) {
    darkColorScheme(
        primary = c.tangerine, onPrimary = c.onAccent,
        secondary = c.teal, onSecondary = c.onAccent,
        tertiary = c.butter, onTertiary = c.onAccent,
        background = c.paper, onBackground = c.ink,
        surface = c.card, onSurface = c.ink,
        surfaceVariant = c.paperDeep, onSurfaceVariant = c.inkSoft,
        surfaceContainer = c.card, surfaceContainerHigh = c.card, surfaceContainerLow = c.paper,
        outline = c.line, outlineVariant = c.inkFaint,
        error = c.blush, onError = c.onAccent,
    )
} else {
    lightColorScheme(
        primary = c.tangerine, onPrimary = c.onAccent,
        secondary = c.teal, onSecondary = c.onAccent,
        tertiary = c.butter, onTertiary = c.onAccent,
        background = c.paper, onBackground = c.ink,
        surface = c.card, onSurface = c.ink,
        surfaceVariant = c.paperDeep, onSurfaceVariant = c.inkSoft,
        surfaceContainer = c.card, surfaceContainerHigh = c.card, surfaceContainerLow = c.paper,
        outline = c.line, outlineVariant = c.inkFaint,
        error = c.blush, onError = c.onAccent,
    )
}

private val KittieShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun WalkkittieTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkKittieColors else LightKittieColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.decorView.setBackgroundColor(colors.paper.toArgb())
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(LocalKittieColors provides colors) {
        MaterialTheme(
            colorScheme = materialScheme(colors),
            typography = KittieTypography,
            shapes = KittieShapes,
            content = content
        )
    }
}

/** Readable ink for any fill: dark ink on light fills, cream on dark ones. */
fun contentOn(fill: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color =
    if (fill.luminance() > 0.22f) LightKittieColors.ink else DarkKittieColors.ink

/** Shorthand: `Kittie.colors.tangerine`. */
object Kittie {
    val colors: KittieColors
        @Composable @ReadOnlyComposable get() = LocalKittieColors.current
}
