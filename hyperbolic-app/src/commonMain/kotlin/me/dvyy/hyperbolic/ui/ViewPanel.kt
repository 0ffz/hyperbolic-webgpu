package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.components.textField
import me.dvyy.engine.ui.layout.GUI
import me.dvyy.engine.ui.theme.Themes
import me.dvyy.hyperbolic.editor.Viewport

/** View settings (the projection switcher), laid out in the current container. */
fun GUI.viewControls(viewport: Viewport) {
    val projections = viewport.projections
    text("Theme")
    comboBox(listOf("Light", "Dark"), if(theme == Themes.light) 0 else 1, onSelected = { theme = if(theme == Themes.light) Themes.dark else Themes.light})
    text("Projection")
    comboBox(viewport.projectionNames, projections.indexOf(viewport.projection), onSelected = { viewport.setProjection(projections[it]) })

    textField("According to all known laws of aviation, there is no way a bee should be able to fly. Its wings are too small to get its fat little body off the ground.", {})
}
