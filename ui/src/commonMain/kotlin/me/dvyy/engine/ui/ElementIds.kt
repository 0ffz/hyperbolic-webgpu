/*
This file is a derivative work of Clay (https://github.com/nicbarker/clay), see Layout.kt for its license.
 */
package me.dvyy.engine.ui

/**
 * Ports of Clay's element id hashes (Jenkins one-at-a-time), which TinyGUI uses like Clay's `CLAY_ID` macros:
 *
 * - [hashString] is `Clay__HashString`, behind `CLAY_SID` (global, seed 0) and `CLAY_SID_LOCAL` (seeded by a parent id).
 * - [hashStringWithOffset] is `Clay__HashStringWithOffset`, behind `CLAY_SIDI`, for the i-th of several elements sharing a label.
 *   The index is mixed in separately, so `("a", 1)` doesn't collide with `"a1"`.
 * - [hashNumber] is `Clay__HashNumber`, which Clay uses to give unnamed elements an id from their parent's and their index.
 *
 * All return hash + 1, since 0 means "no id". Clay hashes UTF-8 bytes where we hash UTF-16 chars, so ids don't match Clay's.
 */
object ElementIds {
    fun hashString(key: String, seed: Int): Int {
        var hash = seed
        for (char in key) {
            hash += char.code
            hash += hash shl 10
            hash = hash xor (hash ushr 6)
        }
        return finish(hash) + 1
    }

    fun hashStringWithOffset(key: String, offset: Int, seed: Int): Int {
        var base = seed
        for (char in key) {
            base += char.code
            base += base shl 10
            base = base xor (base ushr 6)
        }
        var hash = base + offset
        hash += hash shl 10
        hash = hash xor (hash ushr 6)
        return finish(hash) + 1
    }

    fun hashNumber(offset: Int, seed: Int): Int {
        var hash = seed + offset + 48
        hash += hash shl 10
        hash = hash xor (hash ushr 6)
        return finish(hash) + 1
    }

    private fun finish(h: Int): Int {
        var hash = h
        hash += hash shl 3
        hash = hash xor (hash ushr 11)
        hash += hash shl 15
        return hash
    }
}
