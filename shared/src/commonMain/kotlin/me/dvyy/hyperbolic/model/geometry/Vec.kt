package me.dvyy.hyperbolic.model.geometry

import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * A 2D vector tagged with the [Space] it's in, so positions in different spaces can't be mixed. Operations only combine vectors in the same space.
 *
 * Only metric-independent (linear) operations are members. Anything depending on an inner product (dot, length, normalized, cross)
 * is an extension restricted to [Euclidean] spaces, or to [Lorentz] for the Lorentzian versions.
 */
data class Vec2<S : Space>(val x: Double, val y: Double) {
    constructor() : this(0.0, 0.0)

    /** Widening from Float is lossless, so this is safe to use with screen-space values. */
    constructor(x: Float, y: Float) : this(x.toDouble(), y.toDouble())

    operator fun unaryMinus() = Vec2<S>(-x, -y)
    operator fun plus(other: Vec2<S>) = Vec2<S>(x + other.x, y + other.y)
    operator fun minus(other: Vec2<S>) = Vec2<S>(x - other.x, y - other.y)
    operator fun times(scale: Double) = Vec2<S>(x * scale, y * scale)
    operator fun div(scale: Double) = Vec2<S>(x / scale, y / scale)

    fun withZ(z: Double) = Vec3<S>(x, y, z)
    fun withZW(z: Double, w: Double) = Vec4<S>(x, y, z, w)
}

operator fun <S : Space> Double.times(v: Vec2<S>) = v * this

/** Componentwise minimum, e.g. for growing a bounding rectangle. */
fun <S : Space> min(a: Vec2<S>, b: Vec2<S>) = Vec2<S>(minOf(a.x, b.x), minOf(a.y, b.y))

/** Componentwise maximum, e.g. for growing a bounding rectangle. */
fun <S : Space> max(a: Vec2<S>, b: Vec2<S>) = Vec2<S>(maxOf(a.x, b.x), maxOf(a.y, b.y))

/** A 3D vector tagged with the [Space] it's in, see [Vec2]. */
data class Vec3<S : Space>(val x: Double, val y: Double, val z: Double) {
    constructor() : this(0.0, 0.0, 0.0)

    /** Widening from Float is lossless, so this is safe to use with screen-space values. */
    constructor(x: Float, y: Float, z: Float) : this(x.toDouble(), y.toDouble(), z.toDouble())

    val xy: Vec2<S> get() = Vec2(x, y)

    fun withW(w: Double) = Vec4<S>(x, y, z, w)

    operator fun unaryMinus() = Vec3<S>(-x, -y, -z)
    operator fun plus(other: Vec3<S>) = Vec3<S>(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3<S>) = Vec3<S>(x - other.x, y - other.y, z - other.z)
    operator fun times(scale: Double) = Vec3<S>(x * scale, y * scale, z * scale)
    operator fun div(scale: Double) = Vec3<S>(x / scale, y / scale, z / scale)
}

operator fun <S : Space> Double.times(v: Vec3<S>) = v * this

/** A 4D vector tagged with the [Space] it's in, see [Vec2]. Read as homogeneous coordinates of a point in [S] (w = 1 for points, w = 0 for directions). */
data class Vec4<S : Space>(val x: Double, val y: Double, val z: Double, val w: Double) {
    constructor() : this(0.0, 0.0, 0.0, 0.0)

    /** Widening from Float is lossless, so this is safe to use with screen-space values. */
    constructor(x: Float, y: Float, z: Float, w: Float) : this(x.toDouble(), y.toDouble(), z.toDouble(), w.toDouble())

    val xy: Vec2<S> get() = Vec2(x, y)
    val xyz: Vec3<S> get() = Vec3(x, y, z)

    operator fun unaryMinus() = Vec4<S>(-x, -y, -z, -w)
    operator fun plus(other: Vec4<S>) = Vec4<S>(x + other.x, y + other.y, z + other.z, w + other.w)
    operator fun minus(other: Vec4<S>) = Vec4<S>(x - other.x, y - other.y, z - other.z, w - other.w)
    operator fun times(scale: Double) = Vec4<S>(x * scale, y * scale, z * scale, w * scale)
    operator fun div(scale: Double) = Vec4<S>(x / scale, y / scale, z / scale, w / scale)

    /** Divides through by [w], taking a homogeneous point back to 3D (e.g. after a perspective projection). */
    fun perspectiveDivide(): Vec3<S> = Vec3(x / w, y / w, z / w)
}

operator fun <S : Space> Double.times(v: Vec4<S>) = v * this

// --- Euclidean operations ---

infix fun <S : Euclidean> Vec2<S>.dot(other: Vec2<S>): Double = x * other.x + y * other.y

/** Scalar cross product `x * other.y - y * other.x`. */
infix fun <S : Euclidean> Vec2<S>.cross(other: Vec2<S>): Double = x * other.y - y * other.x

val <S : Euclidean> Vec2<S>.lengthSquared: Double get() = this dot this
val <S : Euclidean> Vec2<S>.length: Double get() = hypot(x, y)
fun <S : Euclidean> Vec2<S>.distanceTo(other: Vec2<S>): Double = (this - other).length
fun <S : Euclidean> Vec2<S>.normalized(): Vec2<S> = this / length

infix fun <S : Euclidean> Vec3<S>.dot(other: Vec3<S>): Double = x * other.x + y * other.y + z * other.z

infix fun <S : Euclidean> Vec3<S>.cross(other: Vec3<S>) = Vec3<S>(
    y * other.z - z * other.y,
    z * other.x - x * other.z,
    x * other.y - y * other.x,
)

val <S : Euclidean> Vec3<S>.lengthSquared: Double get() = this dot this
val <S : Euclidean> Vec3<S>.length: Double get() = sqrt(lengthSquared)
fun <S : Euclidean> Vec3<S>.distanceTo(other: Vec3<S>): Double = (this - other).length
fun <S : Euclidean> Vec3<S>.normalized(): Vec3<S> = this / length

infix fun <S : Euclidean> Vec4<S>.dot(other: Vec4<S>): Double = x * other.x + y * other.y + z * other.z + w * other.w

val <S : Euclidean> Vec4<S>.lengthSquared: Double get() = this dot this
val <S : Euclidean> Vec4<S>.length: Double get() = sqrt(lengthSquared)
fun <S : Euclidean> Vec4<S>.distanceTo(other: Vec4<S>): Double = (this - other).length
fun <S : Euclidean> Vec4<S>.normalized(): Vec4<S> = this / length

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