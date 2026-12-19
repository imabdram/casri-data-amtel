package com.amtel.autorecharge.presentation.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/**
 * One motion language for the app: a single curve with a quick start and soft landing, and two
 * durations. Use Fast for feedback, tab changes and exits; Standard for a detail screen entering.
 */
object CasriMotion {
    val Curve: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val FastMs = 180
    const val StandardMs = 300
}
