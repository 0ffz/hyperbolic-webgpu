package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.*
import me.dvyy.generated.shaders.Circle
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.jvm.JvmInline
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.sin
import kotlin.math.sinh

/**
 * Wrapper around a [Mat3] representing a Lorentz transformation that preserves points on the hyperboloid.
 */
@JvmInline
value class LorentzMatrix private constructor(val matrix: Mat3<Lorentz, Lorentz>) {
    //TODO do we want a check or just prevent construction from a regular matrix?
//    init{
//        require() { "$matrix was not a Lorentz matrix"}
//    }
    fun inverse(): LorentzMatrix {
        return LorentzMatrix(J * matrix.transposed() * J)
    }


    fun transposed(): LorentzMatrix = LorentzMatrix(matrix.transposed())

    operator fun times(other: LorentzMatrix): LorentzMatrix = LorentzMatrix(matrix * other.matrix)

    operator fun times(point: HyperbolicPoint): HyperbolicPoint {
        return matrix.times(point.toVector()).asHyperbolic()
    }

    operator fun times(shape: Primitive): Primitive = when(shape) {
        is HyperbolicPoint -> this * shape
        Primitive.Background -> TODO()
        is Primitive.Circle -> Primitive.Circle(this * shape.center, shape.radius)
        is Primitive.Geodesic -> Primitive.Geodesic(this * shape.a, this * shape.b)
        is Primitive.Isomorphism -> TODO()
        is Primitive.Triangle -> Primitive.Triangle(this * shape.a, this * shape.b, this * shape.c)
    }

    companion object {
        private val J = Mat3.diagonal<Lorentz>(1.0, 1.0, -1.0)

        /**
         * TODO this is llm-generated as a placeholder, finish writing out in report first then rewrite this to the method I find there.
         *
         * Lorentz transformation (a pure boost along the geodesic) mapping [from] onto [to].
         *
         * With <a, b> the Lorentzian inner product (signature +,+,-) and s = from + to:
         *   M v = v - 2 <from, v> to + <s, v> s / (1 - <from, to>)
         * Check: M from = from + 2 to - s = to.
         */
        fun translation(from: HyperbolicPoint, to: HyperbolicPoint): LorentzMatrix {
            val p = from.toVector()
            val q = to.toVector()
            val s = p + q
            val k = 1f / (1f - (from dotL to))
            // <p, .> and <s, .> as row vectors: the metric flips the sign of the last component
            val jp = doubleArrayOf(p.x, p.y, -p.z)
            val js = doubleArrayOf(s.x, s.y, -s.z)
            val qa = doubleArrayOf(q.x, q.y, q.z)
            val sa = doubleArrayOf(s.x, s.y, s.z)
            val m = DoubleArray(9)
            for (i in 0 until 3) for (j in 0 until 3) {
                m[i * 3 + j] = ((if (i == j) 1f else 0f) - 2f * qa[i] * jp[j] + k * sa[i] * js[j])
            }
            return LorentzMatrix(
                Mat3.fromRows(
                    m[0], m[1], m[2],
                    m[3], m[4], m[5],
                    m[6], m[7], m[8],
                )
            )
        }

        /** Translates by hyperbolic distance [d] on the x-axis. */
        fun xAxisTranslation(d: Double) = LorentzMatrix(
            Mat3.fromRows(
                cosh(d), 0.0, sinh(d),
                0.0, 1.0, 0.0,
                sinh(d), 0.0, cosh(d),
            )
        )

        /** Translates by hyperbolic distance [d] on the y-axis. */
        fun yAxisTranslation(d: Double) = LorentzMatrix(
            Mat3.fromRows(
                1.0, 0.0, 0.0,
                0.0, cosh(d), sinh(d),
                0.0, sinh(d), cosh(d),
            )
        )

        /** Spatial rotation that fixes (0,0,1) and rotates the plane about it by [rad] radians. */
        fun originRotation(rad: Double) = LorentzMatrix(
            Mat3.fromRows(
                cos(rad), -sin(rad), 0.0,
                sin(rad), cos(rad), 0.0,
                0.0, 0.0, 1.0
            )
        )
    }
}
