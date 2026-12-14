package me.dvyy.engine.buffers

import asArrayBuffer
import me.dvyy.engine.core.RenderStage
import me.dvyy.engine.core.resources.BufferHandle
import me.dvyy.engine.core.resources.GPUResourceManager
import me.dvyy.engine.structs.Ref
import me.dvyy.engine.structs.Struct
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.byteSize
import me.dvyy.memorysegment.memorySegmentOf

interface Uploading {
    context(render: RenderStage, resources: GPUResourceManager)
    fun upload()
}

class UniformBuffer<T>(
    val struct: Struct<T>,
    val segment: MemorySegment,
    val bufferHandle: BufferHandle,
) : Uploading {
    var dirty = true

    inline fun edit(block: context(MemorySegment) Ref<T>.() -> Unit) {
        dirty = true // set first so non-local returns from block still mark dirty
        block(segment, Ref(0))
    }

    context(render: RenderStage, resources: GPUResourceManager)
    override fun upload() {
        if (dirty) {
            render.device.queue.writeBuffer(resources.resolve(bufferHandle), 0uL, segment.asArrayBuffer())
            dirty = false
        }
    }
}

/**
 * A [segment] mirrored into a storage [buffer], which can be filled by appending from the start.
 * Subclasses decide how appended data is laid out.
 */
abstract class AppendBuffer(
    val segment: MemorySegment,
    val bufferHandle: BufferHandle,
) : Uploading {
    val byteSize get() = segment.byteSize
    var dirty = true

    /** Bytes appended since the last [clear], the next append starts here. */
    var usedBytes = 0
        private set

    /** Lets appends start from the beginning again, old data stays in place until overwritten. */
    fun clear() {
        usedBytes = 0
        dirty = true
    }

    /** Reserves [bytes] at the end of the appended data, returning their byte offset. */
    @PublishedApi
    internal fun reserve(bytes: Int): Int {
        val offset = usedBytes
        if ((offset + bytes).toULong() > byteSize) {
            throw IndexOutOfBoundsException("Appending $bytes bytes at $offset overflows buffer of $byteSize bytes")
        }
        usedBytes = offset + bytes
        dirty = true
        return offset
    }

    /** Uploads only the appended bytes, anything past them is stale and never read. */
    context(render: RenderStage, resources: GPUResourceManager)
    override fun upload() {
        if (dirty) {
            if (usedBytes > 0) render.device.queue.writeBuffer(resources.resolve(bufferHandle), 0uL, segment.asArrayBuffer(), 0uL, usedBytes.toULong())
            dirty = false
        }
    }
}

fun <T> localStorageBuffer(struct: Struct<T>, count: Int) = StorageBuffer(struct, memorySegmentOf(count * struct.stride), BufferHandle(-1))

class StorageBuffer<T>(
    val struct: Struct<T>,
    segment: MemorySegment,
    bufferHandle: BufferHandle,
) : AppendBuffer(segment, bufferHandle) {
    val itemSize = struct.stride
    val count: Int = (segment.byteSize / itemSize.toULong()).toInt()

    /** Number of items appended since the last [clear]. */
    val size get() = usedBytes / itemSize

    /** Appends an item after the last one, writing it with [block]. */
    inline fun append(block: context(MemorySegment) Ref<T>.() -> Unit): Ref<T> {
        val ref = Ref<T>(reserve(itemSize))
        block(segment, ref)
        return ref
    }

    /** Ref to the item at [index], usable inside [edit] or [forEach]. */
    operator fun get(index: Int): Ref<T> {
        if (index !in 0..<count) throw IndexOutOfBoundsException("Index $index out of bounds for count $count")
        return Ref(index * itemSize)
    }

    operator fun <R> get(index: Int, block: context(MemorySegment) Ref<T>.() -> R): R {
        return read { block(get(index)) }
    }

    //TODO ensure no allocation from boxing
    inline fun <R> read(block: context(MemorySegment) (StorageBuffer<T>) -> R): R {
        return block(segment, this)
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

    inline fun forEachIndexed(block: context(MemorySegment) (Int, Ref<T>) -> Unit) {
        dirty = true
        for (i in 0..<size) block(segment, i, Ref(i * itemSize))
    }

    inline fun forEach(block: context(MemorySegment) (Ref<T>) -> Unit) {
        dirty = true
        for (i in 0..<size) block(segment, Ref(i * itemSize))
    }
}

/**
 * Structs of any type packed back to back, read by byte offset from a Slang `ByteAddressBuffer`.
 *
 * [Ref] only tags its offset with a type at compile time, so each append can pick its own struct
 * and gets back a ref exposing that struct's fields.
 */
class ByteAddressBuffer(
    segment: MemorySegment,
    bufferHandle: BufferHandle,
) : AppendBuffer(segment, bufferHandle) {
    /** Appends a [struct] after the last one, writing it with [block]. */
    inline fun <T> append(struct: Struct<T>, block: context(MemorySegment) Ref<T>.() -> Unit): Ref<T> {
        // Byte address loads read whole words, so 4 byte alignment is enough regardless of the struct's WGSL alignment
        val ref = Ref<T>(reserve((struct.byteSize + 3) and 3.inv()))
        block(segment, ref)
        return ref
    }
}
