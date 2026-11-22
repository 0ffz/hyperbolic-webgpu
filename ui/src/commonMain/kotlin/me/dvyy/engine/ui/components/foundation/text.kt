package me.dvyy.engine.ui.components.foundation

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.text.Font
import me.dvyy.engine.ui.text.TextStyle
import kotlin.math.ceil

fun GUI.text(
    text: String,
    //TODO allow passing text styles similar to m3
    color: Color = contentColor, //TODO local text color
    font: Font = this.font,
//        softWrap: Boolean = true,
) = layout.node(Wrap, Wrap) {
    //TODO text measurement and wrapping
    val width = ceil(font.textWidth(text, fontSize)).toInt()
    val height = ceil(font.lineHeight(fontSize)).toInt()
    layout(width, height)
    //TODO long text does not clip correctly, figure out how to extend clipping system to support this
    drawBehind {
        textLine(text, font, fontSize, color)
    }
}