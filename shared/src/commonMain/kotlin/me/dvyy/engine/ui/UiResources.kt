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
    val text = "Test text".map { char -> atlas.glyphs.first { it.unicode == char.code } }
    val texture = gpu.texture("files/font-gidole-regular.png")
    val sampler = gpu.sampler(SamplerDescriptor(minFilter = GPUFilterMode.Linear, magFilter = GPUFilterMode.Linear))
    val quadData = gpu.storageBuffer(UiQuad, text.size).also {
        var xOffset = 0f
        val fontSize = 50
        text.forEachIndexed { index, glyph ->
            it[index] {
                rect {
                    //TODO correctly skip adding triangles for whitespace but advance
                    val glyph = glyph.planeBounds ?: return@rect
                    x = xOffset * fontSize; y = 100f - glyph.top.toFloat() * fontSize; z = glyph.width.toFloat() * fontSize; w = glyph.height.toFloat() * fontSize;
                }
                color { x = 1f; y = 1f; z = 1f; w = 1f }
                atlasBounds {
                    val glyph = glyph.atlasBounds ?: return@atlasBounds
                    val width = atlas.atlas.width.toFloat()
                    val height = atlas.atlas.height.toFloat()
                    x = glyph.left.toFloat() / width
                    y = 1f - glyph.top.toFloat() / height
                    z = glyph.width.toFloat() / width
                    w = glyph.height.toFloat() / height
                }
            }
            xOffset += glyph.advance.toFloat()
        }
    }
}