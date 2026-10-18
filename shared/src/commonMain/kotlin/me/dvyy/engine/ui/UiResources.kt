package me.dvyy.engine.ui

import io.ygdrasil.webgpu.GPUFilterMode
import io.ygdrasil.webgpu.SamplerDescriptor
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.resources.load
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.generated.shaders.UiQuad
import me.dvyy.shared.generated.resources.Res

class UiResources(
    val gpu: GPUResourceManager,
    override val resources: ResourceOwner,
) : ResourceScope {
    private val json = Json { ignoreUnknownKeys = true }
    val fonts = load {
        val data = Res.readBytes("files/atlas.json")
        Fonts(json.decodeFromString(MSDFAtlas.serializer(), data.decodeToString()))
    }
    var quadCount = 0
    val texture = gpu.texture("files/atlas.png")
    val sampler = gpu.sampler(SamplerDescriptor(minFilter = GPUFilterMode.Linear, magFilter = GPUFilterMode.Linear))

    val primitiveQuadData = gpu.storageBuffer(UiQuad, 1024)
}