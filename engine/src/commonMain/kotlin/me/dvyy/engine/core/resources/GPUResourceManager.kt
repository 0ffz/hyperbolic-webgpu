package me.dvyy.engine.core.resources

import androidx.collection.MutableIntList
import asArrayBuffer
import io.ygdrasil.webgpu.*
import korlibs.image.format.PNG
import korlibs.io.lang.portableSimpleName
import korlibs.math.geom.SizeI
import kotlinx.coroutines.withContext
import me.dvyy.engine.buffers.ByteAddressBuffer
import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.AppDispatchers
import me.dvyy.engine.helpers.createAndWriteBuffer
import me.dvyy.engine.structs.Struct
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.asMemorySegment
import me.dvyy.memorysegment.memorySegmentOf
import me.dvyy.memorysegment.wrap
import kotlin.jvm.JvmInline

sealed interface Size {
    data class Relative(val widthPercent: Float = 1f, val heightPercent: Float = 1f) : Size
    data class Fixed(val width: Int, val height: Int) : Size
}

interface ResourceKey {
    data class Texture(
        val size: SizeI,
        val format: GPUTextureFormat,
    )

    data class Buffer(val size: Int, val usage: GPUBufferUsageFlags)
}

interface Recipes {
    data class Texture(
        val size: Size,
    )
}

/**
 * Helper class most GPU-related things are allocated by, ensures a resource is always
 * assigned to a [ResourceScope] when created.
 *
 * All resources here are **physical**, i.e. they map to real GPU objects and do real allocations.
 * Transient resources (ex. swapchain image) are declared in and managed by the [me.dvyy.engine.core.FrameGraph].
 */
class GPUResourceManager(
    private val device: GPUDevice,
) {
    //    val physicalBuffers = ResourcePool<ResourceKey.Buffer, GPUBuffer>(4096)
    val buffers = mutableListOf<GPUBuffer>() // TODO resource reuse
    val textures = mutableListOf<GPUTextureView>() // TODO resource reuse
    val samplers = mutableListOf<GPUSampler>() // TODO resource reuse

    // Bumped whenever a slot's contents are swapped, so caches holding resolved objects (ex. bind groups) can rebuild.
    // Only textures are replaceable for now, other handles always report version 0.
    private val textureVersions = MutableIntList()

    /** Incremented on any [replace], lets caches skip per-handle checks when nothing changed. */
    var epoch = 0
        private set

    fun version(handle: Handle): Int = when (handle) {
        is TextureHandle -> textureVersions[handle.id.toInt()]
        is BufferHandle, is SamplerHandle -> 0
    }

    /** Points [handle] at [view]. The previous view is not closed, its owner is responsible for it. */
    fun replace(handle: TextureHandle, view: GPUTextureView) {
        val index = handle.id.toInt()
        textures[index] = view
        textureVersions[index]++
        epoch++
    }

    private val loadingTexture = device.createTexture(TextureDescriptor(Extent3D(16u, 16u), GPUTextureFormat.RGBA8Unorm, setOf(GPUTextureUsage.TextureBinding, GPUTextureUsage.CopyDst)))
    private val loadingTextureView = loadingTexture.createView() //TODO auto close
//    context(resources: ResourceScope)
//    fun texture(descriptor: TextureDescriptor): TextureHandle {
//        device.createTexture(descriptor)
//    }

    context(resources: ResourceScope)
    /** Loads a PNG asynchronously, using [readBytes] to fetch it (e.g. a compose resource's `Res::readBytes`) so the engine stays independent of any resource bundle. */
    fun texture(path: String, readBytes: suspend (String) -> ByteArray): TextureHandle {
        textures.add(loadingTextureView)
        textureVersions.add(0)
        val handle = TextureHandle(textures.lastIndex.toLong())
        load {
            // Decode off the engine loop
            val pngData = PNG.read(readBytes(path))
            val pngMemory = pngData.toBMP32().ints.asMemorySegment()
            val width = pngData.width.toUInt()
            val height = pngData.height.toUInt()
            withContext(AppDispatchers.Sync) {
                val texture = +device.createTexture(TextureDescriptor(size = Extent3D(width, height), format = GPUTextureFormat.RGBA8Unorm, usage = setOf(GPUTextureUsage.TextureBinding, GPUTextureUsage.CopyDst)))
                device.queue.writeTexture(
                    TexelCopyTextureInfo(texture),
                    pngMemory.asArrayBuffer(),
                    TexelCopyBufferLayout(bytesPerRow = width * 4u, rowsPerImage = height),
                    Extent3D(width, height)
                )
                replace(handle, +texture.createView())
            }
            println("Loaded texture with $width and $height!")
        }
        return handle
    }

    context(resources: ResourceScope)
    fun sampler(descriptor: SamplerDescriptor): SamplerHandle {
        samplers += +device.createSampler(descriptor)
        return SamplerHandle(samplers.lastIndex.toLong())
    }

    // Persistent - lifetime tied to caller
    context(resources: ResourceScope)
    private fun buffer(
        label: String,
        usage: GPUBufferUsageFlags,
        initialData: SegmentWrapper,
    ): BufferHandle {
        val buffer = +device.createAndWriteBuffer(label, usage, initialData)
        buffers.add(buffer)
        return BufferHandle(buffers.lastIndex.toLong())
    }

    context(resources: ResourceScope)
    fun <T> storageBuffer(struct: Struct<T>, count: Int): StorageBuffer<T> {
        val data = memorySegmentOf(count * struct.stride)
        val gpuBuffer = buffer(struct::class.portableSimpleName, setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst), data.wrap()) //TODO specify read/write status
        return StorageBuffer(struct, data, resolve(gpuBuffer), gpuBuffer) //TODO don't resolve here
    }

    context(resources: ResourceScope)
    fun byteAddressBuffer(byteSize: Int): ByteAddressBuffer {
        require(byteSize % 4 == 0) { "ByteAddressBuffer size must be a multiple of 4, was $byteSize" }
        val data = memorySegmentOf(byteSize)
        val gpuBuffer = buffer("ByteAddressBuffer", setOf(GPUBufferUsage.Storage, GPUBufferUsage.CopyDst), data.wrap())
        return ByteAddressBuffer(data, resolve(gpuBuffer), gpuBuffer)
    }

    context(resources: ResourceScope)
    fun <T> uniformBuffer(struct: Struct<T>): UniformBuffer<T> {
        val data = memorySegmentOf(struct.byteSize)
        val gpuBuffer = buffer(struct::class.portableSimpleName, setOf(GPUBufferUsage.Uniform, GPUBufferUsage.CopyDst), data.wrap())
        return UniformBuffer(struct, data, resolve(gpuBuffer), gpuBuffer)
    }

    fun resolve(buffer: BufferHandle): GPUBuffer {
        return buffers[buffer.id.toInt()]
    }

    fun resolve(texture: TextureHandle): GPUTextureView {
        return textures[texture.id.toInt()]
    }

    fun resolve(sampler: SamplerHandle): GPUSampler {
        return samplers[sampler.id.toInt()]
    }

    fun resolve(handle: Handle): GPUBindingResource {
        return when (handle) {
            is BufferHandle -> BufferBinding(resolve(handle))
            is TextureHandle -> resolve(handle)
            is SamplerHandle -> resolve(handle)
        }
    }

