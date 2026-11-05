package me.dvyy.hyperbolic.model.geometry

import kotlin.math.abs

/**
 * A 3x3 linear map taking vectors in [From] to vectors in [To], see [Mat4] for how the space tags work.
 *
 * Note the tags only check *which* spaces are connected, not what kind of map this is. E.g. any matrix type-checks as
 * `Mat3<Lorentz, Lorentz>`, so wrappers like `LorentzMatrix` should keep a [Mat3] private and only build it from valid factories.
 *
 * Stored row-major in doubles.
 */
class Mat3<From : Space, To : Space> private constructor(private val m: DoubleArray) {
    init {
        require(m.size == 9) { "Mat3 needs 9 entries, got ${m.size}" }
    }

    operator fun get(row: Int, col: Int): Double = m[row * 3 + col]

    operator fun times(v: Vec3<From>): Vec3<To> = Vec3(
        m[0] * v.x + m[1] * v.y + m[2] * v.z,
        m[3] * v.x + m[4] * v.y + m[5] * v.z,
        m[6] * v.x + m[7] * v.y + m[8] * v.z,
    )

    /** Reads right to left like math: `(A * B) v = A (B v)`, so B is applied first. The shared middle space has to line up. */
    operator fun <Prev : Space> times(other: Mat3<Prev, From>): Mat3<Prev, To> {
        val o = other.m
        return Mat3(DoubleArray(9) { i ->
            val row = i / 3
            val col = i % 3
            m[row * 3 + 0] * o[0 * 3 + col] +
                    m[row * 3 + 1] * o[1 * 3 + col] +
                    m[row * 3 + 2] * o[2 * 3 + col]
        })
    }

    operator fun times(scale: Double): Mat3<From, To> = Mat3(DoubleArray(9) { m[it] * scale })

    /**
     * Swaps rows and columns. Typed as going back from [To] to [From] since that's how it's used in practice:
     * for a rotation the transpose *is* the inverse, and for a Lorentz matrix the inverse is `J Mᵀ J`.
     * For a general matrix it's not an inverse, so don't treat it as one.
     */
    fun transposed(): Mat3<To, From> = Mat3(DoubleArray(9) { i -> m[(i % 3) * 3 + i / 3] })

    /** Determinant via the scalar triple product of the rows: `r0 · (r1 × r2)`. */
    fun determinant(): Double =
        m[0] * (m[4] * m[8] - m[5] * m[7]) -
                m[1] * (m[3] * m[8] - m[5] * m[6]) +
                m[2] * (m[3] * m[7] - m[4] * m[6])

    /**
     * General inverse via the adjugate. For 3x3 this has a nice geometric reading: with columns c0, c1, c2, the rows of
     * the inverse are `c1 × c2`, `c2 × c0`, `c0 × c1`, each divided by `det = c0 · (c1 × c2)`. Row i is perpendicular to
     * every column except column i, which is exactly what `M⁻¹ M = I` asks for.
     *
     * Prefer a structure-specific inverse when one exists (transpose for rotations, `J Mᵀ J` for Lorentz matrices):
     * those are exact, while this one divides by the determinant.
     */
    fun inverted(): Mat3<To, From> {
        val det = determinant()
        require(abs(det) > 1e-12) { "Matrix is singular:\n$this" }
        // Columns of this matrix
        val c0x = m[0]; val c0y = m[3]; val c0z = m[6]
        val c1x = m[1]; val c1y = m[4]; val c1z = m[7]
        val c2x = m[2]; val c2y = m[5]; val c2z = m[8]
        val invDet = 1.0 / det
        return fromRows(
            // c1 × c2
            (c1y * c2z - c1z * c2y) * invDet, (c1z * c2x - c1x * c2z) * invDet, (c1x * c2y - c1y * c2x) * invDet,
            // c2 × c0
            (c2y * c0z - c2z * c0y) * invDet, (c2z * c0x - c2x * c0z) * invDet, (c2x * c0y - c2y * c0x) * invDet,
            // c0 × c1
            (c0y * c1z - c0z * c1y) * invDet, (c0z * c1x - c0x * c1z) * invDet, (c0x * c1y - c0y * c1x) * invDet,
        )
    }

    override fun equals(other: Any?): Boolean = other is Mat3<*, *> && m.contentEquals(other.m)
    override fun hashCode(): Int = m.contentHashCode()
    override fun toString(): String = (0 until 3).joinToString("\n", prefix = "Mat3(\n", postfix = "\n)") { row ->
        (0 until 3).joinToString(", ", prefix = "  ") { col -> m[row * 3 + col].toString() }
    }

    companion object {
        private fun identityArray() = DoubleArray(9) { if (it / 3 == it % 3) 1.0 else 0.0 }

        fun <S : Space> identity(): Mat3<S, S> = Mat3(identityArray())

        /** Identity matrix that relabels vectors from [From] to [To], see [Mat4.identityBetween]. */
        fun <From : Space, To : Space> identityBetween(): Mat3<From, To> = Mat3(identityArray())

        fun <From : Space, To : Space> fromRows(
            m00: Double, m01: Double, m02: Double,
            m10: Double, m11: Double, m12: Double,
            m20: Double, m21: Double, m22: Double,
        ): Mat3<From, To> = Mat3(
            doubleArrayOf(
                m00, m01, m02,
                m10, m11, m12,
                m20, m21, m22,
            )
        )

        /** Column i is where the i-th basis vector of [From] lands, so the columns live in [To]. */
        fun <From : Space, To : Space> fromColumns(c0: Vec3<To>, c1: Vec3<To>, c2: Vec3<To>): Mat3<From, To> = fromRows(
            c0.x, c1.x, c2.x,
            c0.y, c1.y, c2.y,
            c0.z, c1.z, c2.z,
        )

        /** Diagonal matrix, e.g. `diagonal<Lorentz>(1.0, 1.0, -1.0)` for the metric J. */
        fun <S : Space> diagonal(d0: Double, d1: Double, d2: Double): Mat3<S, S> = fromRows(
            d0, 0.0, 0.0,
            0.0, d1, 0.0,
            0.0, 0.0, d2,
        )
    }
}
