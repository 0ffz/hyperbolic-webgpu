package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.ButtonColors
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.tools.Tool

fun TinyGUI.toolPanel(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    withFont(fonts.default, 32f) {
        for (tool in Tool.entries) {
            withButtonColors(if (tool == currentTool) ButtonColors.primary else ButtonColors.gray) {
                button(tool.icon.toString()) { onChangeTool(tool) }
            }
        }
    }
}