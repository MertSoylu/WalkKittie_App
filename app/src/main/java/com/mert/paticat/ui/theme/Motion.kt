package com.mert.paticat.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset

/**
 * Motion language: "soft rubber".
 * Everything that is touched squishes and springs back; everything that appears
 * drops in with a little overshoot; numbers roll; nothing moves linearly.
 */
object Motion {
    /** Material "emphasized" curve — for fades, colour changes, long travel. */
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Press feedback: fast, slightly bouncy. */
    fun <T> press() = spring<T>(dampingRatio = 0.45f, stiffness = 900f)

    /** Element arrival / layout change: one soft overshoot. */
    fun <T> pop() = spring<T>(dampingRatio = 0.62f, stiffness = 380f)

    /** Big gauges / fills: settles without visible wobble. */
    fun <T> gauge() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 60f)

    /** Gentle, playful — indicator pills, selection blobs. */
    fun <T> jelly() = spring<T>(dampingRatio = 0.55f, stiffness = 520f)

    fun <T> fade(ms: Int = 260, delay: Int = 0) = tween<T>(ms, delay, Emphasized)

    val slide = spring(dampingRatio = 0.86f, stiffness = 420f, visibilityThreshold = IntOffset(1, 1))

    /** Delay between staggered siblings. */
    const val STAGGER_MS = 55
}
