package me.dvyy.engine.ui.components.foundation

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.Wrap

//TODO should append to next layer or have a dedicated popups layer?
inline fun GUI.popup(
    parentAnchors: Size = Size(0f, 1f),
    parentOffset: Size = Size(0f, 0f),
    inheritConstraints: Boolean = true,
    crossinline block: () -> Unit,
) = layout.layer(1, inheritConstraints) {
    box {
        block()
        layout.currentNode.parentAnchors = parentAnchors
        layout.currentNode.parentOffset = parentOffset
    }
}