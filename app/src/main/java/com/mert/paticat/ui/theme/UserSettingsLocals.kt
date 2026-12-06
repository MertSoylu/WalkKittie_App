package com.mert.paticat.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.DistanceUnit

/** User's preferred distance display unit (km or mi). */
val LocalDistanceUnit = compositionLocalOf { DistanceUnit.KM }

/** True when system animator duration scale is 0 (Reduced Motion enabled). */
val LocalReducedMotion = compositionLocalOf { false }

/** Silent HapticFeedback implementation supplied via LocalHapticFeedback when user disables haptics. */
object NoOpHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/** Reads the Android system animator duration scale once to detect Reduced Motion. */
fun Context.isReducedMotionEnabled(): Boolean = try {
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (_: Exception) {
    false
}

private const val KM_TO_MILES = 0.621371

/** Formats a distance in km according to [LocalDistanceUnit] and current locale. */
@Composable
fun formatDistance(distanceKm: Double, decimals: Int = 1): Pair<String, Int> {
    val unit = LocalDistanceUnit.current
    val locale = LocalConfiguration.current.locales[0]
    val value = if (unit == DistanceUnit.MI) distanceKm * KM_TO_MILES else distanceKm
    val pattern = "%.${decimals}f"
    val formatted = remember(value, decimals, locale) { String.format(locale, pattern, value) }
    val unitRes = if (unit == DistanceUnit.MI) R.string.ui_unit_mi else R.string.ui_unit_km
    return formatted to unitRes
}
