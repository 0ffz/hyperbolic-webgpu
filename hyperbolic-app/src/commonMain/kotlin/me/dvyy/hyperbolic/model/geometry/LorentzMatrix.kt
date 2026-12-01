package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.Mat3
import me.dvyy.hyperbolic.model.primitive.Geodesic
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.HyperbolicShape
import me.dvyy.hyperbolic.model.primitive.isometry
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

    operator fun times(shape: HyperbolicShape): HyperbolicShape = isometry(shape) { this * it }

    /**
     * This transformation as seen from the other side of [line]: `R M R`, with `R` the [reflection] across it.
     * E.g. a boost along a geodesic becomes a boost along its mirror image, and a rotation about a point becomes
     * the opposite rotation about the mirrored point. Since `R⁻¹ = R`, this is a conjugation, so it's still
     * orientation-preserving if this was.
     */
    fun reflectedAcross(line: Geodesic): LorentzMatrix {
        val r = reflection(line)
        return r * this * r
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


        /**
         * Reflection across [line]: `R v = v - 2 <v, n> n`, with `n` the geodesic's unit space-like normal.
         *
         * Points on the line have `<v, n> = 0` and stay put, while `n` maps to `-n`, so `R² = I`. Writing
         * `<v, n> = nᵀ J v` gives the matrix `R = I - 2 n nᵀ J`. Its determinant is -1, so it flips orientation.
         */
        fun reflection(line: Geodesic): LorentzMatrix {
            val n = line.normal.normalizedSpacelike()
            val col = doubleArrayOf(n.x, n.y, n.z)
            // <n, .> as a row vector: J flips the sign of the time component
            val row = doubleArrayOf(n.x, n.y, -n.z)
            val m = DoubleArray(9) { i -> (if (i / 3 == i % 3) 1.0 else 0.0) - 2 * col[i / 3] * row[i % 3] }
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
