package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.Viewport

fun TinyGUI.viewPanel(viewport: Viewport) {
    panel("View") {
        text("Projection: " + if (viewport.isDisk) "Disk" else "Plane")
        button("Toggle projection") {
            viewport.toggleProjection()
        }
    }
}