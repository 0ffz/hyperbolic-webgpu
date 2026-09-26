package me.dvyy.hyperbolic

import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3
import korlibs.math.geom.Vector3F
import kotlin.math.acosh
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

sealed interface Hyperbolic
/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
data class HyperbolicPoint(
    val x: Float,
    val y: Float,
    val t: Float = sqrt(x * x + y * y + 1f),
) {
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

    fun toVector() = Vector3F(x, y, t)

    /** Minkowski inner product: x1*x2 + y1*y2 - z1*z2 */
    infix fun dotM(other: HyperbolicPoint): Float {
        return x * other.x + y * other.y - t * other.t
    }

    infix fun crossM(other: HyperbolicPoint): Vector3F {
        val n = Vector3F(y * other.t - t * other.y, t * other.x - x * other.t, -(x * other.y - y * other.x))
        val length = sqrt(n.dotM(n))
        return n / length
    }
}

fun Vector3F.dotM(other: Vector3F): Float {
    return x * other.x + y * other.y - z * other.z
}
fun Vector3F.toHyperbolic() = HyperbolicPoint(x, y)

sealed interface Projection {
    fun project(point: HyperbolicPoint): Vector2F

    fun invProject(screenPos: Vector2F): HyperbolicPoint

    data class BoundingRect(
        val min: Vector2F,
        val max: Vector2F,
    )

    fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect

    object PoincareDisk : Projection {
        override fun project(point: HyperbolicPoint): Vector2F {
            val (x, y, t) = point
            return Vector2F(x / (t + 1.0), y / (t + 1.0))
        }

        override fun invProject(screenPos: Vector2F): HyperbolicPoint {
            val mag = screenPos.magnitude.coerceAtMost(0.99f)
            val (x, y) = screenPos.normalized * mag
            val a = x * x + y * y
            return HyperbolicPoint(2 * x / (1 - a), 2 * y / (1 - a))
        }

        override fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect {
            val proj1 = project(p1)
            val proj2 = project(p2)
            val proj3 = project(p3)
            val minX = min(min(proj1.x, proj2.x), proj3.x)
            val maxX = max(max(proj1.x, proj2.x), proj3.x)
            val minY = min(min(proj1.y, proj2.y), proj3.y)
            val maxY = max(max(proj1.y, proj2.y), proj3.y)
            // bound vertices to cube
            //TODO handle cases where midpoints extend beyond each vertex position
            return BoundingRect(Vector2F(minX, minY), Vector2F(maxX, maxY))
        }

    }

    object UpperHalfPlane : Projection {
        override fun project(point: HyperbolicPoint): Vector2F {
            val (x, y, t) = point
            return Vector2F(x / (t - y), 1 / (t - y))
        }

        override fun invProject(screenPos: Vector2F): HyperbolicPoint {
            val x = screenPos.x
            val y = screenPos.y.coerceAtLeast(0.001f)
            val a = x * x + y * y
            return HyperbolicPoint(x / y, (a - 1) / (2 * y))
        }

        override fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect {
            val proj1 = project(p1)
            val proj2 = project(p2)
            val proj3 = project(p3)
            val minX = min(min(proj1.x, proj2.x), proj3.x)
            val maxX = max(max(proj1.x, proj2.x), proj3.x)
            val minY = min(min(proj1.y, proj2.y), proj3.y)
            val maxY = 2f //max(max(proj1.y, proj2.y), proj3.y)
            // bound vertices to cube
            //TODO handle cases where midpoints extend beyond each vertex position
            return BoundingRect(Vector2F(minX, minY), Vector2F(maxX, maxY))
        }
    }
}
