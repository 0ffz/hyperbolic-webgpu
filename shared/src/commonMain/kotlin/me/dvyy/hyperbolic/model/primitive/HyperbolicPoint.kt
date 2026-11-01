package me.dvyy.hyperbolic.model.primitive

import korlibs.math.geom.Vector3F
import kotlin.math.acosh
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
data class HyperbolicPoint(
    val x: Float,
    val y: Float,
) : Primitive {
    val t: Float = sqrt(x * x + y * y + 1f)

    override fun signedDistance(point: HyperbolicPoint): Float = -distanceTo(point)

    /** Exact geodesic distance in the hyperboloid model TODO llm generated, verify */
    fun distanceTo(other: HyperbolicPoint): Float {
        val coshD = -this.dotM(other)
        return acosh(max(1.0f, coshD))
    }

    fun toVector() = Vector3F(x, y, t)

    /** Minkowski inner product: x1*x2 + y1*y2 - z1*z2 */
    infix fun dotM(other: HyperbolicPoint): Float {
        return x * other.x + y * other.y - t * other.t
    }

    //TODO separate normalized crossM helper
    infix fun normalizedCrossM(other: HyperbolicPoint): Vector3F {
        val n = Vector3F(y * other.t - t * other.y, t * other.x - x * other.t, -(x * other.y - y * other.x))
        val length = sqrt(n.dotM(n))
        return n / length
    }

    infix fun cross(other: HyperbolicPoint): Vector3F {
        return Vector3F(x, y, t) cross Vector3F(other.x, other.y, other.t)
    }

    operator fun component3() = t
}

infix fun Vector3F.dotM(other: Vector3F): Float {
    return x * other.x + y * other.y - z * other.z
}

fun Vector3F.toHyperbolic() = HyperbolicPoint(x, y)


//TODO separate normalized crossM helper
infix fun Vector3F.normalizedCrossM(other: Vector3F): Vector3F {
    val n = Vector3F(y * other.z - z * other.y, z * other.x - x * other.z, -(x * other.y - y * other.x))
    val length = sqrt(n.dotM(n))
    return n / length
}