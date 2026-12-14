package me.dvyy.engine.core.resources

import io.ygdrasil.webgpu.GPUBufferUsageFlags
import io.ygdrasil.webgpu.GPUTextureFormat
import korlibs.math.geom.SizeI

interface ResourceKey {
    data class Texture(
        val size: SizeI,
        val format: GPUTextureFormat,
    )

    data class Buffer(val size: Int, val usage: GPUBufferUsageFlags)
}