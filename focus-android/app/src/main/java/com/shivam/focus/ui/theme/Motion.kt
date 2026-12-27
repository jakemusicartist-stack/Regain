package com.shivam.focus.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Motion and concentric geometry tokens adhering to ui-ux-motion-craft discipline. */
object FocusMotion {
    const val MicroDurationMs = 180
    const val StandardDurationMs = 240
    const val RingDurationMs = 260

    val Easing = FastOutSlowInEasing
    val CrispBezier = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun <T> standardTween(): TweenSpec<T> = tween(durationMillis = StandardDurationMs, easing = CrispBezier)
    fun <T> microTween(): TweenSpec<T> = tween(durationMillis = MicroDurationMs, easing = CrispBezier)
    fun <T> ringSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    fun <T> tactileSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )
    fun <T> smoothSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
}

object FocusRadii {
    val CardOuter: Dp = 20.dp
    val CardPadding: Dp = 16.dp
    val ChipOuter: Dp = 16.dp
    val ChipPadding: Dp = 8.dp
    val Pill: Dp = 100.dp

    /** Concentric corner radius formula: max(4.dp, outer - padding). */
    fun concentricInner(outer: Dp, padding: Dp): Dp {
        val raw = outer - padding
        return if (raw < 4.dp) 4.dp else raw
    }
}
