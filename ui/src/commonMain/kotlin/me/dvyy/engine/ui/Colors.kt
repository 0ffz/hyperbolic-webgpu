package me.dvyy.engine.ui

import me.dvyy.engine.ui.layout.ButtonColors

object Colors {
    val primaryHover = Tailwind.blue.s400

    val primary = hexColor("#9dcbfc")
    val onPrimary = hexColor("#003355")
    val primaryContainer = hexColor("#134a74")
    val onPrimaryContainer = hexColor("#cfe5ff")

    val secondary = hexColor("#bac8da")
    val onSecondary = hexColor("#243240")
    val secondaryContainer = hexColor("#3a4857")
    val onSecondaryContainer = hexColor("#d6e4f7")

    val surface = hexColor("#101418")
    val onSurface = hexColor("#e0e2e8")
    val onSurfaceDim = hexColor("#42474e")
    val defaultTextColor = onSurface

    val primaryDark = Tailwind.blue.s600
    val primaryLight = Tailwind.blue.s400
    val selection = Tailwind.blue.s300.copy(a = 0.45)
    val red = Tailwind.red.s500
    val background = Tailwind.zinc.s800
    val backgroundLight = Tailwind.zinc.s700
    val backgroundBorder = Tailwind.zinc.s700
    val transparent = hexColor("#00000000")

}
