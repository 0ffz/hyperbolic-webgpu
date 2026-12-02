package me.dvyy.hyperbolic.model.geometry

import me.dvyy.engine.math.Mat3
import me.dvyy.hyperbolic.model.primitive.Geodesic
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.HyperbolicShape
import me.dvyy.hyperbolic.model.primitive.isometry
import kotlin.jvm.JvmInline
import kotlin.math.*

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
         * Translation (boost) by hyperbolic distance [distance] along [line], moving [Geodesic.a] towards [Geodesic.b].
         * Points on the line slide along it, every other point moves along a curve at constant distance from it.
         *
         * With `n` the line's unit space-like normal, let `K v = n ⊗ v` (Lorentzian cross product). `K n = 0`, and on the
         * plane `n^⊥` containing the line `K² = I`, so `K² = I - n nᵀ J` everywhere. That makes `K` the generator of the
         * boost and the exponential series splits into cosh/sinh like for a rotation:
         *   B = exp(d K) = I + sinh(d) K + (cosh(d) - 1) K² = cosh(d) I + sinh(d) K - (cosh(d) - 1) n nᵀ J
         * For a point `p` on the line, `K p` is the unit tangent there, so `B p = cosh(d) p + sinh(d) K p`.
         */
        fun translation(line: Geodesic, distance: Double): LorentzMatrix {
            val n = line.normal.normalizedSpacelike()
            val ch = cosh(distance)
            val sh = sinh(distance)
            // K = J [n]×, the Lorentzian cross product n ⊗ v as a matrix
            val k = doubleArrayOf(
                0.0, -n.z, n.y,
                n.z, 0.0, -n.x,
                n.y, -n.x, 0.0,
            )
            val col = doubleArrayOf(n.x, n.y, n.z)
            // <n, .> as a row vector: J flips the sign of the time component
            val row = doubleArrayOf(n.x, n.y, -n.z)
            val m = DoubleArray(9) { i ->
                (if (i / 3 == i % 3) ch else 0.0) + sh * k[i] - (ch - 1) * col[i / 3] * row[i % 3]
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
         * Translation along the geodesic through [from] and [to] that maps [from] onto [to].
         * Identity when the points coincide, since the geodesic between them is then undefined.
         *
         * The distance comes from `sinh(d) = |||from ⊗ to|||` rather than `cosh(d) = -<from, to>`: acosh is badly
         * conditioned near 1, so equal points would get d ≈ 1e-8 from rounding instead of exactly 0.
         */
        fun translation(from: HyperbolicPoint, to: HyperbolicPoint): LorentzMatrix {
            val sinhD = (from.toVector() crossL to.toVector()).absNormL
            if (sinhD < 1e-12) return identity
            return translation(Geodesic(from, to), asinh(sinhD))
        }

        val identity = LorentzMatrix(Mat3.identity())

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
