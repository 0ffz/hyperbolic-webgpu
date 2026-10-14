package me.dvyy.hyperbolic.render

import Shader
import io.ygdrasil.webgpu.GPUCompareFunction
import io.ygdrasil.webgpu.GPUCullMode
import io.ygdrasil.webgpu.GPUPrimitiveTopology
import io.ygdrasil.webgpu.PrimitiveState
import me.dvyy.engine.core.MaterialDefinition
import me.dvyy.engine.core.resources.ShaderDefinition
import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.hyperbolic.render.structs.CameraUniforms
import me.dvyy.hyperbolic.render.structs.HypQuad
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setInt

object HyperbolicMaterial : MaterialDefinition(
    vertexShader = ShaderDefinition(Shader.vertexCode, Shader.vertexEntryPoint),
    fragmentShader = ShaderDefinition(Shader.fragmentCode, Shader.fragmentEntryPoint),
    primitive = PrimitiveState(
        topology = GPUPrimitiveTopology.TriangleList,
        cullMode = GPUCullMode.None
    ),
    depthWrite = true,
    depthCompare = GPUCompareFunction.Always,
) {
    val camera = uniform(0, 0, CameraUniforms)
    val uniforms = uniform(0, 1, HyperbolicUniforms)
    val vertices = storage(1, 1, HypQuad)
    val planes = storage(2, 1, Vec3fStruct)
}

object HyperbolicUniforms : Struct<HyperbolicUniforms> {
    override val byteSize = 16 // uniform buffer alignment
}

context(m: MemorySegment)
var Ref<HyperbolicUniforms>.projection
    get() = m.getInt(offset + 0)
    set(value) = m.setInt(offset + 0, value)
