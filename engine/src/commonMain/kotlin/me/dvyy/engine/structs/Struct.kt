package me.dvyy.engine.structs

import kotlin.jvm.JvmInline

/**
 * Memory layout of a GPU struct, implemented by the companion of a marker type [T].
 *
 * ```
 * object Foo: Struct<Foo> { override val byteSize = 16 }
 * context(m: MemorySegment) var Ref<Foo>.bar: Float
 *     get() = m.getFloat(offset + 0)
 *     set(value) = m.setFloat(offset + 0, value)
 * ```
 */
interface Struct<T> {
    val byteSize: Int
    val alignment: Int get() = byteSize

    /** Byte distance between consecutive elements of an array of [T], per WGSL/std430 array-stride rules. */
    val stride: Int get() = (byteSize + alignment - 1) / alignment * alignment
}

//TODO Ptr class for arrays of references
/**
 * Byte offset of a [T] inside a `MemorySegment` supplied through context parameters.
 *
 * [T] is only a type tag, so this stays a plain `Int` even inside generic code, as long as `Ref` itself
 * isn't used as a type argument. Fields are extension properties on `Ref<T>`, nested structs return
 * a `Ref` with their offset added.
 *
 * A ref is only meaningful for the segment it was created from, don't keep it past the `edit` block that produced it.
 */
@JvmInline
value class Ref<T>(val offset: Int)

inline operator fun <T> Ref<T>.invoke(block: Ref<T>.() -> Unit) = block(this)
