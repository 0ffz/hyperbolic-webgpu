package me.dvyy.hyperbolic.render

import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.structs.x
import me.dvyy.engine.structs.y
import me.dvyy.engine.structs.z
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.memorysegment.MemorySegment

/** Writes a point on the hyperboloid as (x, y, t). */
context(_: MemorySegment)
operator fun Ref<Vec3fStruct>.invoke(point: HyperbolicPoint) {
    this.x = point.x.toFloat()
    this.y = point.y.toFloat()
    this.z = point.t.toFloat()
}
