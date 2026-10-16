package me.dvyy.hyperbolic.model.geometry

import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3F
import korlibs.math.geom.max
import korlibs.math.geom.min
import korlibs.math.geom.vec2
import me.dvyy.hyperbolic.editor.ScreenPos
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.dotM
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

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

    /**
     * Perspective view of the hyperboloid itself in (x, y, t) space, with t pointing up.
     * Screen positions are found by intersecting the camera ray through a pixel with the upper sheet, clipped to [tMax].
     */
    class Hyperboloid(
        /** Point the camera orbits around. */
        val target: Vector3F = Vector3F(0f, 0f, 1.8f),
        val distance: Float = 9.7f,
        /** Angle around the t axis, measured from +x. */
        yaw: Float = -1.03f,
        /** Angle above the xy plane. */
        pitch: Float = 0.45f,
        val fovY: Float = 50f * PI.toFloat() / 180f,
        /** Height at which the hyperboloid is cut off, it's infinite otherwise. */
        val tMax: Float = 4f,
    ) : Projection {
        var yaw = yaw; private set
        var pitch = pitch; private set
        var eye = Vector3F.ZERO; private set
        var forward = Vector3F.FORWARD; private set
        var right = Vector3F.RIGHT; private set
        var up = Vector3F.UP; private set

        /** Distance from the eye to the screen plane, for a screen spanning [-1, 1]. */
        var focalLength = 1f; private set

        init {
            orbit(0f, 0f)
        }

        /** Rotates the camera around [target], keeping t pointing up on screen. */
        fun orbit(deltaYaw: Float, deltaPitch: Float) {
            yaw += deltaYaw
            // Stop short of straight up/down, where the right vector is undefined
            pitch = (pitch + deltaPitch).coerceIn(-MAX_PITCH, MAX_PITCH)
            val offset = Vector3F(cos(pitch) * cos(yaw), cos(pitch) * sin(yaw), sin(pitch)) * distance
            lookAt(target + offset, target, fovY)
        }

        private fun lookAt(eye: Vector3F, target: Vector3F, fovY: Float) {
            this.eye = eye
            forward = (target - eye).normalized()
            right = (forward cross Vector3F(0f, 0f, 1f)).normalized()
            up = right cross forward
            focalLength = 1f / tan(fovY / 2)
        }

        override fun project(point: HyperbolicPoint): ScreenPos = projectVector(point.toVector())
            ?: ScreenPos(Vector2F(Float.MAX_VALUE, Float.MAX_VALUE))

        /** Perspective projection of any point in space, or null if it's behind the camera. */
        fun projectVector(p: Vector3F): ScreenPos? {
            val d = p - eye
            val z = d dot forward
            if (z <= 1e-4f) return null
            return ScreenPos(Vector2F(d dot right, d dot up) * (focalLength / z))
        }

        /** Unnormalized direction of the camera ray through [screenPos]. */
        fun rayDirection(screenPos: ScreenPos): Vector3F =
            forward * focalLength + right * screenPos.vec.x + up * screenPos.vec.y

        /**
         * Front-most hit of the ray through [screenPos] on the visible part of the hyperboloid.
         * When the ray misses, falls back to the point below where the ray crosses the rim's height.
         */
        override fun invProject(screenPos: ScreenPos): HyperbolicPoint {
            val dir = rayDirection(screenPos)
            intersect(eye, dir)?.let { (s0, s1) ->
                for (s in floatArrayOf(s0, s1)) {
                    val p = eye + dir * s
                    if (s > 0f && p.z > 0f && p.z <= tMax) return HyperbolicPoint(p.x, p.y)
                }
            }
            val s = if (abs(dir.z) > 1e-6f) (tMax - eye.z) / dir.z else -1f
            val p = if (s > 0f) eye + dir * s else eye + dir * 100f
            return HyperbolicPoint(p.x, p.y)
        }

        /**
         * A triangle lies in the cone spanned by its vertices, between t = 1 and its largest vertex t,
         * since t = cosh(distance from origin) is convex. That region is the hull of the vertices scaled to both heights.
         */
        override fun getBoundingRect(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect {
            val vertices = listOf(p1.toVector(), p2.toVector(), p3.toVector())
            val top = vertices.maxOf { it.z }
            var bounds: BoundingRect? = null
            for (v in vertices) for (height in floatArrayOf(1f, top)) {
                val corner = projectVector(v * (height / v.z))?.vec ?: return OFFSCREEN_BOUNDS
                bounds = bounds?.include(corner) ?: BoundingRect(corner, corner)
            }
            return bounds!!
        }

        companion object {
            private const val MAX_PITCH = 1.5f
            private val OFFSCREEN_BOUNDS = BoundingRect(Vector2F(-100f, -100f), Vector2F(100f, 100f))

            /** Ray parameters (s0 <= s1) where o + s d meets x² + y² - t² = -1 (either sheet), or null on a miss. */
            fun intersect(o: Vector3F, d: Vector3F): Pair<Float, Float>? {
                val a = d dotM d
                val b = o dotM d
                val c = (o dotM o) + 1f
                val disc = b * b - a * c
                if (disc < 0f) return null
                // Stable form, a is ~0 for rays parallel to the light cone
                val q = -(b + (if (b >= 0f) 1f else -1f) * sqrt(disc))
                val r0 = q / a
                val r1 = c / q
                return if (r0 <= r1) r0 to r1 else r1 to r0
            }
        }
    }
}