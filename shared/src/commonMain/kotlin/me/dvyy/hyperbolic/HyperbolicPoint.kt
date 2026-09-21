package me.dvyy.hyperbolic

import kotlin.math.sqrt

/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
data class HyperbolicPoint(val x: Float, val y: Float) {
    val t: Float = sqrt(x * x + y * y + 1f)

    fun distanceTo(other: HyperbolicPoint) {

    }
}