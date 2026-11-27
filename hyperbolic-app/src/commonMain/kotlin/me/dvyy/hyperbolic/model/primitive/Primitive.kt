package me.dvyy.hyperbolic.model.primitive

import me.dvyy.hyperbolic.model.geometry.Lorentz
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.engine.math.Vec3
import me.dvyy.hyperbolic.model.geometry.dotL
import kotlin.math.abs
import kotlin.math.asinh

sealed interface Primitive {
    /** Returns the signed distance to this shape for a given [point]. Inside the shape is positive, outside is negative. */
    fun signedDistance(point: HyperbolicPoint): Double

    data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : Primitive {
        /** Normals of the planes through each edge, oriented so the triangle's interior has positive Lorentzian inner product. */
        fun edgeNormals(): List<Vec3<Lorentz>> {
            //TODO write out how this ensures inwards facing normals
            val n0 = a geodesicNormal b
            val n1 = b geodesicNormal c
            val n2 = c geodesicNormal a
            // n0 is unit-normalised, so the sign matches det(a, b, c)
            val s = if (n0 dotL c.toVector() < 0) -1.0 else 1.0
            return listOf(n0 * s, n1 * s, n2 * s)
        }

        override fun signedDistance(point: HyperbolicPoint): Double =
            edgeNormals().minOf { distanceToLine(point, it) }
    }

    //TODO pass normal and optional endpoints instead?
    data class Geodesic(val a: HyperbolicPoint, val b: HyperbolicPoint) : Primitive {
        val normal = a geodesicNormal b
        override fun signedDistance(point: HyperbolicPoint): Double = -abs(distanceToLine(point, normal))
    }
    data class Circle(val center: HyperbolicPoint, val radius: Double) : Primitive {
        override fun signedDistance(point: HyperbolicPoint): Double = radius - center.distanceTo(point)
    }

    object Background: Primitive {
        override fun signedDistance(point: HyperbolicPoint): Double {
            // always return some positive distance so we only ever select the background when no other shape is near the cursor
            // TODO tweak this value to feel right
            return 1.0
        }
    }

    data class Isomorphism(val matrix: LorentzMatrix): Primitive {
        override fun signedDistance(point: HyperbolicPoint): Double {
            return 1.0
        }
    }
}

//TODO consider wrapping normal as Geodesic or something like it since it needs to be space-like for this to make sense
/** Signed hyperbolic distance from [point] to the geodesic whose (Lorentzian unit, space-like) plane normal is [normal]. */
fun distanceToLine(point: HyperbolicPoint, normal: Vec3<Lorentz>): Double =
    asinh(point.toVector().dotL(normal))

inline fun isometry(shape: Primitive, definition: (HyperbolicPoint) -> HyperbolicPoint): Primitive = when(shape) {
    is HyperbolicPoint -> definition(shape)
    is Primitive.Circle -> Primitive.Circle(definition(shape.center), shape.radius)
    is Primitive.Triangle -> Primitive.Triangle(definition(shape.a), definition(shape.b), definition(shape.c))
    is Primitive.Geodesic -> Primitive.Geodesic(definition(shape.a), definition(shape.b))
    else -> error("Unsupported shape")
}