package me.dvyy.engine.buffers

import asArrayBuffer
import io.ygdrasil.webgpu.GPUBuffer
import me.dvyy.engine.core.RenderStage
import me.dvyy.engine.core.resources.BufferHandle
import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.byteSize

interface Uploading {
    context(render: RenderStage)
    fun upload()
}

class UniformBuffer<T>(
    val struct: Struct<T>,
    val segment: MemorySegment,
    val buffer: GPUBuffer,
    val bufferHandle: BufferHandle,
) : Uploading {
    var dirty = true

    inline fun edit(block: context(MemorySegment) Ref<T>.() -> Unit) {
        dirty = true // set first so non-local returns from block still mark dirty
        block(segment, Ref(0))
    }

    context(render: RenderStage)
    override fun upload() {
        if (dirty) {
            render.device.queue.writeBuffer(buffer, 0uL, segment.asArrayBuffer())
            dirty = false
        }
    }
}

class StorageBuffer<T>(
    val struct: Struct<T>,
    val segment: MemorySegment,
    val buffer: GPUBuffer,
    val bufferHandle: BufferHandle,
) : Uploading {
    val byteSize get() = segment.byteSize
    val itemSize = struct.byteSize
    val count: Int = (segment.byteSize / itemSize.toULong()).toInt()
    var dirty = true

    /** Ref to the item at [index], usable inside [edit] or [forEach]. */
    operator fun get(index: Int): Ref<T> {
        if (index !in 0..<count) throw IndexOutOfBoundsException("Index $index out of bounds for count $count")
        return Ref(index * itemSize)
    }

    /** Edit any items in this buffer, ex. `edit { this[2].x = 1f }` */
    inline fun edit(block: context(MemorySegment) (StorageBuffer<T>) -> Unit) {
        dirty = true
        block(segment, this)
    }

    inline fun edit(index: Int, block: context(MemorySegment) Ref<T>.() -> Unit) {
        dirty = true
        block(segment, get(index))
    }

    inline fun forEach(block: context(MemorySegment) (Ref<T>) -> Unit) {
        dirty = true
        for (i in 0..<count) block(segment, Ref(i * itemSize))
    }

    context(render: RenderStage)
    override fun upload() {
        if (dirty) {
            render.device.queue.writeBuffer(buffer, 0uL, segment.asArrayBuffer())
            dirty = false
        }
    }
}
