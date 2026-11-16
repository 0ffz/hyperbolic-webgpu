package me.dvyy.engine.ui.text

import io.ygdrasil.webgpu.Color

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
