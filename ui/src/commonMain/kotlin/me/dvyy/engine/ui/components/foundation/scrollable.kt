package me.dvyy.engine.ui.components.foundation

import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.ui.GUI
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