package me.dvyy.engine.ui.components.foundation

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.*
import kotlin.math.max

inline fun GUI.box(
    width: Length = Wrap,
    height: Length = Wrap,
    alignX: Align = Align.Start,
    alignY: Align = Align.Start,
    crossinline content: () -> Unit,
) = layout.node(width, height) {
    content()
    var maxW = 0
    var maxH = 0
    forEachChild {
        maxW = max(maxW, it.width)
        maxH = max(maxH, it.height)
    }
    layout(maxW, maxH)
    val width = currentNode.width
    val height = currentNode.height
    forEachChild { child ->
        val offsetX = when (alignX) {
            Align.Start -> 0
            Align.Stretch -> 0.also { child.width = width }
            Align.End -> width - child.width
            Align.Center -> (width - child.width) / 2
        }
        val offsetY = when (alignY) {
            Align.Start -> 0
            Align.Stretch -> 0.also { child.height = height }
            Align.End -> height - child.height
            Align.Center -> (height - child.height) / 2
        }
        child.x = offsetX
        child.y = offsetY
    }
}

inline fun GUI.row(
    width: Length = Wrap,
    height: Length = Wrap,
    gap: Dp = 0.dp,
    align: Align = Align.Start,
    crossinline content: () -> Unit,
) = directional(true, width, height, gap, align, content)

inline fun GUI.column(
    width: Length = Wrap,
    height: Length = Wrap,
    gap: Dp = 0.dp,
    align: Align = Align.Start,
    crossinline content: () -> Unit,
) = directional(false, width, height, gap, align, content)

inline fun GUI.directional(
    horizontal: Boolean,
    width: Length = Wrap,
    height: Length = Wrap,
    gap: Dp = 0.dp,
    align: Align = Align.Start,
    crossinline content: () -> Unit,
) = layout.node(width, height) { // allocates element
    var maxSecondarySize = 0
    //TODO updating constraints for each child like compose does (needs a callback or no?)
    var totalWeight = 0f
    var used = 0
    val maxMainSize = if (horizontal) currentNode.constraints.maxWidth else currentNode.constraints.maxHeight
    content()
    forEachChild {
        used += if (horizontal) it.width else it.height
        maxSecondarySize = max(maxSecondarySize, if (horizontal) it.height else it.width)
        totalWeight += it.weight
    }
    used += (currentNode.childCount - 1).coerceAtLeast(0) * gap.toPx()
    val leftover = if (totalWeight > 0) maxMainSize - used else 0

    // need to resolve actual width/height at this point (ex. we might choose to wrap children or fill max width, which can affect placement, ex. if placing evenly spaced items)
    if (horizontal) layout(used + leftover, maxSecondarySize)
    else layout(maxSecondarySize, used + leftover)
    // Align against our resolved cross size, which constraints may have grown past the largest child (ex. Fill)
    val crossSize = if (horizontal) currentNode.height else currentNode.width

    var currMain = 0
    forEachChild { child ->
        if (child.weight != 0f) {
            val size = ((child.weight / totalWeight) * leftover).toInt() //TODO rounding isn't pixel-perfect
            if (horizontal) child.width = size
            else child.height = size
        }
        // place children (their x,y coordinates are relative to the parent at this stage)
        val childMain = if (horizontal) child.width else child.height
        val childCross = if (horizontal) child.height else child.width
        if (horizontal) child.x = currMain else child.y = currMain
        currMain += childMain

        val offset = when (align) {
            Align.Start -> 0
            Align.Stretch -> 0.also { if (horizontal) child.height = crossSize else child.width = crossSize }
            Align.End -> crossSize - childCross
            Align.Center -> (crossSize - childCross) / 2
        }
        currMain += gap.toPx()
        if (horizontal) child.y = offset else child.x = offset
    }
}