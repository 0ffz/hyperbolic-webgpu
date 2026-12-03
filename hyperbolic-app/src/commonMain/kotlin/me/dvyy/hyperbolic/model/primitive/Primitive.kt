package me.dvyy.hyperbolic.model.primitive

import me.dvyy.engine.math.Vec3
import me.dvyy.hyperbolic.model.geometry.*
import me.dvyy.hyperbolic.ui.construction.toStringDecimal
import kotlin.math.*


sealed interface HyperbolicShape : Primitive {
    /** Returns the signed distance to this shape for a given [point]. Inside the shape is positive, outside is negative. */
    fun signedDistance(point: HyperbolicPoint): Double

    /** @return The closest point to [point] on this shape, such that the distance between [point] and it is [signedDistance] */
    fun closestPoint(point: HyperbolicPoint): HyperbolicPoint
}

data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : HyperbolicShape {
    /** Normals of the planes through each edge, oriented so the triangle's interior has positive Lorentzian inner product. */
    fun edgeNormals(): List<Vec3<Lorentz>> {
        //TODO write out how this ensures inwards facing normals
        val n0 = a geodesicNormal b
        val n1 = b geodesicNormal c
        val n2 = c geodesicNormal a
        // n0 is unit-normalised, so the sign matches det(a, b, c)
        val s = if (n0 dotL c.toVector() < 0) -1.0 else 1.0
        return listOf(n0 * s, n1 * s, n2 * s)
    }

    override fun signedDistance(point: HyperbolicPoint): Double =
        edgeNormals().minOf { distanceToLine(point, it) }

    //TODO cut off geodesics so the point is actually on triangle
    override fun closestPoint(point: HyperbolicPoint): HyperbolicPoint {
        val m1 = Geodesic(a, b).closestPoint(point)
        val m2 = Geodesic(b, c).closestPoint(point)
        val m3 = Geodesic(c, a).closestPoint(point)
        return listOf(m1, m2, m3).minBy { it.distanceTo(point) }
    }
}

//TODO pass normal and optional endpoints instead?
data class Geodesic(val a: HyperbolicPoint, val b: HyperbolicPoint) : HyperbolicShape {
    val normal = a geodesicNormal b
    override fun signedDistance(point: HyperbolicPoint): Double = -abs(distanceToLine(point, normal))

    override fun closestPoint(point: HyperbolicPoint): HyperbolicPoint {
        return point.boost(perpendicular(point), -distanceToLine(point, normal))
    }

    //TODO llm-generated, review and clean up
    fun perpendicular(through: HyperbolicPoint): Geodesic = Geodesic(
        through,
        (through.toVector() crossL normal)
    )

    //TODO llm-generated, review and clean up
    companion object {
        /**
         * The geodesic H² ∩ [normal]^⊥, where [normal] is space-like (it gets normalised here).
         * [point] is projected onto the line to become [a], so any point works, and [b] is the point at distance 1 from it.
         * The resulting [Geodesic.normal] matches [normal]'s orientation.
         *
         * A factory rather than a constructor: both parameters are value classes over `Vec3`, so a constructor would
         * clash with the primary one on the JVM.
         */
        operator fun invoke(point: HyperbolicPoint, normal: Vec3<Lorentz>): Geodesic {
            val (a, b) = pointsOnLine(point, normal.normalizedSpacelike())
            return Geodesic(a, b)
        }

        /** Two points on the line with unit normal [n]: the foot of [p] on it, and the point 1 further along. */
        private fun pointsOnLine(p: HyperbolicPoint, n: Vec3<Lorentz>): Pair<HyperbolicPoint, HyperbolicPoint> {
            // Foot of p: drop its n-component. (p - s n)∘(p - s n) = -1 - s², so divide by sqrt(1 + s²) to land on H².
            val s = p.toVector() dotL n
            val q = (p.toVector() - n * s) / sqrt(1 + s * s)
            // Unit tangent along the line at q: orthogonal to q (tangent to H²) and to n (stays in the plane).
            var u = (n crossL q).normalizedSpacelike()
            // crossL's handedness decides whether (q, q + u) gives back +n or -n, so pick u's sign to get +n.
            if ((q crossL u) dotL n < 0) u = -u
            val b = q * cosh(1.0) + u * sinh(1.0)
            return q.asHyperbolic() to b.asHyperbolic()
        }
    }
}

