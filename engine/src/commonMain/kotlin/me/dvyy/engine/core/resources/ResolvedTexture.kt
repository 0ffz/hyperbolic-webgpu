package me.dvyy.engine.core.resources

import io.ygdrasil.webgpu.GPUTexture
import io.ygdrasil.webgpu.GPUTextureView

data class ResolvedTexture(
    val texture: GPUTexture,
    val view: GPUTextureView,
) {
    val format get() = texture.format
}