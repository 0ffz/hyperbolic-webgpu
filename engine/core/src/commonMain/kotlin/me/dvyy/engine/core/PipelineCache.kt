package me.dvyy.engine.core

import io.ygdrasil.webgpu.*
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.Shader
import me.dvyy.engine.core.resources.ShaderDefinition

/**
 * Combines inputs from material, instance, and render pass to create the final GPURenderPipeline
 */
class PipelineCache(
    val device: GPUDevice,
    val resources: GPUResourceManager,
) {
    //TODO cache by path/name instead of code
    val cachedShaders = mutableMapOf<String, GPUShaderModule>()
    val cachedPipelines = mutableMapOf<PipelineKey, CachedPipeline>()
    fun getOrCreateShader(
        shader: ShaderDefinition,
    ): Shader {
        return Shader(cachedShaders.getOrPut(shader.code) {
            device.createShaderModule(ShaderModuleDescriptor(shader.code))
        }, shader.entry)
    }

    data class PipelineKey(
        val targets: List<ColorTargetState>,
        val material: MaterialInstance<*>,
    )

    context(frame: FrameGraphExecuteContext)
    fun getOrCreatePipeline(
        material: MaterialInstance<*>,
        geometry: Geometry,
        renderPass: RenderPassBuilder,
    ): CachedPipeline {
        val def = material.definition
        val vertShader = getOrCreateShader(def.vertexShader)
        val fragShader = getOrCreateShader(def.fragmentShader)
        val targets = renderPass.fragmentTargets.map { handle ->
            val resolved = resolve(handle.texture)
            ColorTargetState(
                resolved.format,
                blend = BlendState(
                    //TODO
                    color = BlendComponent(
                        GPUBlendOperation.Add,
                        GPUBlendFactor.SrcAlpha,
                        GPUBlendFactor.OneMinusSrcAlpha
                    ),
                    alpha = BlendComponent(
                        GPUBlendOperation.Add,
                        GPUBlendFactor.One,
                        GPUBlendFactor.OneMinusSrcAlpha
                    ),
                ),
                writeMask = setOf(GPUColorWrite.All), //TODO determine correctly
            )
        }
        val cached = cachedPipelines.getOrPut(PipelineKey(targets, material)) {
            println("Creating new pipeline for $targets!")
            //TODO create async
            val pipeline = device.createRenderPipeline(
                RenderPipelineDescriptor(
                    vertex = VertexState(
                        entryPoint = vertShader.entry,
                        module = vertShader.module,
                        //TODO just binding via storage for now, implement later
//                buffers = listOf()
                    ),
                    fragment = FragmentState(
                        entryPoint = fragShader.entry,
                        module = fragShader.module,
                        targets = targets
                    ),
                    primitive = material.definition.primitive,
                    depthStencil = DepthStencilState(
                        depthWriteEnabled = material.definition.depthWrite,
                        depthCompare = material.definition.depthCompare,
                        format = GPUTextureFormat.Depth24Plus
                    ),
//        TODO
//            multisample = MultisampleState(
//                count = 1u,
//                mask = 0xFFFFFFFu
//            )
                )
            )
            CachedPipeline(pipeline, material.binds.size).also { rebuildBindGroups(it, material) }
        }
        if (cached.epoch != resources.epoch) {
            cached.epoch = resources.epoch
            val stale = material.binds.indices.any { cached.versions[it] != resources.version(material.binds[it].second) }
            if (stale) {
                // Previous frame's commands may still reference these, close once this frame is released
                cached.bindGroups.forEach { frame.graph.perFrameResources += it.group }
                rebuildBindGroups(cached, material)
            }
        }
        return cached
    }

    private fun rebuildBindGroups(cached: CachedPipeline, material: MaterialInstance<*>) {
        material.binds.forEachIndexed { i, (_, handle) -> cached.versions[i] = resources.version(handle) }
        // TODO generate bind group layout from material
        cached.bindGroups = material.binds.groupBy { it.first.group }.map { (group, binds) ->
            val desc = BindGroupDescriptor(
                layout = cached.pipeline.getBindGroupLayout(group.toUInt()),
                entries = binds.map {
                    BindGroupEntry(
                        binding = it.first.binding.toUInt(),
                        resource = resources.resolve(it.second)
                    )
                }
            )
            BindGroupInfo(group, device.createBindGroup(desc))
        }
    }
}

/**
 * A pipeline along with bind groups for the material it was created for.
 * Bind groups hold resolved GPU objects, so they're rebuilt when a referenced handle's version changes.
 */
class CachedPipeline(val pipeline: GPURenderPipeline, bindCount: Int) {
    var bindGroups: List<BindGroupInfo> = emptyList()
        internal set
    internal var epoch = -1
    internal val versions = IntArray(bindCount)
}

data class BindGroupInfo(val index: Int, val group: GPUBindGroup)