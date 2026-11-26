package me.dvyy.engine.ui.text

import androidx.collection.MutableIntList
import androidx.collection.MutableLongList
import androidx.collection.MutableObjectList
import androidx.collection.ObjectList
import androidx.collection.objectListOf

data class StyleRun(val start: Int, val end: Int, val style: TextStyle)

@ConsistentCopyVisibility
data class AnnotatedString internal constructor(val text: String, val runs: ObjectList<StyleRun>) {
    val length get() = text.length
}

fun buildAnnotatedString(base: TextStyle = TextStyle.Default, builder: AnnotatedStringBuilder.() -> Unit): AnnotatedString = AnnotatedStringBuilder(base = base).apply(builder).build()
/**
 * Helper for building text with styles applied to ranges, mostly llm-generated, inspired by Compose
 */
class AnnotatedStringBuilder(
    val base: TextStyle,
) {
    private val builder = StringBuilder()
    fun append(text: String): AnnotatedStringBuilder {
        builder.append(text)
        return this
    }

    // Spans stored as parallel lists; a span's id is its insertion index,
    // which is also its priority (higher id wins when merging).
    private val starts = MutableIntList()
    private val ends = MutableIntList()
    private val styles = MutableObjectList<TextStyle>()

    fun style(start: Int, end: Int, style: TextStyle): AnnotatedStringBuilder {
        val s = start.coerceIn(0, builder.length)
        val e = end.coerceIn(0, builder.length)
        if (s >= e) return this
        starts.add(s); ends.add(e); styles.add(style)
        return this
    }

    fun build() = AnnotatedString(buildText(), buildRuns())

    private fun buildText() = builder.toString()

    private fun buildRuns(): ObjectList<StyleRun> {
        val n = builder.length
        val count = starts.size
        val runs = MutableObjectList<StyleRun>()
        if (n == 0) return runs
        if (count == 0) {
            runs.add(StyleRun(0, n, base)); return runs
        }

        // Span ids ordered by start. Packing (start, id) into one Long lets a
        // primitive sort handle it, and ties keep insertion order.
        val byStart = MutableLongList(count)
        for (id in 0 until count) byStart.add((starts[id].toLong() shl 32) or id.toLong())
        byStart.sort()

        // Every offset where the style can change.
        val bounds = MutableIntList(count * 2 + 1)
        bounds.add(n)
        for (id in 0 until count) {
            bounds.add(starts[id]); bounds.add(ends[id])
        }
        bounds.sort()

        val active = MutableIntList()   // ids covering the current segment, ascending
        var next = 0                    // next entry in byStart to enter
        var a = 0                       // current segment start

        bounds.forEach { b ->
            if (b <= a) return@forEach  // skip duplicates and 0

            while (next < count && (byStart[next] shr 32).toInt() <= a) {
                insertAscending(active, byStart[next].toInt())
                next++
            }
            removeEnded(active, a)

            var style = base
            active.forEach { id -> style = style.merge(styles[id]) }

            val lastIndex = runs.size - 1
            if (lastIndex >= 0 && runs[lastIndex].style == style) {
                runs[lastIndex] = runs[lastIndex].copy(end = b)
            } else {
                runs.add(StyleRun(a, b, style))
            }
            a = b
        }
        return runs
    }

    // Spans enter in start order, but they must merge in insertion order,
    // so keep `active` sorted by id. It holds only a few entries, so a
    // linear insert is fine.
    private fun insertAscending(list: MutableIntList, id: Int) {
        var i = list.size
        while (i > 0 && list[i - 1] > id) i--
        list.add(i, id)
    }

    // Compact in place, keeping spans that extend past `at`.
    private fun removeEnded(list: MutableIntList, at: Int) {
        var w = 0
        for (r in list.indices) {
            val id = list[r]
            if (ends[id] > at) list[w++] = id
        }
        list.removeRange(w, list.size)
    }
}