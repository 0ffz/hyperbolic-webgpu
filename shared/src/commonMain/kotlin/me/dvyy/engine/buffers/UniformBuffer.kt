package me.dvyy.engine.buffers

import asArrayBuffer
import io.ygdrasil.webgpu.GPUBuffer
import me.dvyy.engine.core.RenderStage
import me.dvyy.engine.core.resources.BufferHandle
import me.dvyy.engine.structs.Struct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.byteSize
import me.dvyy.memorysegment.copy
import me.dvyy.memorysegment.slice

interface Uploading {
    context(render: RenderStage)
    fun upload()
}
class UniformBuffer<T: SegmentWrapper>(
    val struct: Struct<T>,
    val segment: MemorySegment,
    val buffer: GPUBuffer,
    val bufferHandle: BufferHandle,
): Uploading {
    var dirty = true
    fun edit(block: T.() -> Unit) {
        struct.wrap(segment).apply(block)
        dirty = true
    }

    context(render: RenderStage)
    override fun upload() {
        if(dirty) {
            render.device.queue.writeBuffer(buffer, 0uL, segment.asArrayBuffer())
            dirty = false
        }
    }
}

class StorageBuffer<T: SegmentWrapper>(
    val struct: Struct<T>,
    val segment: MemorySegment,
    val buffer: GPUBuffer,
    val bufferHandle: BufferHandle,
): Uploading {
    val byteSize get() = segment.byteSize
    val itemSize = struct.byteSize
    var dirty = true
    val count: UInt get() = (byteSize / itemSize).toUInt()

    operator fun get(index: Int): T {
        return struct.wrap(segment.slice(itemSize.toInt() * index, itemSize.toInt()))
            .also { dirty = true } // we can't know if consumer wrote to segment from here so we always assume dirty for now
    }
    operator fun set(index: Int, value: T) {
        value.segment.copy(0, segment, index * itemSize.toLong(), itemSize.toLong())
        dirty = true
    }

    context(render: RenderStage)
    override fun upload() {
       if(dirty) {
           render.device.queue.writeBuffer(buffer, 0uL, segment.asArrayBuffer())
           dirty = false
       }
    }
}