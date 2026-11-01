package me.dvyy.hyperbolic.model.primitive

import korlibs.math.geom.Vector3F
import kotlin.math.abs
import kotlin.math.asinh

sealed interface Primitive {
    /** Returns the signed distance to this shape for a given [point]. Inside the shape is positive, outside is negative. */
    fun signedDistance(point: HyperbolicPoint): Float

    data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : Primitive {
        /** Normals of the planes through each edge, oriented so the triangle's interior has positive Minkowski dot. */
        fun edgeNormals(): List<Vector3F> {
            //TODO write out how this ensures inwards facing normals
            val n0 = a normalizedCrossM b
            val n1 = b normalizedCrossM c
            val n2 = c normalizedCrossM a
            // n0 is unit-normalised, so the sign matches det(a, b, c)
            val s = if (n0.dotM(c.toVector()) < 0f) -1f else 1f
            return listOf(n0 * s, n1 * s, n2 * s)
        }

        override fun signedDistance(point: HyperbolicPoint): Float =
            edgeNormals().minOf { distanceToLine(point, it) }
    }

    //TODO pass normal and optional endpoints instead?
    data class Geodesic(val a: HyperbolicPoint, val b: HyperbolicPoint) : Primitive {
        val normal = a normalizedCrossM b
        override fun signedDistance(point: HyperbolicPoint): Float = -abs(distanceToLine(point, normal))
    }
    data class Circle(val center: HyperbolicPoint, val radius: Float) : Primitive {
        override fun signedDistance(point: HyperbolicPoint): Float = radius - center.distanceTo(point)
    }

    object Background: Primitive {
        override fun signedDistance(point: HyperbolicPoint): Float {
            // always return some positive distance so we only ever select the background when no other shape is near the cursor
            // TODO tweak this value to feel right
            return 1f
        }
    }
}

/** Signed hyperbolic distance from [point] to the geodesic whose (Minkowski unit) plane normal is [normal]. */
fun distanceToLine(point: HyperbolicPoint, normal: Vector3F): Float =
    asinh(point.toVector().dotM(normal))
