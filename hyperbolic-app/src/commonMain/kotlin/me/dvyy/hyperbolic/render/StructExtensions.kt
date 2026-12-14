package me.dvyy.hyperbolic.render

import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.slang.structs.*

/** Writes a point on the hyperboloid as (x, y, t). */
context(_: MemorySegment)
operator fun Ref<Vec3fStruct>.invoke(point: HyperbolicPoint) {
    this.x = point.x.toFloat()
    this.y = point.y.toFloat()
    this.z = point.t.toFloat()
}
