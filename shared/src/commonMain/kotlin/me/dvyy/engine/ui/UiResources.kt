package me.dvyy.engine.ui

import io.ygdrasil.webgpu.GPUFilterMode
import io.ygdrasil.webgpu.SamplerDescriptor
import korlibs.io.async.runBlockingNoJs
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.core.resources.ResourceOwner
import me.dvyy.engine.core.resources.ResourceScope
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.memorysegment.invoke
import me.dvyy.shared.generated.resources.Res

class UiResources(override val resources: ResourceOwner, val gpu: GPUResourceManager): ResourceScope {
    private val json = Json { ignoreUnknownKeys = true }
    val atlas = runBlockingNoJs {
        val data = Res.readBytes("files/font-gidole-regular.json")
        json.decodeFromString(MSDFAtlas.serializer(), data.decodeToString())
    }
    var quadCount = 0
    val texture = gpu.texture("files/font-gidole-regular.png")
    val sampler = gpu.sampler(SamplerDescriptor(minFilter = GPUFilterMode.Linear, magFilter = GPUFilterMode.Linear))

    val primitiveQuadData =  gpu.storageBuffer(UiQuad, 100)
}