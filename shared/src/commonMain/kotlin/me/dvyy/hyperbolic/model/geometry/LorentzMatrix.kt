package me.dvyy.hyperbolic.model.geometry

import korlibs.math.geom.Matrix3
import me.dvyy.engine.helpers.times
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.toHyperbolic
import kotlin.jvm.JvmInline
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.sin
import kotlin.math.sinh

/**
 * Wrapper around a [Matrix3] representing a Lorentz transformation that preserves points on the hyperboloid.
 */
@JvmInline
value class LorentzMatrix private constructor(val matrix: Matrix3) {
    //TODO do we want a check or just prevent construction from a regular matrix?
//    init{
//        require() { "$matrix was not a Lorentz matrix"}
//    }
    fun inverse(): LorentzMatrix {
        return J * transposed() * J
    }


    fun transposed(): LorentzMatrix = LorentzMatrix(matrix.transposed())

    operator fun times(other: LorentzMatrix): LorentzMatrix = LorentzMatrix(matrix * other.matrix)

    operator fun times(point: HyperbolicPoint): HyperbolicPoint {
        return matrix.times(point.toVector()).toHyperbolic()
    }

    companion object {
        val J = LorentzMatrix(
            Matrix3.fromRows(
                1f, 0f, 0f,
                0f, 1f, 0f,
                0f, 0f, -1f
            )
        )

        /**
         * TODO this is llm-generated as a placeholder, finish writing out in report first then rewrite this to the method I find there.
         *
         * Lorentz transformation (a pure boost along the geodesic) mapping [from] onto [to].
         *
         * With <a, b> the Minkowski product (signature +,+,-) and s = from + to:
         *   M v = v - 2 <from, v> to + <s, v> s / (1 - <from, to>)
         * Check: M from = from + 2 to - s = to.
         */
        fun translation(from: HyperbolicPoint, to: HyperbolicPoint): LorentzMatrix {
            val p = from.toVector()
            val q = to.toVector()
            val s = p + q
            val k = 1f / (1f - (from dotM to))
            // <p, .> and <s, .> as row vectors: the metric flips the sign of the last component
            val jp = floatArrayOf(p.x, p.y, -p.z)
            val js = floatArrayOf(s.x, s.y, -s.z)
            val qa = floatArrayOf(q.x, q.y, q.z)
            val sa = floatArrayOf(s.x, s.y, s.z)
            val m = FloatArray(9)
            for (i in 0 until 3) for (j in 0 until 3) {
                m[i * 3 + j] = (if (i == j) 1f else 0f) - 2f * qa[i] * jp[j] + k * sa[i] * js[j]
            }
            return LorentzMatrix(
                Matrix3.fromRows(
                    m[0], m[1], m[2],
                    m[3], m[4], m[5],
                    m[6], m[7], m[8],
                )
            )
        }

        /** Translates by hyperbolic distance [d] on the x-axis. */
        fun xAxisTranslation(d: Float) = LorentzMatrix(
            Matrix3.fromRows(
                cosh(d), 0f, sinh(d),
                0f, 1f, 0f,
                sinh(d), 0f, cosh(d),
            )
        )

        /** Translates by hyperbolic distance [d] on the y-axis. */
        fun yAxisTranslation(d: Float) = LorentzMatrix(
            Matrix3.fromRows(
                1f, 0f, 0f,
                0f, cosh(d), sinh(d),
                0f, sinh(d), cosh(d),
            )
        )

        /** Spatial rotation that fixes (0,0,1) and rotates the plane about it by [rad] radians. */
        fun originRotation(rad: Float) = LorentzMatrix(
            Matrix3.fromRows(
                cos(rad), -sin(rad), 0f,
                sin(rad), cos(rad), 0f,
                0f, 0f, 1f
            )
        )
    }
}
