package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.*
import me.dvyy.hyperbolic.model.geometry.Projection.*
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.*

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

    /**
     * Half-width of the chart region shown on screen. Bounded models fit in [-1, 1], unbounded ones like [Gans]
     * need to show more of the plane to be useful.
     */
    val chartExtent: Double get() = 1.0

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

    /**
     * Beltrami–Klein model: central projection of the hyperboloid from the origin onto the plane t = 1.
     * Geodesics are planes through the origin, so they become straight chords, but angles are not preserved.
     */
    object Klein : FlatProjection {
        override val name: String = "Klein"
        override fun project(point: HyperbolicPoint): Vec2<Chart> {
            val (x, y, t) = point
            return Vec2<Chart>(x / t, y / t)
        }

        override fun invProject(chartPos: Vec2<Chart>): HyperbolicPoint {
            // Same boundary clamp as the disk, but Klein compresses distance about twice as hard near the rim
            // (r = tanh(d) instead of tanh(d / 2)), so we clamp closer to 1.
            val length = chartPos.length
            val (x, y) = if (length > 0.9999) chartPos * (0.9999 / length) else chartPos
            // Rescale (x, y, 1) onto the hyperboloid: <(x, y, 1), (x, y, 1)> = r² - 1, so divide by √(1 - r²)
            val s = 1 / sqrt(1 - (x * x + y * y))
            return HyperbolicPoint(x * s, y * s)
        }
    }

    /**
     * Gans model: orthographic projection of the hyperboloid onto t = 0, i.e. just drop t.
     * Shows the whole plane with no boundary, geodesics become hyperbola branches.
     */
    object Gans : FlatProjection {
        override val name: String = "Gans"
        override val chartExtent: Double = 5.0
        override fun project(point: HyperbolicPoint): Vec2<Chart> = Vec2(point.x, point.y)

        // t is recovered from x² + y² - t² = -1 by the HyperbolicPoint constructor
        override fun invProject(chartPos: Vec2<Chart>): HyperbolicPoint = HyperbolicPoint(chartPos.x, chartPos.y)
    }

    /**
     * Band model: the strip |b| < π/2, the image of the Poincaré disk under z = 2 atanh(w) = log((1 + w) / (1 - w)).
     * It's conformal, the real axis is the geodesic y = 0 drawn at true scale (a is arc length along it), and the two
     * ends of the band are that geodesic's ideal endpoints.
     *
     * Composing tanh(z / 2) with the disk's inverse collapses to (a, b) -> (sinh a, sin b, cosh a) / cos b, which
     * avoids complex arithmetic entirely.
     */
    object Band : FlatProjection {
        override val name: String = "Band"
        override val chartExtent: Double = 2.0

        override fun project(point: HyperbolicPoint): Vec2<Chart> {
            val (x, y, _) = point
            // From y = tan b and x = sinh a / cos b, with cos b = 1 / √(1 + y²)
            return Vec2(asinh(x / sqrt(1 + y * y)), atan(y))
        }

        override fun invProject(chartPos: Vec2<Chart>): HyperbolicPoint {
            // Clamp to the band's edge, cos b = 0.01 matches the disk's depth (t ≈ 100 on y's axis)
            val b = chartPos.y.coerceIn(-MAX_B, MAX_B)
            val c = cos(b)
            return HyperbolicPoint(sinh(chartPos.x) / c, sin(b) / c)
        }

        private val MAX_B = acos(0.01)
    }

    /**
     * Hemisphere model: the unit upper hemisphere x² + y² + z² = 1, z > 0. A hyperboloid point (x, y, t) maps to
     * (x, y, 1) / t, so looking straight down gives the Klein model, and stereographic projection from (0, 0, -1)
     * gives the Poincaré disk. Geodesics are vertical half-circles (the sphere cut by vertical planes).
     */
    object Hemisphere : Projection {
        override val name: String = "Hemisphere"

        override fun toWorld(point: HyperbolicPoint): Vec3<World> {
            val (x, y, t) = point
            return Vec3<World>(x / t, y / t, 1 / t)
        }

        /** The inverse of [toWorld], for a point on the hemisphere. Clamps near the rim (z = 0, the ideal boundary). */
        fun fromWorld(hit: Vec3<World>): HyperbolicPoint {
            val w = hit.z.coerceAtLeast(MIN_HEIGHT)
            return HyperbolicPoint(hit.x / w, hit.y / w)
        }

        /** Same depth as the Poincaré disk's clamp at r = 0.99: both correspond to t ≈ 100. */
        private const val MIN_HEIGHT = 0.01

        /**
         * Ray-sphere intersection: `|p + sd|² = 1` expands to `(d·d)s² + 2(p·d)s + p·p - 1 = 0`, the same shape of
         * quadratic as [Hyperboloid.intersect] but with the Euclidean dot product. Keep the nearest forward hit with z ≥ 0.
         */
        override fun intersect(ray: Ray3<World>): HyperbolicPoint? {
            val p = ray.pos
            val d = ray.dir
            val a = d dot d
            val b = p dot d
            val c = (p dot p) - 1.0
            val discriminant = b * b - a * c
            if (discriminant < 0) return null
            val sqrtD = sqrt(discriminant)
            fun isValid(s: Double) = s > 0 && p.z + s * d.z >= 0
            val s = listOf((-b - sqrtD) / a, (-b + sqrtD) / a).firstOrNull(::isValid) ?: return null
            return fromWorld(p + s * d)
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