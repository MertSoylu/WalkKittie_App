package com.mert.paticat.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * "Sticker Storybook" palette.
 * Derived from the cat artwork: calico tangerine + teal patches, cream fur, dark ink-teal outlines.
 * Accent fills always carry [KittieColors.onAccent] (ink) text, like a printed sticker.
 */
@Immutable
data class KittieColors(
    val paper: Color,        // app background
    val paperDeep: Color,    // tracks, wells, inset areas
    val card: Color,         // raised sticker surface
    val ink: Color,          // primary text + outlines
    val inkSoft: Color,      // secondary text
    val inkFaint: Color,     // tertiary text, dividers
    val line: Color,         // sticker outline
    val shadow: Color,       // hard offset shadow
    val tangerine: Color,
    val teal: Color,
    val butter: Color,
    val blush: Color,
    val mint: Color,
    val sky: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

private val Ink = Color(0xFF1E4148)

val LightKittieColors = KittieColors(
    paper = Color(0xFFFBF4E6),
    paperDeep = Color(0xFFF1E4CB),
    card = Color(0xFFFFFDF7),
    ink = Ink,
    inkSoft = Color(0xFF55707A),
    inkFaint = Color(0xFF9DADAF),
    line = Ink,
    shadow = Ink,
    tangerine = Color(0xFFF29A3A),
    teal = Color(0xFF5DB3A6),
    butter = Color(0xFFF7D468),
    blush = Color(0xFFF2907F),
    mint = Color(0xFFA9DCB8),
    sky = Color(0xFFA7D3E8),
    onAccent = Ink,
    isDark = false,
)

val DarkKittieColors = KittieColors(
    paper = Color(0xFF10232A),
    paperDeep = Color(0xFF0B1A1F),
    card = Color(0xFF183139),
    ink = Color(0xFFF6EBD5),
    inkSoft = Color(0xFFB4C3BE),
    inkFaint = Color(0xFF5F7A7E),
    line = Color(0xFF345A62),
    shadow = Color(0xFF050E11),
    tangerine = Color(0xFFF5A24B),
    teal = Color(0xFF6FC3B5),
    butter = Color(0xFFF2CF66),
    blush = Color(0xFFF09A8A),
    mint = Color(0xFF8FCDA3),
    sky = Color(0xFF8CC3DB),
    onAccent = Ink,
    isDark = true,
)

val LocalKittieColors = staticCompositionLocalOf { LightKittieColors }
