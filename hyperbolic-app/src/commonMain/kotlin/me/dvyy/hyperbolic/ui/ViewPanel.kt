package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.system.comboBox
import me.dvyy.engine.ui.components.system.textField
import me.dvyy.engine.ui.components.foundation.text
import me.dvyy.engine.ui.theme.Themes
import me.dvyy.hyperbolic.editor.Viewport

private var text = "Test"

/** View settings (the projection switcher), laid out in the current container. */
fun GUI.viewControls(viewport: Viewport) {
    val projections = viewport.projections
    text("Theme")
    comboBox(listOf("Light", "Dark"), if (theme == Themes.light) 0 else 1, onSelected = { theme = if (theme == Themes.light) Themes.dark else Themes.light })
    text("Projection")
    comboBox(viewport.projectionNames, projections.indexOf(viewport.projection), onSelected = { viewport.setProjection(projections[it]) })

//    textField(text) { text = it }
}
