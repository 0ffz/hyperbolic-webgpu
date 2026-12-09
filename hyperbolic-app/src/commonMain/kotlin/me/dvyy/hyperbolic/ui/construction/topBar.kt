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
    surface(color = theme.surfaceContainerHigh) {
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

fun GUI.menuButton(text: String, toggled: Boolean = false, onClick: () -> Unit) {
    val colors = if (toggled) theme.primarySurfaceButton else theme.iconButton
    button(onClick = { interactions.clearFocus(); onClick(); }, colors = colors) {
        text(text)
    }
}

fun GUI.submenu(text: String, children: () -> Unit) = box {
    // Wrap in a box so the popup anchors to it (same size as the button) rather than the enclosing row
    val view = interactions.source()
    menuButton(text, onClick = { view.focused = !view.focused })
    if (view.focused) popup(inheritConstraints = false) {
        surfacePopup(width = Wrap.atLeast(120.dp)) {
            column(gap = 2.dp) {
                children()
            }
        }
    }
}