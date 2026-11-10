package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.*
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lorentzian 3-space R^{2,1} with coordinates (x, y, t) and Lorentzian inner product x ∘ y = x1*x2 + y1*y2 - t1*t2, the ambient space of the hyperboloid.
 * Only Lorentzian operations (dotL, crossL, normSquaredL) are defined here; Euclidean dot/length/normalized are meaningless for these vectors.
 */
object Lorentz : Space

/** The whole [NDC] square. */
val NDC.fullBounds get() = Projection.BoundingRect<NDC>(Vec2(-1f, -1f), Vec2(1f, 1f))

// --- Lorentzian operations (Ratcliffe ch. 3) ---

/** Lorentzian inner product x ∘ y = `x1*x2 + y1*y2 - t1*t2`. Negative for time-like vectors (on the hyperboloid it's exactly -1), positive for space-like. */
infix fun Vec3<Lorentz>.dotL(other: Vec3<Lorentz>): Double = x * other.x + y * other.y - z * other.z

fun Vec3<Lorentz>.asHyperbolic() = HyperbolicPoint(this.x, this.y)

/**
 * Lorentzian cross product a ⊗ b = J(a × b): the Euclidean cross product with the last component negated, so the result is
 * Lorentz-orthogonal to both inputs, `(a crossL b) dotL a == 0`. For two points on the hyperboloid this is the normal of
 * the plane through the origin containing both, i.e. of their geodesic.
 */
infix fun Vec3<Lorentz>.crossL(other: Vec3<Lorentz>) = Vec3<Lorentz>(
    y * other.z - z * other.y,
    z * other.x - x * other.z,
    -(x * other.y - y * other.x),
)
/** ‖x‖² = x ∘ x, Ratcliffe's Lorentzian norm squared. Signed: > 0 space-like, 0 light-like, < 0 time-like. */
val Vec3<Lorentz>.normSquaredL: Double get() = this dotL this

/** |||x|||, the absolute value of the Lorentzian norm. Real for every vector. */
val Vec3<Lorentz>.absNormL: Double get() = sqrt(abs(normSquaredL))

//TODO decide whether we want to throw when trying to normalize time-like.
fun Vec3<Lorentz>.normalizedSpacelike(): Vec3<Lorentz> {
    val n2 = normSquaredL
//    require(n2 > 0) { "Expected a space-like vector, got ‖x‖² = $n2" }
    return this / sqrt(n2)
}