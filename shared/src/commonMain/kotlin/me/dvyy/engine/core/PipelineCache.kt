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
    val cachedPipelines = mutableMapOf<PipelineKey, Pair<GPURenderPipeline, List<BindGroupInfo>>>()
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
    ): Pair<GPURenderPipeline, List<BindGroupInfo>> {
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
        //TODO this needs to be updated when underlying resources update
        return cachedPipelines.getOrPut(PipelineKey(targets, material)) {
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
            // TODO generate bind group layout from material
            val bindGroups = material.binds.groupBy { it.first.group }.map { (group, binds) ->
                val desc = BindGroupDescriptor(
                    layout = pipeline.getBindGroupLayout(group.toUInt()),
                    entries = binds.map {
                        BindGroupEntry(
                            binding = it.first.binding.toUInt(),
                            //TODO resolve other types (eg. sampler)
                            resource = resources.resolve(it.second)
                        )
                    }
                )
                BindGroupInfo(group, device.createBindGroup(desc))
            }
            pipeline to bindGroups
        }
    }
}

data class BindGroupInfo(val index: Int, val group: GPUBindGroup)