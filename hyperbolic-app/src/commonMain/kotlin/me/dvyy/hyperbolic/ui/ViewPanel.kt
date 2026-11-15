package me.dvyy.hyperbolic.ui

import me.dvyy.engine.ui.Colors
import me.dvyy.engine.ui.FieldStyles
import me.dvyy.engine.ui.Fonts
import me.dvyy.engine.ui.TextFormatter
import me.dvyy.engine.ui.TextLayoutBuilder
import me.dvyy.engine.ui.TextStyle
import me.dvyy.engine.ui.TinyGUI
import me.dvyy.engine.ui.layout.GUI
import me.dvyy.engine.ui.style
import me.dvyy.hyperbolic.editor.Viewport

// TODO sample text field to try out text formatting, remove once expressions have their own
private var sampleText = "pi times a long piece of text"

/** View settings (the projection switcher), laid out in the current container. */
fun GUI.viewControls(viewport: Viewport) {
    val projections = viewport.projections
    //TODO combo dropdown
//    combo(
//        "Projection", projections.map { it.name }, projections.indexOf(viewport.projection),
//    ) { viewport.setProjection(projections[it]) }
//    withFont(fonts.math, size= 28f) {
//        withStyle(FieldStyles.transparent) {
//            repeat(10) {
//                textField("Sample", sampleText, formatter = GrowingLetters, placeholder = "Type here") { sampleText = it }
//            }
//        }
//    }
}

/**
 * Sample [TextFormatter]: every letter is drawn a little bigger than the one before, and "pi" is drawn as "π"
 * (which the caret skips over, try deleting it).
 */
private object GrowingLetters : TextFormatter {
    // Made once up front, since formatters run every frame
//    private val styles = Array(16) { TextStyle(scale = 1f + it * 0.05f) }

    override fun TextLayoutBuilder.format(text: String) {
        var letters = 0
        var i = 0
        while (i < text.length) {
//            val style = styles[letters.coerceAtMost(styles.lastIndex)]
            if (text.startsWith("pi", i)) {
                replace(i, i + 2, "π")
                i += 2
            } else {
                // `this.` since the `text` parameter would otherwise shadow the builder's text()
                this.text(i, i + 1)
                i++
            }
            if (text[i - 1].isLetter()) letters++
        }
    }
}
