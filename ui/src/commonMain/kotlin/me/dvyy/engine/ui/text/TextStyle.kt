package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.text.Font

class TextStyle(
    val color: Color? = null,
    val font: Font? = null,
    val scale: Float = 1f,
    val baselineShift: Float = 0f,
) {
    companion object {
        val Default = TextStyle()
    }
}
