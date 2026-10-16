package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.TinyGUI
import me.dvyy.hyperbolic.editor.Viewport
import me.dvyy.hyperbolic.model.geometry.Projection

fun TinyGUI.viewPanel(viewport: Viewport) {
    panel("View") {
        val name = when (viewport.projection) {
            Projection.PoincareDisk -> "Disk"
            Projection.UpperHalfPlane -> "Plane"
            is Projection.Hyperboloid -> "Hyperboloid"
        }
        text("Projection: $name")
        button("Toggle projection") {
            viewport.toggleProjection()
        }
    }
}