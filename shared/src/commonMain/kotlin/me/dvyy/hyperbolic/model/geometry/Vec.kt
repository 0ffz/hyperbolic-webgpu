package me.dvyy.hyperbolic.model.geometry

import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3F
import korlibs.math.geom.max
import korlibs.math.geom.min
import kotlin.jvm.JvmInline

/** A [Vector2F] tagged with the [Space] it's in, so positions in different spaces can't be mixed. Operations only combine vectors in the same space. */
@JvmInline
value class Vec2<S : Space>(val vec: Vector2F) {
    val x: Float get() = vec.x
    val y: Float get() = vec.y

    constructor(x: Float, y: Float) : this(Vector2F(x, y))
    constructor(x: Double, y: Double) : this(Vector2F(x, y))

    operator fun unaryMinus() = Vec2<S>(-vec)
    operator fun plus(other: Vec2<S>) = Vec2<S>(vec + other.vec)
    operator fun minus(other: Vec2<S>) = Vec2<S>(vec - other.vec)
    operator fun times(scale: Float) = Vec2<S>(vec * scale)
    operator fun div(scale: Float) = Vec2<S>(vec / scale)

    infix fun dot(other: Vec2<S>): Float = vec dot other.vec

    /** Scalar cross product `x * other.y - y * other.x`. */
    infix fun cross(other: Vec2<S>): Float = vec cross other.vec

    val length: Float get() = vec.length
    val lengthSquared: Float get() = vec.lengthSquared
    fun distanceTo(other: Vec2<S>): Float = vec.distanceTo(other.vec)
    fun normalized() = Vec2<S>(vec.normalized)

    fun withZ(z: Float) = Vec3<S>(vec.x, vec.y, z)

    override fun toString() = "Vec2$vec"
}

operator fun <S : Space> Float.times(v: Vec2<S>) = v * this

/** Componentwise minimum, e.g. for growing a bounding rectangle. */
fun <S : Space> min(a: Vec2<S>, b: Vec2<S>) = Vec2<S>(min(a.vec, b.vec))

/** Componentwise maximum, e.g. for growing a bounding rectangle. */
fun <S : Space> max(a: Vec2<S>, b: Vec2<S>) = Vec2<S>(max(a.vec, b.vec))

/** A [Vector3F] tagged with the [Space] it's in, see [Vec2]. */
@JvmInline
value class Vec3<S : Space>(val vec: Vector3F) {
    val x: Float get() = vec.x
    val y: Float get() = vec.y
    val z: Float get() = vec.z

    constructor(x: Float, y: Float, z: Float) : this(Vector3F(x, y, z))
    constructor(x: Double, y: Double, z: Double) : this(Vector3F(x, y, z))

    val xy: Vec2<S> get() = Vec2(Vector2F(vec.x, vec.y))

    operator fun unaryMinus() = Vec3<S>(-vec)
    operator fun plus(other: Vec3<S>) = Vec3<S>(vec + other.vec)
    operator fun minus(other: Vec3<S>) = Vec3<S>(vec - other.vec)
    operator fun times(scale: Float) = Vec3<S>(vec * scale)
    operator fun div(scale: Float) = Vec3<S>(vec / scale)

    infix fun dot(other: Vec3<S>): Float = vec dot other.vec

    /** Lorentz inner product */
    infix fun dotM(other: Vec3<S>): Float {
        val b = other.vec
        return (x * b.x) + (y * b.y) - (z * b.z)
    }

    infix fun cross(other: Vec3<S>) = Vec3<S>(vec cross other.vec)

    val length: Float get() = vec.length
    val lengthSquared: Float get() = vec.lengthSquared
    fun distanceTo(other: Vec3<S>): Float = vec.distanceTo(other.vec)
    fun normalized() = Vec3<S>(vec.normalized())

    override fun toString() = "Vec3$vec"
}

operator fun <S : Space> Float.times(v: Vec3<S>) = v * this

