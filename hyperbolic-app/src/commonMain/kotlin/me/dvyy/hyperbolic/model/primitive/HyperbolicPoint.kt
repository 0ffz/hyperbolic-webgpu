package me.dvyy.hyperbolic.model.primitive

import korlibs.io.util.toStringDecimal
import me.dvyy.engine.math.*
import me.dvyy.hyperbolic.model.geometry.*
import kotlin.jvm.JvmInline
import kotlin.math.acosh
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
@JvmInline
value class HyperbolicPoint private constructor(
    val lorentz: Vec3<Lorentz>,
) : Primitive {
    constructor(x: Double, y: Double) : this(Vec3(x, y, sqrt(x * x + y * y + 1f)))
    constructor(x: Float, y: Float) : this(Vec3(x, y, sqrt(x * x + y * y + 1f)))

    val x: Double get() = lorentz.x
    val y: Double get() = lorentz.y
    val t: Double get() = lorentz.z

    override fun signedDistance(point: HyperbolicPoint): Double = -distanceTo(point)

    /** Exact geodesic distance in the hyperboloid model TODO llm generated, verify */
    fun distanceTo(other: HyperbolicPoint): Double {
        val coshD = -this.dotL(other)
        return acosh(max(1.0, coshD))
    }

    fun toVector() = Vec3<Lorentz>(x, y, t)

    /** Lorentzian inner product: x1*x2 + y1*y2 - z1*z2 */
    infix fun dotL(other: HyperbolicPoint): Double = lorentz dotL other.lorentz

    /**
     * Returns Lorentzian cross product of both points, normalized by Lorentzian norm.
     * The result is always space-like since points are always time-like.
     */
    infix fun geodesicNormal(other: HyperbolicPoint): Vec3<Lorentz> = lorentz.crossL(other.lorentz).normalizedSpacelike()

    infix fun cross(other: HyperbolicPoint): Vec3<World> {
        return Vec3<World>(x, y, t) cross Vec3<World>(other.x, other.y, other.t)
    }

    operator fun component1() = x
    operator fun component2() = y
    operator fun component3() = t

    override fun toString(): String = "(${x.toStringDecimal(1)}, ${y.toStringDecimal(1)})"
}