//    context(renderContext: RenderStage)
//    fun resolve(resizable: TextureHandle): ResolvedTexture {
//        val recipe = getRecipe(resizable)
//        renderContext.windowSize
////        device.createTexture(
////            TextureDescriptor(
////                size = extent,
////                format = GPUTextureFormat.Depth24Plus,
////                usage = setOf(GPUTextureUsage.RenderAttachment),
////            )
////        )
//        TODO()
//    }
}

//class ResourcePool<K, V : AutoCloseable>(
//    capacity: Int,
//) {
//    private val keys = mutableListOf<K?>()
//    private val items = mutableListOf<V?>()
//    private val generations = IntArray(capacity) { 1 }
//    private val versions = IntArray(capacity) { 1 }
//    private val freeIndices = IntArray(capacity) { it }
//    private var freeCount = capacity
//
//    fun allocate(key: K, value: () -> V): Long {
//        require(freeCount > 0) { "Pool exhausted!" }
//
//        for (index in freeIndices) {
//            if (items)
//        }
//        // Pop an available index off the top of the free list
//        freeCount--
//        val index = freeIndices[freeCount]
//
//        val currentGen = generations[index]
//        return currentGen.toLong().shl(32) or index.toLong()
//    }
//
//    operator fun get(handle: Long): V? {
//        require((handle shr 32).toInt() == generations[handle.toInt()]) { "Generation mismatch on resource!" }
//        return items[handle.toInt()]
//    }
//
//    fun free(handle: Long) {
//        val index = handle.toInt()
//        if ((handle shr 32).toInt() == generations[index]) {
////            items[index]?.close()
//            items[index] = null
//            generations[index]++
//            freeIndices[freeCount] = index
//            freeCount++
//        }
//    }
//}

data class ResolvedTexture(
    val texture: GPUTexture,
    val view: GPUTextureView,
) {
    val format get() = texture.format
}

data class ShaderDefinition(
    val code: String,
    val entry: String,
)

data class Shader(
    val module: GPUShaderModule,
    val entry: String,
)

sealed interface Handle {
    val id: Long
}

@JvmInline
value class SamplerHandle(override val id: Long) : Handle

@JvmInline
value class BufferHandle(override val id: Long) : Handle

@JvmInline
value class TextureHandle(override val id: Long) : Handle
