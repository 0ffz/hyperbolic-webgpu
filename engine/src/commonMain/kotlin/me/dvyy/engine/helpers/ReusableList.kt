package me.dvyy.engine.helpers

import androidx.collection.MutableObjectList

/**
 * Append-only list that keeps its objects alive across [clear]s and hands them out again with [append],
 * so after it has reached its largest size, filling it doesn't allocate.
 *
 * Objects returned by [append] still hold whatever they were last set to, callers are responsible for resetting them.
 * Don't keep references to items past a [clear], they'll be reused for other data.
 */
class ReusableList<T>(private val factory: () -> T) {
    @PublishedApi
    internal val items = MutableObjectList<T>()

    var size = 0
        private set

    val lastIndex get() = size - 1

    fun isEmpty() = size == 0
    fun isNotEmpty() = size != 0

    /** Hands out the next object, creating one only if the list hasn't been this long before. */
    fun append(): T {
        if (size == items.size) items.add(factory())
        return items[size++]
    }

    /** Hands out the next object, creating one only if the list hasn't been this long before. */
    inline fun append(block: T.() -> Unit): T {
        return append().apply(block)
    }


    operator fun get(index: Int): T {
        if (index !in 0..<size) throw IndexOutOfBoundsException("Index $index out of bounds for size $size")
        return items[index]
    }

    /** Forgets all items but keeps the objects for reuse. */
    fun clear() {
        size = 0
    }

    inline fun forEach(block: (T) -> Unit) {
        for (i in 0..<size) block(items[i])
    }

    inline fun forEachIndexed(block: (index: Int, T) -> Unit) {
        for (i in 0..<size) block(i, items[i])
    }
}
