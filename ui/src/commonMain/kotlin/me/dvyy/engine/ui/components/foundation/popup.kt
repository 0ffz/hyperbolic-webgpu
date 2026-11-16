package me.dvyy.engine.ui.components.foundation

import androidx.compose.ui.geometry.Size
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.layout.Wrap

//TODO should append to next layer or have a dedicated popups layer?
inline fun GUI.popup(parentAnchors: Size = Size(0f, 1f), inheritConstraints: Boolean = true, crossinline block: () -> Unit) = layout.layer(1, inheritConstraints) {
    layout.node(Wrap, Wrap) {
        block()
        layout(0, 0)
        currentNode.parentAnchors = parentAnchors
    }
}