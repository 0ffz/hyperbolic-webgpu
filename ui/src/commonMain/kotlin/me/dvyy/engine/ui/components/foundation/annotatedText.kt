package me.dvyy.engine.ui.components.foundation

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.Anchors
import me.dvyy.engine.ui.layout.Offsets
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.text.AnnotatedString
import kotlin.math.ceil
import kotlin.math.max

/** Single line of [me.dvyy.hyperbolic.ui.text], drawn run by run with each [me.dvyy.hyperbolic.ui.StyleRun]'s style over the current text style. */
fun GUI.annotatedText(string: AnnotatedString) {
    val (text, runs) = string
    layout.node(Wrap, Wrap) {
        var width = 0
        runs.forEach { width += ceil(font.textWidth(text, it.style.fontSize ?: fontSize, it.start, it.end)).toInt() }
        // An empty line still takes up a line's height (e.g. so an empty text field keeps its size and shows a cursor)
        var height = ceil(font.lineHeight(fontSize)).toInt()
        runs.forEach {
            height =
                max(height, ceil((it.style.font ?: font).lineHeight(it.style.fontSize ?: fontSize)).toInt())
        }
        layout(width, height)
        drawBehind {
            var penX = 0f
            runs.forEach {
                val start = penX
                penX = textLine(text, font, it.style.fontSize ?: fontSize, it.style.color ?: contentColor, x = penX, start = it.start, end = it.end)
                if (it.style.underline != null) {
                    rect(it.style.underline, anchors = Anchors(0f, 0.9f, 0f, 0.9f), offsets = Offsets(start, 0f, penX, 2f))
                }
            }
        }
    }
}
