package me.dvyy.engine.structs

import korlibs.math.geom.Vector3F
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getFloat
import me.dvyy.memorysegment.setFloat

object Vec3fStruct : Struct<Vec3fStruct> {
    override val byteSize = 12
    override val alignment = 16
}

context(m: MemorySegment)
var Ref<Vec3fStruct>.x: Float
    get() = m.getFloat(offset + 0)
    set(value) = m.setFloat(offset + 0, value)

context(m: MemorySegment)
var Ref<Vec3fStruct>.y: Float
    get() = m.getFloat(offset + 4)
    set(value) = m.setFloat(offset + 4, value)

context(m: MemorySegment)
var Ref<Vec3fStruct>.z: Float
    get() = m.getFloat(offset + 8)
    set(value) = m.setFloat(offset + 8, value)

context(_: MemorySegment)
operator fun Ref<Vec3fStruct>.invoke(x: Float, y: Float, z: Float) {
    this.x = x
    this.y = y
    this.z = z
}
context(_: MemorySegment)
operator fun Ref<Vec3fStruct>.invoke(point: HyperbolicPoint) {
    this.x = point.x
    this.y = point.y
    this.z = point.t
}
context(_: MemorySegment)
operator fun Ref<Vec3fStruct>.invoke(point: Vector3F) {
    this.x = point.x
    this.y = point.y
    this.z = point.z
}



context(_: MemorySegment)
operator fun Ref<Vec3fStruct>.invoke(x: Double, y: Double, z: Double) {
    this.x = x.toFloat()
    this.y = y.toFloat()
    this.z = z.toFloat()
}
