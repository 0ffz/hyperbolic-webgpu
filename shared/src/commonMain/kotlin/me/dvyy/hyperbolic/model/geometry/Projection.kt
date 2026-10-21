package me.dvyy.hyperbolic.model.geometry

import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3F
import korlibs.math.geom.vec2
import me.dvyy.hyperbolic.model.geometry.Projection.PoincareDisk
import me.dvyy.hyperbolic.model.geometry.Projection.UpperHalfPlane
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Represents a projection model that is rendered on a flat surface, includes things like [PoincareDisk] and [UpperHalfPlane].
 */
sealed interface FlatProjection : Projection {
    override fun toWorld(point: HyperbolicPoint) = Vec3<World>(project(point).let { Vector3F(it.vec.x, it.vec.y, 0f) })

    /**
     * Intersection with z = 0 depends entirely on z component. Write ray as `p + td`, then we want `p.z + td.z = 0`, solving for t is just rearranging.
     */
    override fun intersect(ray: Ray3<World>): HyperbolicPoint? {
        val t = -ray.pos.z / ray.dir.z
        if (!t.isFinite() || t < 0) return null
        val uv = (ray.pos + t * ray.dir)
        return invProject(Vec2<NDC>(uv.x, uv.y))
    }

    //TODO this should be some kind of chart space not NDC directly?
    fun project(point: HyperbolicPoint): Vec2<NDC>

    fun invProject(ndcPos: Vec2<NDC>): HyperbolicPoint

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

        companion object {
            /** Returns a minimal rectangle that bounds [p1] and [p2]*/
            fun <S : Space> of(p1: Vec2<S>, p2: Vec2<S>): BoundingRect<S> {
                return BoundingRect(min(p1, p2), max(p1, p2))
            }
        }
    }

    /**
     * Gets minimal quad bounds for a line in [NDC]. This is passed along directly to the shader, not multiplied by any transformation matrices.
     */
    fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect<NDC>

    /**
     * Gets minimal quad bounds for a hyperbolic triangle made of three points. These are calculated by bounding each individual line and finding a binding quad around all three.
     */
    fun boundTriangle(p1: HyperbolicPoint, p2: HyperbolicPoint, p3: HyperbolicPoint): BoundingRect<NDC> {
        val b1 = boundLine(p1, p2)
        val b2 = boundLine(p2, p3)
        val b3 = boundLine(p3, p1)
        return b1.include(b2).include(b3)
    }

    object PoincareDisk : FlatProjection {
        override val name: String = "Poincare Disk"
        override fun project(point: HyperbolicPoint): Vec2<NDC> {
            val (x, y, t) = point
            return Vec2<NDC>(x / (t + 1.0), y / (t + 1.0))
        }

        override fun invProject(ndcPos: Vec2<NDC>): HyperbolicPoint {
            val screenPos = ndcPos.vec
            val mag = screenPos.magnitude.coerceAtMost(0.99f)
            val (x, y) = screenPos.normalized * mag
            val a = x * x + y * y
            return HyperbolicPoint(2 * x / (1 - a), 2 * y / (1 - a))
        }

        override fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect<NDC> {
            val normal = p1.cross(p2)
            val A = project(p1)
            val B = project(p2)
            var bounds = BoundingRect.of(A, B)
            // normal.z flips sign with the order of p1, p2, and is ~0 when the geodesic is a straight diameter
            if (abs(normal.z) < 1e-4) return bounds
            val circleCenter = -Vector2F(normal.x, normal.y) / normal.z
            val radius = sqrt(circleCenter.lengthSquared - 1)
            for (offset in listOf(vec2(-1f, 0f), vec2(1f, 0f), vec2(0f, 1f), vec2(0f, -1f))) {
                val extremum = Vec2<NDC>(circleCenter + offset * radius)
                // Condition ensures extremum is valid
                if (sign((B - A) cross (extremum - A)) != sign((B - A) cross (Vec2<NDC>(circleCenter) - A))) {
                    bounds = bounds.include(extremum)
                }
            }
            return bounds
        }


    }

    object UpperHalfPlane : FlatProjection {
        override val name: String = "Upper half plane"
        override fun project(point: HyperbolicPoint): Vec2<NDC> {
            val (x, y, t) = point
            return Vec2<NDC>(Vector2F(x / (t - y), 1 / (t - y)))
        }

        override fun invProject(ndcPos: Vec2<NDC>): HyperbolicPoint {
            val screenPos = ndcPos.vec
            val x = screenPos.x
            val y = screenPos.y.coerceAtLeast(0.001f)
            val a = x * x + y * y
            return HyperbolicPoint(x / y, (a - 1) / (2 * y))
        }


        override fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect<NDC> {
            val proj1 = project(p1) - Vec2(0f, 1f)
            val proj2 = project(p2) - Vec2(0f, 1f)
            //TODO optimize to find max y via extremum bound similar to Poincare disk, this just covers the entire screen for now.
            return BoundingRect(min(proj1, proj2), max(Vec2(proj1.x, 2f), proj2))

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
            val p = ray.pos
            val d = ray.dir
            val a = d dotM d
            val b = p dotM d
            val c = (p dotM p) + 1f
            val discriminant = b * b - a * c
            if (discriminant < 0f) return null
            val sqrtD = sqrt(discriminant)
            //TODO switch to stable form for when a -> 0
            val t1 = ((-b + sqrtD) / a) // not dividing by 2a because it got factored out by the 2b already
            val t2 = ((-b - sqrtD) / a)

            // Ray goes forwards and hits the upper sheet
            fun isValid(t: Float) = t > 0 && ray.pos.z + t * ray.dir.z > 0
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

        override fun boundLine(p1: HyperbolicPoint, p2: HyperbolicPoint): BoundingRect<NDC> {
            return NDC.fullBounds //TODO implement
        }
    }
}