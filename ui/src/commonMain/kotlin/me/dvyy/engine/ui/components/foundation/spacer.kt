package me.dvyy.engine.ui.components.foundation

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.Length
import me.dvyy.engine.ui.layout.dp

/**
 * An element which fills the remaining space after all other children have been sized in a row or column based on a weight.
 */
fun GUI.spacer(width: Length = 0.dp, height: Length = 0.dp, weight: Float = 0f) = layout.node(width, height) {
    currentNode.weight = weight
    layout(0, 0)
}