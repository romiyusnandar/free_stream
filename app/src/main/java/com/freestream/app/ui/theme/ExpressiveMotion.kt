package com.freestream.app.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * Material 3 Expressive Motion Physics System.
 *
 * Separates motion into two families:
 * - Spatial springs: animate position, size, corners, and scale with subtle expressive overshoot.
 * - Effects springs: animate color and opacity with critical damping (zero overshoot).
 */
object ExpressiveMotion {

    // Spatial springs (allow lively, organic overshoot for geometry & layout)
    fun <T> fastSpatial(): SpringSpec<T> = spring(
        dampingRatio = 0.62f,
        stiffness = 780f
    )

    fun <T> defaultSpatial(): SpringSpec<T> = spring(
        dampingRatio = 0.76f,
        stiffness = 380f
    )

    fun <T> slowSpatial(): SpringSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 220f
    )

    // Effects springs (critically damped — never overshoot color or alpha)
    fun <T> fastEffects(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 3400f
    )

    fun <T> defaultEffects(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1600f
    )

    fun <T> slowEffects(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 800f
    )
}
