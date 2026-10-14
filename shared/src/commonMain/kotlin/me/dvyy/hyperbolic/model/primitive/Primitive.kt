package me.dvyy.hyperbolic.model.primitive

import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.structs.invoke

sealed interface Primitive {
    val normalCount: Int
    fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>)

//    data class Variable(val value: Double) : Primitive {
//        override val normalCount: Int = 0
//        override fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>) {}
//    }

    data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : Primitive {
        override val normalCount: Int = 3
        override fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>) {
            storage.edit {
                it[index](a)
                it[index + 1](b)
                it[index + 2](c)
            }
        }
    }
}