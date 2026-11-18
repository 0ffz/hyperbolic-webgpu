package me.dvyy.engine.ui.text

import io.ygdrasil.webgpu.Color

class TextStyle(
    val color: Color? = null,
    val font: Font? = null,
    val fontSize: Float? = null,
    val baselineShift: Float = 0f,
) {
    fun merge(other: TextStyle) = TextStyle(other.color ?: color, other.font ?: font, other.fontSize ?: fontSize, other.baselineShift)

    companion object {
        val Default = TextStyle()
    }
}
