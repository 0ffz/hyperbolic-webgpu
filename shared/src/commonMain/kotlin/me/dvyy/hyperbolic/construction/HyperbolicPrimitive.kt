package me.dvyy.hyperbolic.construction

import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.structs.invoke
import me.dvyy.hyperbolic.HyperbolicPoint

sealed interface HyperbolicPrimitive {
    val normalCount: Int
    fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>)
    data class Point(val point: HyperbolicPoint) : HyperbolicPrimitive {
        override val normalCount: Int = 1
        override fun applyNormals(index: Int, storage: StorageBuffer<Vec3fStruct>) {
            storage.edit(index) { this(point) }
        }
    }

    data class Triangle(val a: HyperbolicPoint, val b: HyperbolicPoint, val c: HyperbolicPoint) : HyperbolicPrimitive {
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