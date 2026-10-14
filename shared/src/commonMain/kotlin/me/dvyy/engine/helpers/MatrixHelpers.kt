package me.dvyy.engine.helpers

import korlibs.math.geom.Matrix3
import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector3F
import korlibs.math.geom.Vector4F
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.toHyperbolic

operator fun Matrix4.times(vector: Vector4F): Vector4F {
    return Vector4F(
        x = v00 * vector.x + v01 * vector.y + v02 * vector.z + v03 * vector.w,
        y = v10 * vector.x + v11 * vector.y + v12 * vector.z + v13 * vector.w,
        z = v20 * vector.x + v21 * vector.y + v22 * vector.z + v23 * vector.w,
        w = v30 * vector.x + v31 * vector.y + v32 * vector.z + v33 * vector.w
    )
}

operator fun Matrix3.times(vector: Vector3F): Vector3F {
    return Vector3F(
        x = v00 * vector.x + v01 * vector.y + v02 * vector.z,
        y = v10 * vector.x + v11 * vector.y + v12 * vector.z,
        z = v20 * vector.x + v21 * vector.y + v22 * vector.z,
    )
}
operator fun Matrix3.times(vector: HyperbolicPoint): HyperbolicPoint {
    return times(vector.toVector()).toHyperbolic() //TODO we should have a type safe lorentz matrix class since this might not actually preserve x^2+y^2-t^2=-1
}