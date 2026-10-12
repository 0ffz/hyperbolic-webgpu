package me.dvyy.hyperbolic

import korlibs.math.geom.*
import kotlin.math.*

sealed interface Hyperbolic
/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
data class HyperbolicPoint(
    val x: Float,
    val y: Float,
) {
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
    infix fun cross(other: HyperbolicPoint): Vector3F {
        return Vector3F(x, y, t) cross Vector3F(other.x, other.y, other.t)
    }

    operator fun component3() = t
}

fun Vector3F.dotM(other: Vector3F): Float {
    return x * other.x + y * other.y - z * other.z
}
fun Vector3F.toHyperbolic() = HyperbolicPoint(x, y)

sealed interface Projection {
    fun project(point: HyperbolicPoint): ScreenPos

    fun invProject(screenPos: ScreenPos): HyperbolicPoint

    data class BoundingRect(
        val min: Vector2F,
        val max: Vector2F,
    ) {
        val width get() = max.x - min.x
        val height get() = max.y - min.y
        fun include(point: Vector2F): BoundingRect {
            return BoundingRect(min(min, point), korlibs.math.geom.max(max, point))
        }

        fun include(bounds: BoundingRect): BoundingRect {
            return BoundingRect(min(min, bounds.min), korlibs.math.geom.max(max, bounds.max))
        }

        companion object {
            /** Returns a minimal rectangle that bounds [p1] and [p2]*/
            fun of(p1: Vector2F, p2: Vector2F): BoundingRect {
                return BoundingRect(min(p1, p2), korlibs.math.geom.max(p1, p2))
            }
        }
    }

    fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect

    object PoincareDisk : Projection {
        override fun project(point: HyperbolicPoint): ScreenPos {
            val (x, y, t) = point
            return ScreenPos(Vector2F(x / (t + 1.0), y / (t + 1.0)))
        }

        override fun invProject(screenPos: ScreenPos): HyperbolicPoint {
            val screenPos = screenPos.vec
            val mag = screenPos.magnitude.coerceAtMost(0.99f)
            val (x, y) = screenPos.normalized * mag
            val a = x * x + y * y
            return HyperbolicPoint(2 * x / (1 - a), 2 * y / (1 - a))
        }

        fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect {
            val normal = p1.cross(p2)
            val A = p1.toPoincareDisk()
            val B = p2.toPoincareDisk()
            var bounds = BoundingRect.of(A, B)
            if (normal.z < 1e-4) return bounds
            val circleCenter = -Vector2F(normal.x, normal.y) / normal.z
            val radius = sqrt(circleCenter.lengthSquared - 1)
            for (offset in listOf(vec2(-1f, 0f), vec2(1f, 0f), vec2(0f, 1f), vec2(0f, -1f))) {
                val extremum = circleCenter + offset * radius
                // Condition ensures extremum is valid
                if (sign((B - A) cross (extremum - A)) != sign((B - A) cross (circleCenter - A))) {
                    bounds = bounds.include(extremum)
                }
            }
            return bounds
        }
        override fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect {
            val proj1 = project(p1).vec
            val proj2 = project(p2).vec
            val proj3 = project(p3).vec
            val b1 = boundLine(p1, p2)
            val b2 = boundLine(p2, p3)
            val b3 = boundLine(p3, p1)
            val min = min(min(proj1, proj2), proj3)
            val max = max(max(proj1, proj2), proj3)
            // bound vertices to cube
            //TODO handle cases where midpoints extend beyond each vertex position
            val bound = BoundingRect(min, max).include(b1).include(b2).include(b3)
            return bound
        }

    }

    object UpperHalfPlane : Projection {
        override fun project(point: HyperbolicPoint): ScreenPos {
            val (x, y, t) = point
            return ScreenPos(Vector2F(x / (t - y), 1 / (t - y)))
        }

        override fun invProject(screenPos: ScreenPos): HyperbolicPoint {
            val screenPos = screenPos.vec
            val x = screenPos.x
            val y = screenPos.y.coerceAtLeast(0.001f)
            val a = x * x + y * y
            return HyperbolicPoint(x / y, (a - 1) / (2 * y))
        }

        override fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect {
            val proj1 = project(p1).vec
            val proj2 = project(p2).vec
            val proj3 = project(p3).vec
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
