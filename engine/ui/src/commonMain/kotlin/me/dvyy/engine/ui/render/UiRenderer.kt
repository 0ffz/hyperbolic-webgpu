package me.dvyy.engine.ui.render

import me.dvyy.engine.core.*
import me.dvyy.engine.ui.shaders.viewport
import me.dvyy.slang.structs.invoke

class UiRenderer(
    val buffers: UiResources,
) {
    val material = UiMaterial.instance {
        uniforms set buffers.uniforms
        quads set buffers.drawData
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
                val windowSize = scene.engine.windowSize
                buffers.uniforms.edit {
                    viewport(windowSize.width.toFloat(), windowSize.height.toFloat())
                }
                context(scene.graph.resources) {
                    buffers.uniforms.upload()
                    buffers.drawData.upload()
                }
                val uiPrimitiveGeometry = Geometry.FromBuffers(6, instances = buffers.drawData.size)
                cmd.draw(material, uiPrimitiveGeometry)
            }
        }
    }
}
