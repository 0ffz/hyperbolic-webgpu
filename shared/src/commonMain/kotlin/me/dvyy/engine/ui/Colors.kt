package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color

object Colors {
    val primaryHover = Tailwind.blue.s400
    val primary = Tailwind.blue.s500
    val primaryDark = Tailwind.blue.s600
    val primaryLight = Tailwind.blue.s400
    val selection = Tailwind.blue.s300.copy(a = 0.45)
    val red = Tailwind.red.s500
    val background = Tailwind.zinc.s800
    val backgroundLight = Tailwind.zinc.s700
    val backgroundBorder = Tailwind.zinc.s700
    val transparent = hexColor("#00000000")
}
