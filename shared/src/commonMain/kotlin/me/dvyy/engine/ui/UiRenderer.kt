package me.dvyy.engine.ui

import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.*
import me.dvyy.generated.shaders.Camera

class UiRenderer(
    private val cameraUniforms: UniformBuffer<Camera>,
    val buffers: UiResources,
) {
    val material = UiMaterial.instance {
        camera set cameraUniforms
        quads set buffers.primitiveQuadData
        texture set buffers.texture
        sampler set buffers.sampler
    }

    context(scene: Scene)
    fun setupUiRenderPass() {
        val depthTarget = scene.graph.depthTarget
        val colorTarget = scene.graph.swapchainTarget

        scene.graph.renderPass("UI Primitives") {
            write(colorTarget, LoadOp.Load) // overlay on existing
            writeDepth(depthTarget)
            uses(material)
            execute { cmd ->
                buffers.primitiveQuadData.upload()
                val uiPrimitiveGeometry = Geometry.FromBuffers(6, instances = buffers.primitiveQuadData.size)
                cmd.draw(material, uiPrimitiveGeometry)
            }
        }
    }
}