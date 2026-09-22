package me.dvyy.hyperbolic

import io.ygdrasil.webgpu.GPUCullMode
import io.ygdrasil.webgpu.GPUPrimitiveTopology
import io.ygdrasil.webgpu.PrimitiveState
import me.dvyy.engine.core.MaterialDefinition
import me.dvyy.engine.core.resources.ShaderDefinition
import me.dvyy.engine.structs.Mat4x4fStruct
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec2fStruct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setByte
import me.dvyy.memorysegment.setInt
import me.dvyy.memorysegment.slice
import kotlin.jvm.JvmInline

object HyperbolicMaterial : MaterialDefinition(
    vertexShader = ShaderDefinition(Shader.vertexCode, Shader.vertexEntryPoint),
    fragmentShader = ShaderDefinition(Shader.fragmentCode, Shader.fragmentEntryPoint),
    primitive = PrimitiveState(
        topology = GPUPrimitiveTopology.TriangleStrip,
        cullMode = GPUCullMode.None
    )
) {
    val camera = uniform(0, 0, CameraUniforms)
    val uniforms = uniform(0, 1, HyperbolicUniforms)
    val vertices = storage(1, 1, TriangleVertex)
    val planes = storage(2, 1, TrianglePlanes)
}
@JvmInline
value class HyperbolicUniforms(override val segment: MemorySegment) : SegmentWrapper {
    var projection get() = segment.getInt(0)
        set(value) = segment.setInt(0, value)
    companion object: Struct<HyperbolicUniforms> {
        override val members = listOf(Vec2fStruct.Companion)
        override val byteSize = 16uL // uniform buffer alignment
        override fun wrap(segment: MemorySegment): HyperbolicUniforms = HyperbolicUniforms(segment)
    }
}