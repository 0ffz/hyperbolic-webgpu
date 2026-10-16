package me.dvyy.hyperbolic.model.primitive

import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.structs.invoke

sealed interface Primitive {
    val normalCount: Int
    fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>)

    data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : Primitive {
        override val normalCount: Int = 3
        override fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>) {
            storage.edit {
                //TODO write out how this ensures inwards facing normals
                val p0 = a
                val p1 = b
                val p2 = c
                val n0 = p0 crossM p1
                val n1 = p1 crossM p2
                val n2 = p2 crossM p0
                // n0 is unit-normalised, so the sign matches det(p0, p1, p2)
                val s = if (n0.dotM(p2.toVector()) < 0f) -1f else 1f
                it[index + 0](n0 * s)
                it[index + 1](n1 * s)
                it[index + 2](n2 * s)
            }
        }
    }

    //TODO pass normal and optional endpoints instead?
    data class Geodesic(val a: HyperbolicPoint, val b: HyperbolicPoint): Primitive {
        override val normalCount: Int = 1
        override fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>) {
            storage.edit {
                it[index](a crossM b)
            }
        }
    }
}