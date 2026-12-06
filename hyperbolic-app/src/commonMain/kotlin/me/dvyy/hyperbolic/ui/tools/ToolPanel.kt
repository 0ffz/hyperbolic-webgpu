package me.dvyy.hyperbolic.ui.tools

import androidx.collection.ObjectList
import androidx.compose.ui.geometry.Size
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.hyperbolic.editor.tools.Tool

fun GUI.toolBar(currentTool: Tool, onChangeTool: (Tool) -> Unit) {
    surface(padding = 4.dp, color = theme.surfaceContainerHigh) {
        withContentColor(theme.onSurface) {
            column(gap = 4.dp) {
                for ((tool, subtools) in Tool.toolPanel) {
                    toolTile(tool, subtools, selected = tool == currentTool, onChangeTool)
                }
            }
        }
    }
}

private inline fun GUI.toolTile(tool: Tool, subtools: ObjectList<Tool>, selected: Boolean, crossinline onChangeTool: (Tool) -> Unit) {
    val colors = if (selected) theme.secondaryButton else theme.iconButton
    val source = interactions.peek()
    button(onClick = {
        if (selected) source.focused = !source.focused
        else onChangeTool(tool)
    }, colors = colors) {
//    box {
        if (source.focused && selected && subtools.isNotEmpty()) {
            toolPopup {
                surface(padding = 4.dp, color = theme.surfaceContainerLow, borderColor = theme.outlineVariant, borderPx = 1.5f) {
                    column(gap = 4.dp) {
                        subtools.forEach { sub ->
                            //FIXME seems we get a cpu spike when this popup opens?
                            button(onClick = {
                                onChangeTool(sub)
                                source.focused = false
                            }, colors = theme.iconButton, width = Fill) { text("${sub.icon} ${sub.label}") }
                        }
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