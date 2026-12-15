package me.dvyy.engine.ui.components.foundation

import androidx.compose.ui.unit.Constraints
import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.*
import me.dvyy.engine.ui.theme.Colors
import kotlin.math.max

@PublishedApi
internal var currentElevation = 0.dp
inline fun GUI.surface(
    width: Length = Wrap,
    height: Length = Wrap,
    color: Color = theme.surface, //TODO tonal elevation system
    contentColor: Color = theme.onSurface,
    borderColor: Color = Colors.transparent,
    borderPx: Float = 0f,
    cornerRadius: Float = 6f,
    padding: Dp = 0.dp,
    crossinline content: () -> Unit,
) = layout.node(width, height) {
    val padding = padding.toPx()
    var maxW = 0
    var maxH = 0
    currentNode.onChildClosed = { w, h -> maxW = max(maxW, w); maxH = max(maxH, h) }
    // FIXME: this only gets applied to first child, since on close constraints are read back from parent, not here
    //  most likely update to a separate property on this node for children to read
    contentConstraints = Constraints(
        0, (contentConstraints.maxWidth - padding * 2).coerceAtLeast(0),
        0, (contentConstraints.maxHeight - padding * 2).coerceAtLeast(0)
    )
    currentElevation + currentElevation + 1.dp
    withContentColor(contentColor) {
        content()
    }
    currentElevation = (currentElevation.value - 1f).coerceAtLeast(0f).dp
    layout(maxW + 2 * padding, maxH + 2 * padding)
    forEachChild {
        it.x = padding
        it.y = padding
    }
    drawBehind {
        rect(color, borderColor, cornerRadius = cornerRadius, borderWidth = borderPx)
    }
}

/**
 * Makes the current node take pointer input on its whole area, even where it has no interactive children, so clicks
 * and hovers on empty space count as handled by the GUI (`unhandledClick`, `wantsMouse`) rather than reaching the scene.
 * Call it inside the node, e.g. `surface { blockPointer(); ... }`. Children are declared later, so they still win the
 * hit test.
 *
 * @param clearFocus clear focus when the empty area is clicked, as clicking outside the GUI does (e.g. to close a menu
 * or leave a text field). Pass false inside popups, which close once focus moves away from their owner.
 */
fun GUI.blockPointer(clearFocus: Boolean = true) {
    val source = interactions.source()
    if (clearFocus && source.clicked) interactions.clearFocus()
}
