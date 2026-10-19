package me.dvyy.hyperbolic.model.geometry

import korlibs.math.geom.Vector2F
import korlibs.math.geom.max
import korlibs.math.geom.min
import korlibs.math.geom.vec2
import me.dvyy.hyperbolic.editor.ScreenPos
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

sealed interface Projection {
    val name: String
    fun project(point: HyperbolicPoint): ScreenPos

    fun invProject(screenPos: ScreenPos): HyperbolicPoint

    data class BoundingRect(
        val min: Vector2F,
        val max: Vector2F,
    ) {
        val width get() = max.x - min.x
        val height get() = max.y - min.y
        fun include(point: Vector2F): BoundingRect {
            return BoundingRect(min(min, point), max(max, point))
        }

        fun include(bounds: BoundingRect): BoundingRect {
            return BoundingRect(min(min, bounds.min), max(max, bounds.max))
        }

        companion object {
            /** Returns a minimal rectangle that bounds [p1] and [p2]*/
            fun of(p1: Vector2F, p2: Vector2F): BoundingRect {
                return BoundingRect(min(p1, p2), max(p1, p2))
            }
        }
    }

    fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect

    object PoincareDisk : Projection {
        override val name: String = "Poincare Disk"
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
            val A = project(p1).vec
            val B = project(p2).vec
            var bounds = BoundingRect.of(A, B)
            // normal.z flips sign with the order of p1, p2, and is ~0 when the geodesic is a straight diameter
            if (abs(normal.z) < 1e-4) return bounds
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
        override val name: String = "Upper half plane"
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
            val minX = kotlin.math.min(kotlin.math.min(proj1.x, proj2.x), proj3.x)
            val maxX = kotlin.math.max(kotlin.math.max(proj1.x, proj2.x), proj3.x)
            val minY = kotlin.math.min(kotlin.math.min(proj1.y, proj2.y), proj3.y)
            val maxY = 2f //max(max(proj1.y, proj2.y), proj3.y)
            // bound vertices to cube
            //TODO handle cases where midpoints extend beyond each vertex position
            return BoundingRect(Vector2F(minX, minY), Vector2F(maxX, maxY))
        }
    }

    object Hyperboloid : Projection {
        override val name: String = "Hyperboloid"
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
            val A = project(p1).vec
            val B = project(p2).vec
            var bounds = BoundingRect.of(A, B)
            // normal.z flips sign with the order of p1, p2, and is ~0 when the geodesic is a straight diameter
            if (abs(normal.z) < 1e-4) return bounds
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
}