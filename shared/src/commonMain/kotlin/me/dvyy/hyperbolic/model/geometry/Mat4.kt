package me.dvyy.hyperbolic.model.geometry

import kotlin.math.abs
import kotlin.math.tan

/**
 * A 4x4 projective map taking homogeneous points in [From] to homogeneous points in [To].
 *
 * The space tags are phantom types: they only exist at compile time, so composing matrices in the wrong order
 * (e.g. `view * projection`) is a type error at no runtime cost. A [Vec4] is read as homogeneous coordinates of a point
 * in its space, so clip space is just `Vec4<NDC>` before [Vec4.perspectiveDivide].
 *
 * Stored row-major in doubles; narrowed with [toColumnMajorFloats] only when uploading to the GPU.
 */
class Mat4<From : Space, To : Space> private constructor(private val m: DoubleArray) {
    init {
        require(m.size == 16) { "Mat4 needs 16 entries, got ${m.size}" }
    }

    operator fun get(row: Int, col: Int): Double = m[row * 4 + col]

    operator fun times(v: Vec4<From>): Vec4<To> = Vec4(
        m[0] * v.x + m[1] * v.y + m[2] * v.z + m[3] * v.w,
        m[4] * v.x + m[5] * v.y + m[6] * v.z + m[7] * v.w,
        m[8] * v.x + m[9] * v.y + m[10] * v.z + m[11] * v.w,
        m[12] * v.x + m[13] * v.y + m[14] * v.z + m[15] * v.w,
    )

    /** Reads right to left like math: `(A * B) v = A (B v)`, so B is applied first. The shared middle space has to line up. */
    operator fun <Prev : Space> times(other: Mat4<Prev, From>): Mat4<Prev, To> {
        val o = other.m
        return Mat4(DoubleArray(16) { i ->
            val row = i / 4
            val col = i % 4
            m[row * 4 + 0] * o[0 * 4 + col] +
                    m[row * 4 + 1] * o[1 * 4 + col] +
                    m[row * 4 + 2] * o[2 * 4 + col] +
                    m[row * 4 + 3] * o[3 * 4 + col]
        })
    }

    /**
     * General inverse via Gauss-Jordan elimination with partial pivoting: row-reduce `[M | I]` to `[I | M⁻¹]`.
     * Pivoting on the largest remaining entry in each column keeps us from dividing by tiny numbers.
     */
    fun inverted(): Mat4<To, From> {
        val a = m.copyOf()
        val inv = identityArray()
        for (col in 0 until 4) {
            // Swap the row with the largest entry in this column into the pivot position
            val pivot = (col until 4).maxBy { abs(a[it * 4 + col]) }
            require(abs(a[pivot * 4 + col]) > 1e-12) { "Matrix is singular:\n$this" }
            if (pivot != col) {
                swapRows(a, pivot, col)
                swapRows(inv, pivot, col)
            }
            // Scale the pivot row so the pivot becomes 1
            val p = a[col * 4 + col]
            for (j in 0 until 4) {
                a[col * 4 + j] /= p
                inv[col * 4 + j] /= p
            }
            // Eliminate this column from every other row
            for (row in 0 until 4) {
                if (row == col) continue
                val factor = a[row * 4 + col]
                if (factor == 0.0) continue
                for (j in 0 until 4) {
                    a[row * 4 + j] -= factor * a[col * 4 + j]
                    inv[row * 4 + j] -= factor * inv[col * 4 + j]
                }
            }
        }
        return Mat4(inv)
    }

    /** Narrows to floats for GPU upload, column-major to match what `Mat4x4fStruct` and the shaders expect. */
    fun toColumnMajorFloats(): FloatArray = FloatArray(16) { i -> m[(i % 4) * 4 + i / 4].toFloat() }

    override fun equals(other: Any?): Boolean = other is Mat4<*, *> && m.contentEquals(other.m)
    override fun hashCode(): Int = m.contentHashCode()
    override fun toString(): String = (0 until 4).joinToString("\n", prefix = "Mat4(\n", postfix = "\n)") { row ->
        (0 until 4).joinToString(", ", prefix = "  ") { col -> m[row * 4 + col].toString() }
    }

    companion object {
        private fun identityArray() = DoubleArray(16) { if (it / 4 == it % 4) 1.0 else 0.0 }

        private fun swapRows(a: DoubleArray, r1: Int, r2: Int) {
            for (j in 0 until 4) {
                val tmp = a[r1 * 4 + j]
                a[r1 * 4 + j] = a[r2 * 4 + j]
                a[r2 * 4 + j] = tmp
            }
        }

        fun <S : Space> identity(): Mat4<S, S> = Mat4(identityArray())

        /**
         * Identity matrix that relabels points from [From] to [To], for when two spaces coincide in some configuration
         * (e.g. [World] and [View] for flat projections, which have no camera). The type arguments at the call site document this.
         */
        fun <From : Space, To : Space> identityBetween(): Mat4<From, To> = Mat4(identityArray())

        fun <From : Space, To : Space> fromRows(
            m00: Double, m01: Double, m02: Double, m03: Double,
            m10: Double, m11: Double, m12: Double, m13: Double,
            m20: Double, m21: Double, m22: Double, m23: Double,
            m30: Double, m31: Double, m32: Double, m33: Double,
        ): Mat4<From, To> = Mat4(
            doubleArrayOf(
                m00, m01, m02, m03,
                m10, m11, m12, m13,
                m20, m21, m22, m23,
                m30, m31, m32, m33,
            )
        )

        fun <S : Space> scale(x: Double, y: Double, z: Double): Mat4<S, S> = fromRows(
            x, 0.0, 0.0, 0.0,
            0.0, y, 0.0, 0.0,
            0.0, 0.0, z, 0.0,
            0.0, 0.0, 0.0, 1.0,
        )

        fun <S : Space> translation(x: Double, y: Double, z: Double): Mat4<S, S> = fromRows(
            1.0, 0.0, 0.0, x,
            0.0, 1.0, 0.0, y,
            0.0, 0.0, 1.0, z,
            0.0, 0.0, 0.0, 1.0,
        )

        /**
         * Camera at [eye] looking at [target]. The rows are the camera's basis vectors, so this rotates world into the
         * camera's frame after translating [eye] to the origin. The camera looks down its own -z axis.
         */
        fun lookAt(eye: Vec3<World>, target: Vec3<World>, up: Vec3<World>): Mat4<World, View> {
            val z = (eye - target).normalized()
            val x = (up cross z).normalized()
            val y = z cross x
            return fromRows(
                x.x, x.y, x.z, -(x dot eye),
                y.x, y.y, y.z, -(y dot eye),
                z.x, z.y, z.z, -(z dot eye),
                0.0, 0.0, 0.0, 1.0,
            )
        }

        /**
         * Right-handed perspective projection with WebGPU's [0, 1] depth range: `z = -near` maps to depth 0 and `z = -far` to 1.
         * [fovY] is the vertical field of view in radians.
         */
        fun perspective(fovY: Double, aspect: Double, near: Double, far: Double): Mat4<View, NDC> {
            val f = 1.0 / tan(fovY / 2)
            return fromRows(
                f / aspect, 0.0, 0.0, 0.0,
                0.0, f, 0.0, 0.0,
                0.0, 0.0, far / (near - far), near * far / (near - far),
                0.0, 0.0, -1.0, 0.0,
            )
        }
    }
}
