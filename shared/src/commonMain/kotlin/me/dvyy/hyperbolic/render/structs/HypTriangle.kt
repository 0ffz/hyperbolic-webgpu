package me.dvyy.hyperbolic.render.structs

import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec3fStruct

/** Edge plane normals of a triangle, tightly packed for reading from a `ByteAddressBuffer`. */
object HypTriangle : Struct<HypTriangle> {
    override val byteSize = 36
    override val alignment = 4
}

val Ref<HypTriangle>.n0 get() = Ref<Vec3fStruct>(offset + 0)
val Ref<HypTriangle>.n1 get() = Ref<Vec3fStruct>(offset + 12)
val Ref<HypTriangle>.n2 get() = Ref<Vec3fStruct>(offset + 24)