data class Circle(val center: HyperbolicPoint, val radius: Double) : HyperbolicShape {
    override fun signedDistance(point: HyperbolicPoint): Double = radius - center.distanceTo(point)
    override fun closestPoint(point: HyperbolicPoint): HyperbolicPoint {
        return point.boost(Geodesic(point, center), -signedDistance(point))
    }

    override fun toString(): String = "circle($center, ${radius.toStringDecimal(2)})"
}

sealed interface Primitive {
    object Background : Primitive

    data class Isomorphism(val matrix: LorentzMatrix) : Primitive
}

//TODO consider wrapping normal as Geodesic or something like it since it needs to be space-like for this to make sense
/** Signed hyperbolic distance from [point] to the geodesic whose (Lorentzian unit, space-like) plane normal is [normal]. */
fun distanceToLine(point: HyperbolicPoint, normal: Vec3<Lorentz>): Double =
    asinh(point.toVector().dotL(normal))

inline fun isometry(shape: HyperbolicShape, definition: (HyperbolicPoint) -> HyperbolicPoint): HyperbolicShape = when (shape) {
    is HyperbolicPoint -> definition(shape)
    is Circle -> Circle(definition(shape.center), shape.radius)
    is Triangle -> Triangle(definition(shape.a), definition(shape.b), definition(shape.c))
    is Geodesic -> Geodesic(definition(shape.a), definition(shape.b))
}

/**
 * Area in hyperbolic units (curvature -1) for this shape.
 *
 * - Circle: integrate the circumference 2π sinh(ρ) over ρ ∈ [0, r], giving 2π(cosh r - 1) = 4π sinh²(r/2).
 *   For small r this is ≈ πr², and it grows like e^r for large r (vs. πr² in the Euclidean plane).
 * - Triangle: Gauss-Bonnet, the area is the angle defect π - (α + β + γ). In particular it is always < π,
 *   with π reached only by an ideal triangle (all vertices at infinity, all angles 0).
 */
val HyperbolicShape.area: Double
    get() = when (this) {
        is HyperbolicPoint -> 0.0
        is Geodesic -> 0.0
        is Circle -> 2 * PI * (cosh(radius) - 1)
        is Triangle -> PI - (angle(c, a, b) + angle(a, b, c) + angle(b, c, a))
    }

/**
 * The (unsigned, in [0, π]) interior angle at [b] between the geodesics ba and bc.
 *
 * Works directly on the hyperboloid:
 * 1. The tangent plane at b is b^⊥ (vectors Lorentz-orthogonal to b), and ∘ restricted to it is positive definite,
 *    so it measures ordinary angles there.
 * 2. The geodesic from b to a lies in span(b, a), so its initial direction at b is a projected onto b^⊥.
 *    Since b ∘ b = -1, that projection is u = a + (a ∘ b) b (check: u ∘ b = a ∘ b - a ∘ b = 0).
 *    Likewise v = c + (c ∘ b) b.
 * 3. Then cos θ = (u ∘ v) / (‖u‖ ‖v‖), as in Euclidean space.
 *
 * Instead of acos (imprecise near 0 and π) this uses atan2 with sin θ from the Lorentzian cross product:
 * (u ⊗ v) ∘ (u ⊗ v) = (u ∘ v)² - (u ∘ u)(v ∘ v) = -‖u‖²‖v‖² sin² θ, so |||u ⊗ v||| = ‖u‖ ‖v‖ sin θ.
 * Both atan2 arguments share the factor ‖u‖ ‖v‖, so u and v never need normalising.
 *
 * The Poincaré disk and upper half-plane are conformal, so there this matches the Euclidean angle between the tangent
 * lines on screen. The hyperboloid view (or a Beltrami-Klein one) isn't conformal, so angles look distorted there.
 */
fun angle(a: HyperbolicPoint, b: HyperbolicPoint, c: HyperbolicPoint): Double {
    val bv = b.toVector()
    val u = a.toVector() + bv * (a dotL b)
    val v = c.toVector() + bv * (c dotL b)
    return atan2((u crossL v).absNormL, u dotL v)
}
