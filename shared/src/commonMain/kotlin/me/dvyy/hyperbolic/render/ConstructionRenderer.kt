package me.dvyy.hyperbolic.render

import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.instance
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.set
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.hyperbolic.render.structs.CameraUniforms
import me.dvyy.hyperbolic.render.structs.HypQuad

class ConstructionRenderer(
    private val cameraUniforms: UniformBuffer<CameraUniforms>,
    private val gpuResources: GPUResourceManager,
    override val resources: ResourceOwner,
) : ResourceScope {
    val hyperbolicQuads = gpuResources.storageBuffer(HypQuad, 128)
    val triangleNormals = gpuResources.storageBuffer(Vec3fStruct, 128)
    val hypUniforms = gpuResources.uniformBuffer(HyperbolicUniforms)

    // expects a single color target output
    val hypMaterial = HyperbolicMaterial.instance {
        camera set cameraUniforms
        uniforms set hypUniforms
        vertices set hyperbolicQuads
        planes set triangleNormals
    }
}