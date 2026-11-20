package me.dvyy.engine.ui.components.foundation

import me.dvyy.engine.ui.GUI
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
        var height = 0
        runs.forEach { height =
            max(height, ceil((it.style.font ?: font).lineHeight(it.style.fontSize ?: fontSize)).toInt())
        }
        layout(width, height)
        drawBehind {
            var penX = 0f
            runs.forEach {
                penX = textLine(text, font, it.style.fontSize ?: fontSize, it.style.color ?: contentColor, x = penX, start = it.start, end = it.end)
            }
        }
    }
}
