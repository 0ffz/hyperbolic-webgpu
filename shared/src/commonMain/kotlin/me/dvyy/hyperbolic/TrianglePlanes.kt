package me.dvyy.hyperbolic

import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec3fStruct

sealed interface TrianglePlanes {
    companion object : Struct<TrianglePlanes> {
        override val byteSize = 48
    }
}

val Ref<TrianglePlanes>.n0 get() = Ref<Vec3fStruct>(offset + 0)
val Ref<TrianglePlanes>.n1 get() = Ref<Vec3fStruct>(offset + 16)
val Ref<TrianglePlanes>.n2 get() = Ref<Vec3fStruct>(offset + 32)
