package me.dvyy.hyperbolic.model.primitive

import korlibs.math.geom.Vector3F

sealed interface Primitive {
    data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : Primitive {
        /** Normals of the planes through each edge, oriented so the triangle's interior has positive Minkowski dot. */
        fun edgeNormals(): List<Vector3F> {
            //TODO write out how this ensures inwards facing normals
            val n0 = a crossM b
            val n1 = b crossM c
            val n2 = c crossM a
            // n0 is unit-normalised, so the sign matches det(a, b, c)
            val s = if (n0.dotM(c.toVector()) < 0f) -1f else 1f
            return listOf(n0 * s, n1 * s, n2 * s)
        }
    }

    //TODO pass normal and optional endpoints instead?
    data class Geodesic(val a: HyperbolicPoint, val b: HyperbolicPoint) : Primitive
    data class Circle(val center: HyperbolicPoint, val radius: Float) : Primitive

    object Background: Primitive
}
