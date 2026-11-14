package me.dvyy.engine.helpers

/**
 * Growable stack of primitive ints backed by an [IntArray], no boxing.
 *
 * Meant to be kept around and [clear]ed between uses so the backing array is reused.
 * [peek]/[pop] on an empty stack throw, check [isEmpty] first.
 */
class IntStack(initialCapacity: Int = 16) {
    @PublishedApi
    internal var data = IntArray(initialCapacity.coerceAtLeast(1))

    var size = 0
        private set

    fun isEmpty() = size == 0
    fun isNotEmpty() = size != 0

    fun push(value: Int) {
        if (size == data.size) data = data.copyOf(data.size * 2)
        data[size++] = value
    }

    fun peek(): Int {
        if (size == 0) throw NoSuchElementException("Stack is empty")
        return data[size - 1]
    }

    fun pop(): Int {
        if (size == 0) throw NoSuchElementException("Stack is empty")
        return data[--size]
    }

    /** Resets the stack without shrinking the backing array. */
    fun clear() {
        size = 0
    }
}
