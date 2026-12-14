package me.dvyy.engine.core.resources

import io.ygdrasil.webgpu.GPUTexture
import io.ygdrasil.webgpu.GPUTextureFormat
import io.ygdrasil.webgpu.GPUTextureView

/**
 * A texture and the view passes render into. [format] is the *view's* format, which pipelines must target, and can
 * differ from [GPUTexture.format] (e.g. an `-srgb` view of the browser's non-sRGB swapchain, see [srgbVariant]).
 */
data class ResolvedTexture(
    val texture: GPUTexture,
    val view: GPUTextureView,
    val format: GPUTextureFormat = texture.format,
)

/**
 * The sRGB-encoded counterpart of an 8-bit color format, or the format itself if it has none (or already is sRGB).
 *
 * Writing to an `-srgb` view makes the hardware encode our linear shader output to sRGB (and decode it again when
 * blending), so shaders and blending work in linear space.
 */
fun GPUTextureFormat.srgbVariant(): GPUTextureFormat = when (this) {
    GPUTextureFormat.BGRA8Unorm -> GPUTextureFormat.BGRA8UnormSrgb
    GPUTextureFormat.RGBA8Unorm -> GPUTextureFormat.RGBA8UnormSrgb
    else -> this
}
