package com.mynasmah.mykamus.ui.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Motion tokens. Durations are short (a dictionary is used in a hurry); springs are used for things the user moves
 * or taps, tweens for things that just appear. The system's "remove animations" setting scales these to zero.
 */
object Motion {
    /** Material's emphasized curve: fast start, long soft landing. */
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    const val Short = 150
    const val Medium = 250
    const val Long = 400

    fun <T> enter(): FiniteAnimationSpec<T> = tween(Medium, easing = Emphasized)
    fun <T> exit(): FiniteAnimationSpec<T> = tween(Short, easing = EmphasizedAccelerate)

    /** A tap or a toggle: lively, with a hint of overshoot. */
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)

    /** Moving content that should settle without wobbling. */
    fun <T> smooth(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}
