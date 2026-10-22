package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.Viewport

fun TinyGUI.viewPanel(viewport: Viewport) {
    panel("View") {
        val projections = viewport.projections
        combo(
            "Projection", projections.map { it.name }, projections.indexOf(viewport.projection),
        ) { viewport.setProjection(projections[it]) }
    }
}
