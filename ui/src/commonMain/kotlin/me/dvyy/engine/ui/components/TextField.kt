package me.dvyy.engine.ui.components

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.ui.layout.GUI
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.Wrap
import kotlin.math.max

inline fun GUI.scrollable(
    offset: IntOffset,
    vertical: Boolean,
    width: Length = Wrap,
    height: Length = Wrap,
    content: () -> Unit,
) {
    layout.node(width, height) {
        contentConstraints = if (vertical) contentConstraints.copy(maxHeight = Int.MAX_VALUE) else contentConstraints.copy(maxWidth = Int.MAX_VALUE)
        content()
        var maxW = 0
        var maxH = 0
        currentNode.clipsChildren = true
        forEachChild {
            it.x += offset.x
            it.y += offset.y
            maxW = max(maxW, it.width)
            maxH = max(maxH, it.height)
        }
        layout(maxW, maxH)
    }
}

inline fun GUI.textField(text: String, onTextChanged: (String) -> Unit) = inputSurface {
    scrollable(IntOffset(-40, 0), vertical = false) {
        text(text)
    }
}

inline fun GUI.inputSurface(
    width: Length = Wrap,
    height: Length = Wrap,
    crossinline block: () -> Unit,
) {
    val peek = interactions.peek()
    val borderColor = if (peek.hovered) theme.outline else theme.outlineVariant
    surface(theme.surface, width, height, borderColor = borderColor, borderPx = 2f, padding = 4) {
        withContentColor(theme.onSurface) {
            block()
        }
    }
}