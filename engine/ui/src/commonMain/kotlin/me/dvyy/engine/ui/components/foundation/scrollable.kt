package me.dvyy.engine.ui.components.foundation

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.Wrap
import kotlin.math.max

inline fun GUI.scrollable(
    offset: IntOffset,
    vertical: Boolean,
    width: Length = Wrap,
    height: Length = Wrap,
    crossinline content: () -> Unit,
) = scrollable(vertical, width, height, offset = { _, _ -> offset }, content)

inline fun GUI.scrollable(
    vertical: Boolean,
    width: Length = Wrap,
    height: Length = Wrap,
    offset: (viewport: IntSize, content: IntSize) -> IntOffset,
    crossinline content: () -> Unit,
) {
    layout.node(width, height) {
        contentConstraints = if (vertical) contentConstraints.copy(maxHeight = Int.MAX_VALUE) else contentConstraints.copy(maxWidth = Int.MAX_VALUE)
        content()
        var maxW = 0
        var maxH = 0
        currentNode.clipsChildren = true
        forEachChild {
            maxW = max(maxW, it.width)
            maxH = max(maxH, it.height)
        }
        layout(maxW, maxH)
        val offset = offset(IntSize(currentNode.width, currentNode.height), IntSize(maxW, maxH))
        forEachChild {
            it.x += offset.x
            it.y += offset.y
        }
    }
}
