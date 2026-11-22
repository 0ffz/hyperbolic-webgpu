package me.dvyy.hyperbolic.ui.tools

import androidx.compose.ui.geometry.Size
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.LayoutNode
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.hyperbolic.editor.tools.Tool

fun GUI.toolBar(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    val tools = Tool.entries
    surface(padding = 4.dp, color = theme.surfaceContainerHigh) {
        withContentColor(theme.onSurface) {
            row(gap = 4.dp) {
                for (tool in tools) toolTile(tool, selected = tool == currentTool) { onChangeTool(tool) }
            }
        }
    }
}

private inline fun GUI.toolTile(tool: Tool, selected: Boolean, crossinline onClick: () -> Unit) {
    val colors = if (selected) theme.secondaryButton else theme.iconButton
    val source = interactions.peek()
    button(onClick = {
        if (selected) source.focused = !source.focused
        else onClick()
    }, colors = colors) {
//    box {
        if (source.focused && selected) {
            toolPopup {
                surface(padding = 4.dp, color = theme.surfaceContainerLow, borderColor = theme.outlineVariant, borderPx = 1.5f) {
                    column(gap = 4.dp) {
                        //TODO subtools
                        button(onClick = {}, colors = theme.iconButton, width = Fill) { text("Geodesic") }
                        button(onClick = {}, colors = theme.iconButton, width = Fill) { text("Arc") }
                        button(onClick = {}, colors = theme.iconButton, width = Fill) { text("Segment") }
                    }
                }
            }
        }
        layout.currentNode.clipsChildren = true
        column(align = Align.Center, width = 80.dp) {
            text(tool.icon.toString())
            text(tool.name)
        }
    }
}

private inline fun GUI.toolPopup(crossinline content: () -> Unit) {
    popup(Size(0.5f, 0f), Size(-0.5f, -1f)) {
        column(width = Wrap.atMost(200.dp)) {
            content()
            spacer(height = 10.dp)
        }
    }
}