package com.daasuu.ei

import android.animation.TimeInterpolator

/**
 * Stand-in for `com.daasuu:EasingInterpolator:1.3.0`.
 *
 * ShineButton 1.0.0 depends on that library, but it was only ever published to jcenter, which no
 * longer serves it, so the app excludes the dependency (see app/build.gradle.kts) and provides the
 * two classes ShineButton actually calls under the same package and signatures.
 * ShineButton only uses [Ease.QUART_OUT].
 *
 * Remove this file when ShineButton itself is replaced.
 */
enum class Ease {
    QUART_OUT
}

class EasingInterpolator(private val ease: Ease) : TimeInterpolator {

    override fun getInterpolation(input: Float): Float = when (ease) {
        // easeOutQuart: 1 - (1 - t)^4
        Ease.QUART_OUT -> {
            val inv = 1f - input
            1f - inv * inv * inv * inv
        }
    }
}
