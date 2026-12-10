package me.dvyy.hyperbolic.ui.construction

import kotlinx.coroutines.CoroutineScope
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.components.system.button
import me.dvyy.engine.ui.components.system.surfacePopup
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.Wrap
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.theme.Themes
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.render.Viewport


context(construction: Construction, viewport: Viewport)
fun GUI.topBar(scope: CoroutineScope) {
    surface(color = theme.surfaceContainerHigh, cornerRadius = 0f) {
        blockPointer()
        row(gap = 4.dp, width = Fill) {
            submenu("File") {
                menuButton("Save") { construction.saveToFile(scope) }
                menuButton("Load") { construction.loadFromFile(scope) }
            }
            submenu("View") {
                menuButton("Light", toggled = theme == Themes.light) { theme = Themes.light }
                menuButton("Dark", toggled = theme == Themes.dark) { theme = Themes.dark }
            }

            spacer(weight = 1f)
//            button(onClick = {}, colors = theme.iconButton) {
//                text("${Lucide.Menu}")
//            }
        }
    }
}

//TODO shortcut label
/**
 * An item inside a [submenu]. Besides a normal click, it also triggers when the mouse is released over it, so you can
 * press a submenu's button, drag onto an item and let go. Selecting closes the menu (clears focus).
 */
fun GUI.menuButton(text: String, toggled: Boolean = false, onClick: () -> Unit) {
    val colors = if (toggled) theme.primarySurfaceButton else theme.iconButton
    button(onClick = { interactions.clearFocus(); onClick() }, colors = colors) {
        if (interactions.source().released) {
            interactions.clearFocus(); onClick()
        }
        text(text)
    }
}

fun GUI.submenu(text: String, children: () -> Unit) = box {
    // Wrap in a box so the popup anchors to it (same size as the button) rather than the enclosing row
    val view = interactions.source()
    // Opens on press (not release), so holding and dragging into the popup works. Not a menuButton: releasing over
    // the submenu's own button after a normal click must not close it again.
    button(onClick = { view.focused = !view.focused }, colors = theme.iconButton) {
        text(text)
    }
    if (view.focused) popup(inheritConstraints = false) {
        surfacePopup {
            column(gap = 2.dp, width = Wrap.atLeast(150.dp), align = Align.Stretch) {
                children()
            }
        }
    }
}
