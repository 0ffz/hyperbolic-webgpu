package me.dvyy.engine.helpers

import androidx.collection.MutableIntList

/** Removes and returns the last element, for using a [MutableIntList] as a stack. Throws if empty. */
@Suppress("NOTHING_TO_INLINE")
inline fun MutableIntList.pop(): Int = removeAt(lastIndex)
