package me.dvyy.hyperbolic

import korlibs.math.geom.Vector2F
import kotlin.math.acosh
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
data class HyperbolicPoint(val x: Float, val y: Float) {
    val t: Float = sqrt(x * x + y * y + 1f)

    fun distanceTo(other: HyperbolicPoint) {

    }
    /** Exact geodesic distance in the hyperboloid model */
    fun hyperbolicDistanceTo(other: HyperbolicPoint): Float {
        val coshD = -this.dotM(other)
        return acosh(max(1.0f, coshD))
    }


    fun toPoincareDisk(): Vector2F {
        return Vector2F(x / (t + 1.0), y / (t + 1.0))
    }

    fun toUpperHalfPlane(): Vector2F {
        return Vector2F(x / (t + y), 1 / (t - y))
    }

    /** Minkowski inner product: x1*x2 + y1*y2 - z1*z2 */
    infix fun dotM(other: HyperbolicPoint): Float {
        return x * other.x + y * other.y - t * other.t
    }

    infix fun crossM(other: HyperbolicPoint): HyperbolicPoint {
        return HyperbolicPoint(y * other.t - t * other.y, t * other.x - x * other.t)
//        , -(x * other.y - y * other.x)
    }
}