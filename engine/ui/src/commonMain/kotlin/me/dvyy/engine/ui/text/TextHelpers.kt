package me.dvyy.engine.ui.text

import kotlin.math.abs

object TextHelpers {
    /**
     * Gets the index of the closest character to an [offset].
     * Used to calculate the character offset a cursor clicked on.
     */
    fun closestCharacter(
        offset: Float,
        annotatedString: AnnotatedString,
        baseFont: Font,
        baseSize: Float,
    ): Int {
        val text = annotatedString.text
        var advance = offset
        var index = 0
        annotatedString.runs.forEach {
            val font = it.style.font ?: baseFont
            val size = it.style.fontSize ?: baseSize
            for (i in it.start until it.end) {
                val curr = font.glyph(text[i]).advance * size
                advance -= curr
                if (advance <= 0f) {
                    return if (abs(advance + curr) < abs(advance)) index else index + 1
                }
                index++
            }
        }
        return index
    }

    /**
     * Measures an [annotatedString]'s text width between the [start]..[end] characters.
     */
    fun textWidth(
        annotatedString: AnnotatedString,
        baseFont: Font,
        baseSize: Float,
        start: Int,
        end: Int,
    ): Float {
        val text = annotatedString.text
        var advance = 0f
        var i = start
        annotatedString.runs.forEach {
            val font = it.style.font ?: baseFont
            val size = it.style.fontSize ?: baseSize
            if (it.end <= start) return@forEach // this run comes before start
            while (i < end && i < it.end) {
                advance += font.glyph(text[i++]).advance * size
            }
            if (i == end) return advance
        }
        return advance
    }
//    fun forEachLine(text: String, maxWidth: Float, font: Font, size: Float) {
//        val lineHeight = font.lineHeight(size)
//        var current = 0
//        fun peek() = text[current] //TODO end of text
//        fun consumeSpace() {
//            if(peek() == ' ') current++
//        }
//        fun consume() = current++
//        while(current < text.length) {
//            when(peek()) {
//                ' ' -> consume()
//                '\n' -> consume()
//                else ->
//            }
//            consumeNewLine()
//        }
//    }
}