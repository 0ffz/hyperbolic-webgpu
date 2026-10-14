package me.dvyy.hyperbolic.editor.tools

import me.dvyy.engine.ui.icons.Lucide

/** Tools selectable from the "Tools" section. */
enum class Tool(val label: String) {
    Move("${Lucide.Move} Move"),
    MoveTriangle("${Lucide.Move} Move Triangle"),
    Point("${Lucide.CircleDot} Point"),
    Triangle("${Lucide.TriangleRight} Triangle"),
}