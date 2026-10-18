package me.dvyy.engine.ui

import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.instance
import me.dvyy.engine.core.set
import me.dvyy.generated.shaders.Camera

class UiRenderer(
    private val cameraUniforms: UniformBuffer<Camera>,
    val buffers: UiResources
) {
    val material = UiMaterial.instance {
        camera set cameraUniforms
        quads set buffers.primitiveQuadData
        texture set buffers.texture
        sampler set buffers.sampler
    }
}