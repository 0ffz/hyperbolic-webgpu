package me.dvyy.engine.ui

import io.ygdrasil.webgpu.Color

/**
 * Semantic color slots widgets draw with (ImGui's ImGuiCol_), so widgets ask for a role and not a palette color.
 * Kept small on purpose: add a slot once a widget needs to differ from the existing ones.
 */
enum class Col {
    Text,
    /** Panels and popups. */
    Surface,
    Border,
    /** Border of the focused/active widget (open combo, dragged field, drop target). */
    BorderActive,
    /** Interactive widget fill: buttons, drag fields, headers and slider tracks. */
    Field,
    FieldHover,
    FieldActive,
    /** Slider grab, check mark. */
    Accent,
    AccentHover,
    /** Highlight behind selected text, drawn over the field's fill so it should be translucent. */
    Selection,
    Fill,
}

enum class Tokens {
    CornerRadius,
    Border
}

/** A partial set of [Col] overrides, applied with [TinyGUI.withStyle]. Define once, not per frame. */
class Style internal constructor(private val overrides: Array<Color?>) {
    internal fun applyTo(colors: Array<Color>) {
        for (i in overrides.indices) overrides[i]?.let { colors[i] = it }
    }

    internal fun colorOrNull(slot: Col) = overrides[slot.ordinal]
}

class StyleBuilder {
    internal val overrides = arrayOfNulls<Color>(Col.entries.size)
    internal val tokens = FloatArray(Tokens.entries.size)
    infix fun Col.set(color: Color) {
        overrides[ordinal] = color
    }
    infix fun Tokens.set(value: Float) {
        tokens[ordinal] = value
    }
}

fun style(block: StyleBuilder.() -> Unit) = Style(StyleBuilder().apply(block).overrides)

/** Every [Col] mapped to a color, the base the GUI resets to each frame. */
class Theme(style: Style) {
    internal val colors = Array(Col.entries.size) { i ->
        style.colorOrNull(Col.entries[i]) ?: error("Theme is missing ${Col.entries[i]}")
    }

    companion object {
        val dark = Theme(style {
            Col.Text set Tailwind.white
            Col.Surface set Colors.background
            Col.Border set Colors.backgroundBorder
            Col.BorderActive set Colors.primaryHover
            Col.Field set Colors.backgroundBorder
            Col.FieldHover set Colors.primaryDark
            Col.FieldActive set Colors.primaryLight
            Col.Accent set Colors.primary
            Col.AccentHover set Colors.primaryHover
            Col.Selection set Colors.selection
        })
    }
}

/** Drag fields that read as plain accent-colored text, with a faint highlight only while hovered or dragged. */
object FieldStyles {
    val inline = style {
        Col.Field set Colors.transparent
        Col.Border set Colors.transparent
        Col.BorderActive set Colors.transparent
        Col.FieldHover set Colors.backgroundBorder
        Col.FieldActive set Colors.backgroundBorder
    }

    val transparent = style {
        Col.Field set Colors.transparent
        Col.FieldHover set Colors.transparent
        Col.FieldActive set Colors.transparent
        Col.Border set Colors.transparent
    }
}

/** Button looks, e.g. `withStyle(ButtonStyles.primary) { button(...) }`. Buttons draw with the Field slots. */
object ButtonStyles {
    val primary = style {
        Col.Field set Colors.primary
        Col.FieldHover set Colors.primaryHover
        Col.Border set Colors.primaryDark
    }
    val gray = style {
        Col.FieldHover set Tailwind.zinc.s600
        Col.Border set Colors.background
    }

    val icon = style {
        Col.Field set Colors.transparent
        Col.FieldHover set Tailwind.zinc.s600
        Col.Border set Colors.transparent
    }
}

object SurfaceStyles {
    val lv0 = style {
        Col.Fill set Colors.primary
    }
}