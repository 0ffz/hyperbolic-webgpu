package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.*
import me.dvyy.hyperbolic.model.geometry.Projection.PoincareDisk
import me.dvyy.hyperbolic.model.geometry.Projection.UpperHalfPlane
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.min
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
}

sealed interface Projection {
    val name: String

    /** Converts model position to 3D world space. For [FlatProjection] this is always at z=0, but models like [Hyperboloid] curve upwards. */
    fun toWorld(point: HyperbolicPoint): Vec3<World>

    /** Finds where [ray] hits this model's surface, or null on a miss. */
    fun intersect(ray: Ray3<World>): HyperbolicPoint?

    object PoincareDisk : FlatProjection {
        override val name: String = "Poincare Disk"
        override fun project(point: HyperbolicPoint): Vec2<Chart> {
            val (x, y, t) = point
            return Vec2<Chart>(x / (t + 1.0), y / (t + 1.0))
        }

        override fun invProject(chartPos: Vec2<Chart>): HyperbolicPoint {
            // Pull points past the boundary back inside. (Scaling rather than normalizing, which is NaN at the origin.)
            val length = chartPos.length
            val (x, y) = if (length > 0.99) chartPos * (0.99 / length) else chartPos
            val a = x * x + y * y
            return HyperbolicPoint(2 * x / (1 - a), 2 * y / (1 - a))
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
    }
}