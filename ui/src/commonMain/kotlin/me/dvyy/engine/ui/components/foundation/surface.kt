package me.dvyy.engine.ui.components.foundation

import androidx.compose.ui.unit.Constraints
import io.ygdrasil.webgpu.Color
import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.Wrap
import kotlin.math.max

inline fun GUI.surface(
    color: Color, //TODO tonal elevation system
    width: Length = Wrap,
    height: Length = Wrap,
    borderColor: Color = Colors.transparent,
    borderPx: Float = 0f,
    cornerRadius: Float = 6f,
    padding: Int = 0,
    crossinline content: () -> Unit,
) = layout.node(width, height) {
    var maxW = 0
    var maxH = 0
    currentNode.onChildClosed = { w, h -> maxW = max(maxW, w); maxH = max(maxH, h) }
    // FIXME: this only gets applied to first child, since on close constraints are read back from parent, not here
    //  most likely update to a separate property on this node for children to read
    contentConstraints = Constraints(
        0,
        (contentConstraints.maxWidth - padding * 2).coerceAtLeast(0),
        0,
        (contentConstraints.maxHeight - padding * 2).coerceAtLeast(0)
    )
    content()
    layout(maxW + 2 * padding, maxH + 2 * padding)
    forEachChild {
        it.x = padding
        it.y = padding
    }
    drawBehind {
        rect(color, borderColor, cornerRadius = cornerRadius, borderWidth = borderPx)
    }
}