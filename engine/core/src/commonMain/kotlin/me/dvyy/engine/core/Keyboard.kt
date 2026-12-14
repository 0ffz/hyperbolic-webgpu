package me.dvyy.engine.core

import androidx.collection.MutableLongList
import kotlin.jvm.JvmInline

/**
 * A key, identified by [code]: printable keys use their layout-aware lowercase codepoint (so shortcuts follow the
 * user's keyboard layout, like the DOM's `KeyboardEvent.key`), named keys a negative code.
 */
@JvmInline
value class Key(val code: Int) {
    companion object {
        fun of(char: Char) = Key(char.lowercaseChar().code)
        val Backspace = Key(-1)
        val Delete = Key(-2)
        val Enter = Key(-3)
        val Escape = Key(-4)
        val Tab = Key(-5)
        val Left = Key(-6)
        val Right = Key(-7)
        val Up = Key(-8)
        val Down = Key(-9)
        val Home = Key(-10)
        val End = Key(-11)
    }
}

/** Modifier keys held during a key press, as bit flags. Combine with `or`, test with `in`. */
@JvmInline
value class Modifiers(val bits: Int) {
    val ctrl get() = Ctrl in this
    val shift get() = Shift in this
    val alt get() = Alt in this
    val meta get() = Meta in this

    /** Ctrl, or Cmd on macOS. */
    val primary get() = ctrl || meta

    operator fun contains(other: Modifiers) = bits and other.bits == other.bits
    infix fun or(other: Modifiers) = Modifiers(bits or other.bits)

    companion object {
        val None = Modifiers(0)
        val Ctrl = Modifiers(1 shl 0)
        val Shift = Modifiers(1 shl 1)
        val Alt = Modifiers(1 shl 2)
        val Meta = Modifiers(1 shl 3)
    }
}

/**
 * A key press or a typed character, packed into a [Long]:
 *
 * ```
 * bits  0..31  key code (negative for named keys) or Unicode codepoint
 * bits 32..39  modifiers
 * bit  40      1 = text, 0 = key press
 * ```
 *
 * Key presses are for commands (arrows, Backspace, shortcuts), text for insertion: the two differ with dead keys,
 * IMEs and Shift/AltGr combos, so text should never be derived from a [Key].
 */
@JvmInline
value class KeyboardEvent(val packed: Long) {
    val isText: Boolean get() = packed and TEXT_BIT != 0L
    val isKeyPress: Boolean get() = !isText

    /** Only meaningful for key presses. */
    val key: Key get() = Key(packed.toInt())

    /** Only meaningful for text events. */
    val codepoint: Int get() = packed.toInt()

    val modifiers: Modifiers get() = Modifiers((packed ushr 32).toInt() and 0xFF)

    override fun toString() =
        if (isText) "Text(${codepointToString(codepoint)})" else "KeyPress(${key.code}, mods=${modifiers.bits})"

    companion object {
        const val TEXT_BIT = 1L shl 40

        fun keyPress(key: Key, modifiers: Modifiers = Modifiers.None) =
            // Masked so a negative key code doesn't sign-extend into the modifier and text bits
            KeyboardEvent((modifiers.bits.toLong() shl 32) or (key.code.toLong() and 0xFFFF_FFFFL))

        fun text(codepoint: Int) = KeyboardEvent(TEXT_BIT or codepoint.toLong())
    }
}

/** An ordered list of [KeyboardEvent]s backed by a [MutableLongList], so nothing is boxed. */
class KeyboardEvents {
    @PublishedApi
    internal val list = MutableLongList()

    val size: Int get() = list.size

    operator fun get(index: Int) = KeyboardEvent(list[index])

    fun add(event: KeyboardEvent) {
        list += event.packed
    }

    fun clear() = list.clear()

    /** Replaces this list's contents with [other]'s. */
    fun setFrom(other: KeyboardEvents) {
        list.clear()
        list.addAll(other.list)
    }

    inline fun forEach(block: (KeyboardEvent) -> Unit) {
        list.forEach { block(KeyboardEvent(it)) }
    }

    /** Iterates events from [startIndex] on, e.g. to skip ones already handled this frame. */
    inline fun forEachFrom(startIndex: Int, block: (KeyboardEvent) -> Unit) {
        for (i in startIndex until list.size) block(KeyboardEvent(list[i]))
    }
}

/** Inserts [codepoint] at [index] as UTF-16, returning the number of chars inserted. */
fun StringBuilder.insertCodepoint(index: Int, codepoint: Int): Int {
    if (codepoint <= 0xFFFF) {
        insert(index, codepoint.toChar())
        return 1
    }
    val c = codepoint - 0x10000
    insert(index, (0xDC00 + (c and 0x3FF)).toChar())
    insert(index, (0xD800 + (c shr 10)).toChar())
    return 2
}

fun codepointToString(codepoint: Int) = StringBuilder(2).apply { insertCodepoint(0, codepoint) }.toString()
