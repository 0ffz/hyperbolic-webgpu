package me.dvyy.hyperbolic.model.primitive

import me.dvyy.engine.math.Vec3
import me.dvyy.engine.math.World
import me.dvyy.engine.math.cross
import me.dvyy.hyperbolic.model.geometry.*
import me.dvyy.hyperbolic.ui.construction.toStringDecimal
import kotlin.jvm.JvmInline
import kotlin.math.asinh
import kotlin.math.cosh
import kotlin.math.sinh
import kotlin.math.sqrt

/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
@JvmInline
value class HyperbolicPoint private constructor(
    val lorentz: Vec3<Lorentz>,
) : HyperbolicShape {
    constructor(x: Double, y: Double) : this(Vec3(x, y, sqrt(x * x + y * y + 1f)))
    constructor(x: Float, y: Float) : this(Vec3(x, y, sqrt(x * x + y * y + 1f)))

    val x: Double get() = lorentz.x
    val y: Double get() = lorentz.y
    val t: Double get() = lorentz.z //TODO probably change to w for consistency with docs

    override fun signedDistance(point: HyperbolicPoint): Double = -distanceTo(point)
    override fun closestPoint(point: HyperbolicPoint): HyperbolicPoint = this

    /**
     * Distance between two points.
     *
     * See docs/content/technical/topics/signed-distances.typ
     * TODO llm generated, review, add explanation to docs, noting this is an expanded variant which doesn't lose floating point precision
     */
    fun distanceTo(other: HyperbolicPoint): Double = 2.0 * asinh((lorentz - other.lorentz).absNormL / 2.0)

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

    //TODO llm-generated, write out derivation
    /** Applies the boost of distance [d] along [geodesic] to [p] without building a matrix. */
    fun boost(geodesic: Geodesic, d: Double): HyperbolicPoint {
        val p = this
        val n = geodesic.normal
        val ch = cosh(d);
        val sh = sinh(d)
        val pn = p.x * n.x + p.y * n.y - p.t * n.z      // <p, n>
        val c = (ch - 1.0) * pn
        // n crossL p, only x and y are needed
        val cx = n.y * p.t - n.z * p.y
        val cy = n.z * p.x - n.x * p.t
        return HyperbolicPoint(
            ch * p.x + sh * cx - c * n.x,
            ch * p.y + sh * cy - c * n.y,
        )
    }

    operator fun component1() = x
    operator fun component2() = y
    operator fun component3() = t

    override fun toString(): String = "(${x.toStringDecimal(4)}, ${y.toStringDecimal(4)})"
}