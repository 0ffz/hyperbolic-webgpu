package me.dvyy.engine.ui

import io.ygdrasil.webgpu.GPUFilterMode
import io.ygdrasil.webgpu.SamplerDescriptor
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.resources.load
import me.dvyy.engine.ui.layout.LayoutStruct
import me.dvyy.engine.ui.text.MSDFAtlas
import me.dvyy.generated.shaders.UiQuad

class UiResources(
    val gpu: GPUResourceManager,
    override val resources: ResourceOwner,
) : ResourceScope {
    private val json = Json { ignoreUnknownKeys = true }
    val fonts = load {
        val data = readResource("ui/atlas.json")
        Fonts(json.decodeFromString(MSDFAtlas.serializer(), data.decodeToString()))
    }
    val texture = gpu.texture("ui/atlas.png", ::readResource)
    val sampler = gpu.sampler(SamplerDescriptor(minFilter = GPUFilterMode.Linear, magFilter = GPUFilterMode.Linear))

    val drawData = gpu.storageBuffer(UiQuad, 16384)
    val layoutData = gpu.storageBuffer(LayoutStruct, 16384)
}