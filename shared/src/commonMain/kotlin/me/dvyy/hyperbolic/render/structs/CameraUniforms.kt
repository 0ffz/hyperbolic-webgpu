package me.dvyy.hyperbolic.render.structs

import me.dvyy.engine.structs.Mat4x4fStruct
import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec2fStruct

object CameraUniforms : Struct<CameraUniforms> {
    override val byteSize = 64 + 16 // uniform buffer alignment
}

val Ref<CameraUniforms>.matrix get() = Ref<Mat4x4fStruct>(offset + 0)
val Ref<CameraUniforms>.viewport get() = Ref<Vec2fStruct>(offset + 64)
