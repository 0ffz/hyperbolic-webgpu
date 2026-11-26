package me.dvyy.engine.core

import io.ygdrasil.webgpu.*
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResolvedTexture
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.srgbVariant
import me.dvyy.engine.core.resources.unaryPlus
import me.dvyy.engine.helpers.encodeCommand
import me.dvyy.engine.helpers.renderPass
import kotlin.jvm.JvmInline

@JvmInline
value class TransientTextureHandle(val id: Long)

class FrameGraphExecuteContext(
    val graph: FrameGraph,
) {
    val bindGroups = mutableMapOf<Int, GPUBindGroup>()
}

context(exec: FrameGraphExecuteContext)
fun resolve(transient: TransientTextureHandle): ResolvedTexture {
    return if (transient == exec.graph.swapchainTarget) exec.graph.resolvedSwapchain!!
    else exec.graph.resolvedDepth!!
}

context(exec: FrameGraphExecuteContext, render: RenderStage, pass: RenderPassBuilder)
fun GPURenderPassEncoder.draw(material: MaterialInstance<*>, geom: Geometry) {
    val cached = exec.graph.pipelineCache.getOrCreatePipeline(material, geom, pass)
    setPipeline(cached.pipeline)
    // Update bind groups as needed
    cached.bindGroups.forEach { bind ->
        if (exec.bindGroups[bind.index] != bind.group) {
            setBindGroup(bind.index.toUInt(), bind.group)
            exec.bindGroups[bind.index] = bind.group
        }
    }
    when (geom) {
        is Geometry.FromBuffers -> {
            draw(geom.vertices.toUInt(), instanceCount = geom.instances.toUInt())
        }
    }
}

/**
 * Orders GPU passes in a way that minimizes layout transitions and potentially reuses resources.
 */
class FrameGraph(
    val wgpuContext: WGPUContext,
    val resources: GPUResourceManager,
    val pipelineCache: PipelineCache,
) {
    private var renderPasses = listOf<RenderPassBuilder>() //TODO don't allocate new objects each frame
    private val renderPassBlocks = mutableListOf<RenderPassBuilder.() -> Unit>()

    // === Resource declarations ===
    val swapchainTarget: TransientTextureHandle = TransientTextureHandle(0)
    val depthTarget: TransientTextureHandle = TransientTextureHandle(1)
    var resolvedSwapchain: ResolvedTexture? = null
    var resolvedDepth: ResolvedTexture? = null
    var prevWindowSize = Extent3D(0u)
    // === Frame graph logic ===

    /**
     * Add a render pass managed by this scene. Each pass is split into a declaration phase which is called on any graph recompilation,
     * the declaration can declare an `execute` block which is called when the graph has been evaluated and a frame is actually rendered.
     */
    fun renderPass(name: String, block: RenderPassBuilder.() -> Unit): RenderPassHandle {
        renderPassBlocks += block
        return RenderPassHandle(-1) //TODO actual handles
    }

    fun removePass(handle: RenderPassHandle) {
        TODO("Not implemented yet")
    }

    /**
     * Turn declared passes into actual objects, this is called each frame specifically to allow a pass to programmatically decide
     * which resources it needs.
     */
    fun setup() {
        renderPasses = renderPassBlocks.map { RenderPassBuilder().apply(it) }
    }

    val transientToPhysicalResourceMap = mutableMapOf<String, String>()

    /**
     * In the future will cull unused passes and optimize transitions, for now this just handles allocating the necessary physical resources for the render pass
     * and associating virtual resources to them.
     */
    context(render: RenderStage)
    fun compile() {
        // gather external resources
        val swapchainImage = wgpuContext.renderingContext.getCurrentTexture()
        val windowSize = Extent3D(swapchainImage.width, swapchainImage.height) // todo info about texture format too
        // we must now pass this information along to any dependant resources and recreate them

        // Associate each transient (virtual) resource with a physical one.
        // Note: If two passes use the same virtual resource, we currently assume this implies potential reads or writes to it.
        //       Thus, this defines our lifetime, i.e. a virtual resource *always* references a single physical resource in a frame,
        //       but a physical resource may be referenced by multiple virtual resources if the graph figures out aliasing is possible.
        // Render through an sRGB view so linear shader output gets encoded for display (see Engine.configureSurface)
        val swapchainFormat = swapchainImage.format.srgbVariant()
        resolvedSwapchain = swapchainImage.let { ResolvedTexture(it, it.createView(TextureViewDescriptor(format = swapchainFormat)), swapchainFormat) }
        if (prevWindowSize != windowSize) {
            resolvedDepth?.view?.close()
            resolvedDepth?.texture?.close()
            resolvedDepth = wgpuContext.device.createTexture(
                TextureDescriptor(
                    Extent3D(windowSize.width, windowSize.height), format = GPUTextureFormat.Depth24Plus,
                    usage = setOf(GPUTextureUsage.RenderAttachment)
                )
            ).let { ResolvedTexture(it, it.createView()) }
            prevWindowSize = windowSize
        }
//        for(pass in renderPasses) {
//            pass.depthTarget
//            for(target in pass.fragmentTargets) {
//                target.texture // our virtual resource
//            }
//        }
    }

    val perFrameResources = ResourceOwner()

    /**
     * Runs passes in their compiled order, at this point resource handles can be mapped by the frame graph to actual GPU resources
     */
    context(render: RenderStage)
    fun execute() = context(perFrameResources, FrameGraphExecuteContext(this)) {
        perFrameResources.release()
        val commandBuffer = +wgpuContext.device.encodeCommand {
            renderPasses.forEach { pass ->
                //TODO resolve exact views
                val colorAttachments = pass.fragmentTargets.map {
                    RenderPassColorAttachment(
                        resolve(it.texture).view,
                        //TODO read from render pass
                        loadOp = it.loadOp.gpuLoadOp,
                        clearValue = (pass.fragmentTargets.firstOrNull()?.loadOp as? LoadOp.Clear)?.clearValue as? Color ?: Color(0.35, 0.35, 0.35, 1.0),
                        storeOp = GPUStoreOp.Store,
                    )
                }
                val depthAttachment = pass.depthTarget?.let {
                    RenderPassDepthStencilAttachment(
                        resolve(it.texture).view,
                        depthClearValue = 1.0f,
                        depthLoadOp = it.loadOp.gpuLoadOp,
                        depthStoreOp = GPUStoreOp.Store
                    )
                }
                val renderPassDescriptor = RenderPassDescriptor(
                    colorAttachments = colorAttachments,
                    depthStencilAttachment = depthAttachment,
                )
                //TODO group together similar descriptors
                renderPass(renderPassDescriptor) {
                    pass.execute.invoke(render, contextOf<FrameGraphExecuteContext>(), this)
                }
            }
        }
        wgpuContext.device.queue.submit(listOf(commandBuffer))
    }

    /**
     * Releases per-frame external resources. Must be called *after* the surface is presented: the swapchain texture is only
     * ours between `getCurrentTexture()` and `present()`, and must not outlive a surface reconfigure (e.g. on resize).
     */
    fun endFrame() {
        resolvedSwapchain?.view?.close()
        resolvedSwapchain?.texture?.close()
        resolvedSwapchain = null
    }

}
