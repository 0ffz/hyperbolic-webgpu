package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color

object Colors {
    val primaryHover = Tailwind.blue.s400
    val primary = Tailwind.blue.s500
    val primaryDark = Tailwind.blue.s600
    val red = Tailwind.red.s500
    val background = Tailwind.zinc.s800
    val backgroundLight = Tailwind.zinc.s700
    val backgroundBorder = Tailwind.zinc.s700
    val transparent = hexColor("#00000000")
}

/** Colors used by [TinyGUI.button], swapped with [TinyGUI.withButtonColors] (ImGui's ImGuiCol_Button*). */
class ButtonColors(val normal: Color, val hovered: Color, val border: Color) {
    companion object {
        val primary = ButtonColors(Colors.primary, Colors.primaryHover, Colors.primaryDark)
        val gray = ButtonColors(Colors.backgroundBorder, Tailwind.zinc.s600, Colors.background)
    }
}
