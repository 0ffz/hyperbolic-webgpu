package me.dvyy.engine.math

import kotlin.math.sqrt

/**
 * A 2D vector tagged with the [Space] it's in, so positions in different spaces can't be mixed. Operations only combine vectors in the same space.
 *
 * Only metric-independent (linear) operations are members. Anything depending on an inner product (dot, length, normalized, cross)
 * is an extension restricted to [Euclidean] spaces, or live next to the space they belong to (e.g. the Lorentzian versions).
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

/** Plain sqrt rather than `hypot`: hypot guards against overflow we never hit, and is several times slower on the JVM. */
val <S : Euclidean> Vec2<S>.length: Double get() = sqrt(lengthSquared)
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
