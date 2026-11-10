package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.*
import me.dvyy.hyperbolic.model.geometry.Projection.*
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Represents a projection model that is rendered on a flat surface, includes things like [PoincareDisk] and [UpperHalfPlane].
 */
sealed interface FlatProjection : Projection {
    override fun toWorld(point: HyperbolicPoint) = chartToWorld(project(point))

    /** Flat models are embedded in the z = 0 plane of world space, with chart coordinates as the x/y. */
    fun chartToWorld(chart: Vec2<Chart>) = Vec3<World>(chart.x, chart.y, 0.0)

    fun worldToChart(world: Vec3<World>) = Vec2<Chart>(world.x, world.y)

    /**
     * Intersection with z = 0 depends entirely on z component. Write ray as `p + td`, then we want `p.z + td.z = 0`, solving for t is just rearranging.
     */
    override fun intersect(ray: Ray3<World>): HyperbolicPoint? {
        val t = -ray.pos.z / ray.dir.z
        if (!t.isFinite() || t < 0) return null
        val uv = (ray.pos + t * ray.dir)
        return invProject(worldToChart(uv))
    }

    fun project(point: HyperbolicPoint): Vec2<Chart>

    fun invProject(chartPos: Vec2<Chart>): HyperbolicPoint

    /** Gets minimal bounds for a geodesic line segment in [Chart] space. */
    fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect<Chart>

    /**
     * Bounds of a hyperbolic triangle in [Chart] space, found by bounding each individual line and including all three.
     */
    fun boundTriangleInChart(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect<Chart> {
        val b1 = boundLine(p1, p2)
        val b2 = boundLine(p2, p3)
        val b3 = boundLine(p3, p1)
        return b1.include(b2).include(b3)
    }

    /** Takes the chart bounds through [worldToNdc] (which carries the viewport's aspect correction) and bounds all four corners. */
    override fun boundTriangle(
        p1: HyperbolicPoint,
        p2: HyperbolicPoint,
        p3: HyperbolicPoint,
        worldToNdc: (Vec3<World>) -> Vec2<NDC>,
    ): BoundingRect<NDC> {
        val chart = boundTriangleInChart(p1, p2, p3)
        val corners = listOf(
            Vec2<Chart>(chart.min.x, chart.min.y), Vec2<Chart>(chart.max.x, chart.min.y),
            Vec2<Chart>(chart.min.x, chart.max.y), Vec2<Chart>(chart.max.x, chart.max.y),
        ).map { worldToNdc(chartToWorld(it)) }
        return corners.drop(1).fold(BoundingRect(corners[0], corners[0])) { acc, c -> acc.include(c) }
    }

}

sealed interface Projection {
    val name: String

    /** Converts model position to 3D world space. For [FlatProjection] this is always at z=0, but models like [Hyperboloid] curve upwards. */
    fun toWorld(point: HyperbolicPoint): Vec3<World>

    /** Finds where [ray] hits this model's surface, or null on a miss. */
    fun intersect(ray: Ray3<World>): HyperbolicPoint?

    data class BoundingRect<S : Space>(
        val min: Vec2<S>,
        val max: Vec2<S>,
    ) {
        val width get() = max.x - min.x
        val height get() = max.y - min.y
        fun include(point: Vec2<S>): BoundingRect<S> {
            return BoundingRect(min(min, point), max(max, point))
        }

        fun include(bounds: BoundingRect<S>): BoundingRect<S> {
            return BoundingRect(min(min, bounds.min), max(max, bounds.max))
        }

        /** Grows the rectangle by [amount] on every side, per axis. */
        fun inflate(amount: Vec2<S>): BoundingRect<S> = BoundingRect(min - amount, max + amount)

        companion object {
            /** Returns a minimal rectangle that bounds [p1] and [p2]*/
            fun <S : Space> of(p1: Vec2<S>, p2: Vec2<S>): BoundingRect<S> {
                return BoundingRect(min(p1, p2), max(p1, p2))
            }
        }
    }

    /**
     * Gets minimal quad bounds for a hyperbolic triangle made of three points, in [NDC]. This is passed along directly to the shader,
     * not multiplied by any transformation matrices, so [worldToNdc] must apply the viewport's full view-projection.
     */
    fun boundTriangle(
        p1: HyperbolicPoint,
        p2: HyperbolicPoint,
        p3: HyperbolicPoint,
        worldToNdc: (Vec3<World>) -> Vec2<NDC>,
    ): BoundingRect<NDC>

    object PoincareDisk : FlatProjection {
        override val name: String = "Poincare Disk"
        override fun project(point: HyperbolicPoint): Vec2<Chart> {
            val (x, y, t) = point
            return Vec2<Chart>(x / (t + 1.0), y / (t + 1.0))
        }

        override fun invProject(chartPos: Vec2<Chart>): HyperbolicPoint {
            val screenPos = chartPos
            val mag = screenPos.length.coerceAtMost(0.99)
            val (x, y) = screenPos.normalized() * mag
            val a = x * x + y * y
            return HyperbolicPoint(2 * x / (1 - a), 2 * y / (1 - a))
        }

        override fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect<Chart> {
            val normal = p1.cross(p2)
            val A = project(p1)
            val B = project(p2)
            var bounds = BoundingRect.of(A, B)
            // normal.z flips sign with the order of p1, p2, and is ~0 when the geodesic is a straight diameter
            if (abs(normal.z) < 1e-4) return bounds
            //TODO is chart correct here or are we converting later? Can we avoid the cast and do this more type safe?
            val circleCenter = (-normal.xy / normal.z) as Vec2<Chart>
            val radius = sqrt(circleCenter.lengthSquared - 1)
            for (offset in listOf<Vec2<Chart>>(Vec2(-1.0, 0.0), Vec2(1.0, 0.0), Vec2(0.0, 1.0), Vec2(0.0, -1.0))) {
                val extremum = circleCenter + offset * radius
                // Condition ensures extremum is valid
                if (sign((B - A) cross (extremum - A)) != sign((B - A) cross (circleCenter - A))) {
                    bounds = bounds.include(extremum)
                }
            }
            return bounds
        }


    }

    object UpperHalfPlane : FlatProjection {
        override val name: String = "Upper half plane"
        override fun project(point: HyperbolicPoint): Vec2<Chart> {
            val (x, y, t) = point
            return Vec2(x / (t - y), 1 / (t - y))
        }

        override fun invProject(chartPos: Vec2<Chart>): HyperbolicPoint {
            val screenPos = chartPos
            val x = screenPos.x
            val y = screenPos.y.coerceAtLeast(0.001)
            val a = x * x + y * y
            return HyperbolicPoint(x / y, (a - 1) / (2 * y))
        }


        override fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect<Chart> {
            val proj1 = project(p1)
            val proj2 = project(p2)
            //TODO optimize to find max y via extremum bound similar to Poincare disk, this just covers the entire screen for now.
            return BoundingRect(min(proj1, proj2), max(Vec2(proj1.x, 2.0), proj2))

        }
    }

    object Hyperboloid : Projection {
        override val name: String = "Hyperboloid"

        override fun toWorld(point: HyperbolicPoint): Vec3<World> {
            return Vec3<World>(point.x, point.y, point.t)
        }

        /**
         * ## Explanation:
         * - Write ray as `p + td`, with `t > 0` so we only check forwards.
         * - Then we want solutions to `<p + td, p + td> = -1`, where the hyperboloid satisfies `<a,a> = -1`, the Lorentz inner product equals -1.
         * - Expand: `<d,d>t² + 2<p,d>t + <p,p> + 1 = 0`
         * - Call the coefficients `A,2B,C`, then we just solve the quadratic.
         * - Notice the discriminant becomes `B²-AC` due to the leading `2`.
         * - If `discriminant < 0` we have no solutions, stop here.
         * - To check intersection with only upper half, keep only solutions `t` where `p_z + t*d_z > 0`, i.e. plugging in we get the upper half
         * - Finally only return the closest point to the ray, i.e. `t_1 < t_2`
         */
        override fun intersect(ray: Ray3<World>): HyperbolicPoint? {
            // We're interpreting our world coordinates as Lorentz coordinates since we're rendering canonically in the sense that 3D Lorentz coordinates translate directly to Euclidean ones
            val p = ray.pos as Vec3<Lorentz>
            val d = ray.dir as Vec3<Lorentz>
            val a = d dotL d
            val b = p dotL d
            val c = (p dotL p) + 1f
            val discriminant = b * b - a * c
            if (discriminant < 0f) return null
            val sqrtD = sqrt(discriminant)
            //TODO switch to stable form for when a -> 0
            val t1 = ((-b + sqrtD) / a) // not dividing by 2a because it got factored out by the 2b already
            val t2 = ((-b - sqrtD) / a)

            // Ray goes forwards and hits the upper sheet
            fun isValid(t: Double) = t > 0 && ray.pos.z + t * ray.dir.z > 0
            val t1Valid = isValid(t1)
            val t2Valid = isValid(t2)
            val min = when {
                !t1Valid && !t2Valid -> return null
                !t1Valid -> t2
                !t2Valid -> t1
                else -> min(t1, t2)
            }
            val point = ray.pos + min * ray.dir
            return HyperbolicPoint(point.x, point.y) //TODO filter out lower half
        }

        override fun boundTriangle(
            p1: HyperbolicPoint,
            p2: HyperbolicPoint,
            p3: HyperbolicPoint,
            worldToNdc: (Vec3<World>) -> Vec2<NDC>,
        ): BoundingRect<NDC> {
            return NDC.fullBounds //TODO implement
        }
    }
}