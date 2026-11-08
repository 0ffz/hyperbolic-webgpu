/*
This file is a derivative work of ImGUI (https://github.com/ocornut/imgui) and inherits its license:

The MIT License (MIT)

Copyright (c) 2014-2026 Omar Cornut

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
 */
/*
This file is a derivative work of Clay (https://github.com/nicbarker/clay) and inherits its license:

zlib/libpng license

Copyright (c) 2024 Nic Barker

This software is provided 'as-is', without any express or implied warranty.
In no event will the authors be held liable for any damages arising from the
use of this software.

Permission is granted to anyone to use this software for any purpose,
including commercial applications, and to alter it and redistribute it
freely, subject to the following restrictions:

    1. The origin of this software must not be misrepresented; you must not
    claim that you wrote the original software. If you use this software in a
    product, an acknowledgment in the product documentation would be
    appreciated but is not required.

    2. Altered source versions must be plainly marked as such, and must not
    be misrepresented as being the original software.

    3. This notice may not be removed or altered from any source
    distribution.
 */
package me.dvyy.engine.ui

import androidx.collection.MutableIntFloatMap
import androidx.collection.MutableIntIntMap
import androidx.collection.MutableObjectList
import io.ygdrasil.webgpu.Color
import me.dvyy.engine.Time
import me.dvyy.engine.core.InputState
import me.dvyy.engine.core.KeyPress
import me.dvyy.engine.core.text.Font
import me.dvyy.engine.ui.icons.Lucide
import me.dvyy.hyperbolic.model.geometry.Px
import me.dvyy.hyperbolic.model.geometry.Vec2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * A very simple immediate-mode UI system that emits directly to [UiQuad][me.dvyy.generated.shaders.UiQuad]s.
 * The full UI is evaluated every frame to avoid needing to track changes.
 *
 * Layout works like [Clay](https://github.com/nicbarker/clay): widgets declare a tree of [box]es with [Sizing]
 * rules, which [Layout] sizes and positions once the frame's tree is complete. Widgets still draw right away,
 * relative to their box, and [Canvas] moves the quads into place afterwards. Since a widget's final rect isn't
 * known while it's being declared, hovering and clicks are hit-tested against the previous frame's layout.
 *
 * A lot of this code is recreating logic from the excellent [Dear ImGUI](https://github.com/ocornut/imgui/),
 * we just can't use it directly because it's hard to compile for Wasm or JS with Kotlin.
 * Thus, much of this code is written with the help of an LLM, with instructions to base it on ImGUI,
 * which is why I've included the above copyright statement.
 */
class TinyGUI(val res: UiResources, val inputState: InputState) {
    val canvas = Canvas(res.primitiveQuadData)

    /** This frame's layout, and last frame's (finished) one for hit-testing, swapped each frame. */
    @PublishedApi
    internal var layout = Layout()
    private var lastLayout = Layout()

    /** Space between a framed widget's edge and its contents. */
    var padX = 4f
    var padY = 4f

    /** [padX]/[padY] as a [Padding]. */
    val framePadding get() = Padding.xy(padX, padY)

    /** Default gap between children of [row]s, [column]s and panels. */
    var itemSpacing = 4f

    /** Base colors, which every frame starts from. */
    var theme = Theme.dark
        set(value) {
            field = value
            value.colors.copyInto(colors)
        }

    /** This frame's colors, changed in a scope with [withColor] and [withStyle]. */
    @PublishedApi
    internal val colors = Theme.dark.colors.copyOf()

    fun color(slot: Col): Color = colors[slot.ordinal]

    /** Draws widgets in [block] with [slot] set to [color], like ImGui's PushStyleColor/PopStyleColor. */
    inline fun withColor(slot: Col, color: Color, block: () -> Unit) {
        val prev = colors[slot.ordinal]
        colors[slot.ordinal] = color
        try {
            block()
        } finally {
            colors[slot.ordinal] = prev
        }
    }

    /** Like [withColor] for several slots at once. Define [style] once and reuse it. */
    inline fun withStyle(style: Style, block: () -> Unit) {
        val prev = colors.copyOf()
        style.applyTo(colors)
        try {
            block()
        } finally {
            prev.copyInto(colors)
        }
    }

    /** Click received since the last frame, until a widget consumes it. */
    var clickPos: Vec2<Px>? = null

    fun withClick(position: Vec2<Px>) {
        clickPos = position
    }

    /** Widget currently being interacted with (e.g. a slider being dragged), kept across frames. 0 when none. */
    var activeId = 0

    /** True when the last frame's GUI was hovered or is being dragged, so the scene should ignore the mouse. */
    var wantsMouse = false
        private set

    /** Key presses since the last frame, for the focused [textField]. */
    private val keyPresses = MutableObjectList<KeyPress>()

    fun withKeyPress(press: KeyPress) {
        keyPresses += press
    }

    /** Text field being typed into, kept across frames. 0 when none. */
    var focusedId = 0
        private set

    /** True while a text field is focused, so the scene should ignore key presses (ImGui's WantCaptureKeyboard). */
    val wantsKeyboard get() = focusedId != 0

    // ---- Fonts ----

    /** Available after [prepare] returns true. */
    lateinit var fonts: Fonts
        private set

    /** Font and size used to measure and draw text, swapped with [withFont]. */
    lateinit var font: Font
    var fontSize = 20f

    /** Returns false while the font atlas is still loading, in which case nothing should be drawn. */
    fun prepare(): Boolean {
        val loaded = res.fonts.getOrNull() ?: return false
        if (!::fonts.isInitialized || loaded !== fonts) {
            fonts = loaded
            font = loaded.default
        }
        return true
    }

    /** Measures and draws text in [block] with [font] at [size], like ImGui's PushFont/PopFont. */
    inline fun withFont(font: Font, size: Float = fontSize, block: () -> Unit) {
        val prevFont = this.font
        val prevSize = fontSize
        this.font = font
        fontSize = size
        try {
            block()
        } finally {
            this.font = prevFont
            fontSize = prevSize
        }
    }

    fun textWidth(text: String) = canvas.textWidth(text, font, fontSize)
    val lineHeight get() = canvas.lineHeight(font, fontSize)

    /** Height of widgets with a frame around a line of text, e.g. buttons and drag fields. */
    val frameHeight get() = lineHeight + 2 * padY

    // ---- Element identity, like Clay's CLAY_ID macros ----

    @PublishedApi
    internal val idCounts = MutableIntIntMap()

    /**
     * Id for an element or widget named [label], like Clay's `CLAY_SID_LOCAL`: hashed with the id of the closest
     * enclosing box that has one (see [box]'s `id`), so e.g. two panels can each have an "x" field.
     * Clay seeds with the open element's id even when it only has a generated one (from its index among its siblings),
     * so we skip those to keep ids from shifting when siblings come and go.
     *
     * Clay reports two elements with the same id as an error, we instead number the repeats, like `CLAY_SIDI_LOCAL`.
     * The number depends on call order though, so give items of dynamic lists their own id, e.g.
     * `row(id = idFor(item.name)) { dragFloat("x", ...) }`, or the widgets after one that disappears take over its state.
     */
    fun idFor(label: String): Int {
        val scope = layout.currentScope
        val base = ElementIds.hashString(label, scope)
        val n = idCounts.getOrDefault(base, 0)
        idCounts[base] = n + 1
        return if (n == 0) base else ElementIds.hashStringWithOffset(label, n, scope)
    }

    /** Id for the [index]-th of several elements named [label], like Clay's `CLAY_SIDI_LOCAL`. Not numbered on repeats. */
    fun idFor(label: String, index: Int): Int = ElementIds.hashStringWithOffset(label, index, layout.currentScope)

    /** Id for the [index]-th child of element [parent] that has no name of its own, like Clay's generated ids. */
    fun childId(parent: Int, index: Int): Int = ElementIds.hashNumber(index, parent)

    // ---- Interaction, against the previous frame's layout ----

    /** Topmost widget under the cursor, regardless of [activeId]. 0 when none. */
    var hoveredId = 0
        private set

    /** Topmost widget under this frame's [clickPos]. 0 when none. */
    @PublishedApi
    internal var clickedId = 0

    /**
     * Topmost node with an id under [pos] in the last frame's layout, like the first of Clay's `pointerOverIds`.
     * Only the visible part of a node can be hit, e.g. not text scrolled out of a field.
     */
    private fun hitTest(pos: Vec2<Px>): Int {
        val px = pos.x.toFloat()
        val py = pos.y.toFloat()
        val l = lastLayout
        var top = Layout.NONE
        // Drawn on top: a higher ranked tree, or later in the same one
        for (n in 0 until l.count) {
            if (l.id[n] != 0 && l.contains(n, px, py) && (top == Layout.NONE || l.rank[n] >= l.rank[top])) top = n
        }
        return if (top == Layout.NONE) 0 else l.id[top]
    }

    /**
     * Where element [id] was last frame (0 if it wasn't drawn), like Clay's `Clay_GetElementData`.
     * For widgets that turn the mouse position into a value, since this frame's layout isn't known yet.
     */
    fun lastX(id: Int): Float = lastLayout.find(id).let { if (it == Layout.NONE) 0f else lastLayout.x[it] }
    fun lastY(id: Int): Float = lastLayout.find(id).let { if (it == Layout.NONE) 0f else lastLayout.y[it] }
    fun lastWidth(id: Int): Float = lastLayout.find(id).let { if (it == Layout.NONE) 0f else lastLayout.width[it] }

    /** True if the mouse is over widget [id] (and nothing on top of it), and no other widget is being dragged. */
    fun isHovered(id: Int) = activeId == 0 && hoveredId == id

    /**
     * True if this frame's click landed on widget [id], like Clay's `Clay_Hovered()` with a `PRESSED_THIS_FRAME` pointer.
     * Only the topmost widget is hit, so no other widget sees the same click.
     */
    fun clicked(id: Int): Boolean = activeId == 0 && clickPos != null && clickedId == id

    // ---- Layout ----

    @PublishedApi
    internal fun openNode(
        id: Int, width: Sizing, height: Sizing, direction: Direction,
        padding: Padding, gap: Float, alignX: Align, alignY: Align,
        color: Color, borderColor: Color, borderWidth: Float, radius: Float,
        floatAttach: Int = Layout.NONE, floatX: Float = 0f, floatY: Float = 0f,
        wrap: Boolean = false, floatAlignX: Align = Align.Start, floatAlignY: Align = Align.Start,
        clip: Boolean = false, scrollX: Float = 0f, scrollY: Float = 0f, zIndex: Int = 0,
    ): Int {
        val n = layout.open(
            id, width, height, direction == Direction.HORIZONTAL, padding, gap, alignX, alignY,
            floatAttach, floatX, floatY, wrap, floatAlignX.factor, floatAlignY.factor, clip, scrollX, scrollY, zIndex,
        )
        canvas.anchor = n
        // Drawn before the children, so it's their background
        canvas.fill(n, color, radius, borderColor, borderWidth)
        return n
    }

    @PublishedApi
    internal fun closeNode() {
        layout.close()
        canvas.anchor = layout.current
    }

    /**
     * Layout node containing [block], like Clay's `CLAY()` element or Compose's `Box`/`Row`/`Column`.
     * Children are laid out along [direction], [gap] apart (Clay's `childGap`), inside [padding], and
     * aligned by [alignX]/[alignY] in any leftover space (`childAlignment`). While in [block], drawing on [canvas]
     * is relative to this box. Returns the node's index.
     *
     * Give it an [id] (see [idFor]) to make it hit-testable, which also blocks clicks to things underneath, and to
     * scope the ids of widgets inside it.
     *
     * A horizontal box can [wrap] its children onto new lines (also [gap] apart) when they don't fit its width,
     * which only makes sense when that width comes from elsewhere, e.g. [Sizing.Grow]. Its children can't Grow.
     *
     * A box can [clip] whatever of its children falls outside it, and scroll them by [scrollX]/[scrollY]. Its
     * children then don't count towards its fit size, so give it a size from elsewhere.
     *
     * Like Clay's `floating`, a [floatAttach] other than [Layout.NONE] takes the box out of the flow and positions it
     * relative to that node ([Layout.PARENT] for its parent, [Layout.ROOT] for the screen): [floatAlignX]/[floatAlignY]
     * of the way across both, then moved by [floatX]/[floatY]. It's drawn on top of everything outside it (unless
     * another floating box has a higher [zIndex]), isn't clipped by its parent, and its Grow sizes are those of the
     * node it's attached to.
     */
    inline fun box(
        width: Sizing = Sizing.Fit, height: Sizing = Sizing.Fit,
        direction: Direction = Direction.HORIZONTAL,
        padding: Padding = Padding.None, gap: Float = 0f,
        alignX: Align = Align.Start, alignY: Align = Align.Start,
        color: Color = Colors.transparent, borderColor: Color = Colors.transparent,
        borderWidth: Float = 0f, radius: Float = 4f,
        id: Int = 0, wrap: Boolean = false,
        clip: Boolean = false, scrollX: Float = 0f, scrollY: Float = 0f,
        floatAttach: Int = Layout.NONE, floatX: Float = 0f, floatY: Float = 0f,
        floatAlignX: Align = Align.Start, floatAlignY: Align = Align.Start, zIndex: Int = 0,
        block: () -> Unit = {},
    ): Int {
        val n = openNode(
            id, width, height, direction, padding, gap, alignX, alignY, color, borderColor, borderWidth, radius,
            floatAttach, floatX, floatY, wrap, floatAlignX, floatAlignY, clip, scrollX, scrollY, zIndex,
        )
        try {
            block()
        } finally {
            closeNode()
        }
        return n
    }

    /** [box] laying children out left to right, vertically centered by default. */
    inline fun row(
        width: Sizing = Sizing.Fit, height: Sizing = Sizing.Fit, gap: Float = itemSpacing,
        alignX: Align = Align.Start, alignY: Align = Align.Center,
        padding: Padding = Padding.None, color: Color = Colors.transparent, id: Int = 0, wrap: Boolean = false,
        block: () -> Unit,
    ) = box(
        width, height, Direction.HORIZONTAL, padding, gap, alignX, alignY, color, id = id, wrap = wrap, block = block,
    )

    /** [box] laying children out top to bottom. */
    inline fun column(
        width: Sizing = Sizing.Fit, height: Sizing = Sizing.Fit, gap: Float = itemSpacing,
        alignX: Align = Align.Start, alignY: Align = Align.Start,
        padding: Padding = Padding.None, color: Color = Colors.transparent, id: Int = 0,
        block: () -> Unit,
    ) = box(
        width, height, Direction.VERTICAL, padding, gap, alignX, alignY, color, id = id, block = block,
    )

    /** Takes up all leftover space, e.g. to push the widgets after it to the end of a row. */
    fun spacer() = box(Sizing.Grow, Sizing.Grow)

    // ---- Drawing, relative to the current box ----

    fun drawRect(x: Float, y: Float, width: Float, height: Float, color: Color, borderColor: Color = color, borderWidth: Float = 0f) {
        canvas.rect(x, y, width, height, color, borderColor = borderColor, borderWidth = borderWidth)
    }

    fun drawText(x: Float, y: Float, text: String, textColor: Color = color(Col.Text)) =
        canvas.text(x, y, text, font, fontSize, textColor)

    fun drawText(pos: Vec2<Px>, text: String, textColor: Color = color(Col.Text)) =
        drawText(pos.x.toFloat(), pos.y.toFloat(), text, textColor)

    // ---- Widgets ----

    /** A line of text, at least [minWidth] wide and aligned within that by [alignX]. */
    fun text(text: String, minWidth: Float = 0f, alignX: Align = Align.Start, textColor: Color = color(Col.Text)): Int {
        val textWidth = textWidth(text)
        val width = if (minWidth > textWidth) minWidth else textWidth
        val n = openNode(
            0, Sizing.Fixed(width), Sizing.Fixed(lineHeight), Direction.HORIZONTAL, Padding.None, 0f,
            Align.Start, Align.Start, Colors.transparent, Colors.transparent, 0f, 0f,
        )
        drawText((width - textWidth) * alignX.factor, 0f, text, textColor)
        closeNode()
        return n
    }

    /**
     * Text broken onto new lines at spaces (or '\n') to fit [width], with each line aligned by [alignX].
     * A word wider than [width] gets a line to itself and makes the node wider.
     * [width] has to be [Sizing.Fixed], since the lines are broken while declaring.
     *
     * The width has to be known up front since we draw while declaring. Clay instead wraps text after its width
     * pass, so text can wrap to fit a Grow box. That's worth trying if this gets limiting, but it would mean
     * placing glyphs after layout rather than while declaring.
     */
    fun wrappedText(text: String, width: Sizing, alignX: Align = Align.Start, textColor: Color = color(Col.Text)): Int {
        require(width.kind == Sizing.FIXED) { "wrappedText needs a Fixed width, got $width" }
        val width = width.value
        // Measured first so the node's size is known when it's opened
        var widest = 0f
        val lines = forEachLine(text, width) { _, _, lineWidth -> if (lineWidth > widest) widest = lineWidth }
        val nodeWidth = if (widest > width) widest else width
        val n = openNode(
            0, Sizing.Fixed(nodeWidth), Sizing.Fixed(lines * lineHeight), Direction.HORIZONTAL, Padding.None, 0f,
            Align.Start, Align.Start, Colors.transparent, Colors.transparent, 0f, 0f,
        )
        var y = 0f
        forEachLine(text, width) { start, end, lineWidth ->
            canvas.text((nodeWidth - lineWidth) * alignX.factor, y, text, start, end, font, fontSize, textColor)
            y += lineHeight
        }
        closeNode()
        return n
    }

    /** Greedy word wrap: calls [block] with each line's range in [text] and width, and returns the number of lines. */
    private inline fun forEachLine(text: String, maxWidth: Float, block: (start: Int, end: Int, width: Float) -> Unit): Int {
        val space = textWidth(" ")
        var lines = 0
        var lineStart = 0
        var lineEnd = 0
        var lineWidth = 0f
        var empty = true
        var wordStart = 0
        while (true) {
            var wordEnd = wordStart
            while (wordEnd < text.length && text[wordEnd] != ' ' && text[wordEnd] != '\n') wordEnd++
            val wordWidth = canvas.textWidth(text, wordStart, wordEnd, font, fontSize)
            if (empty) {
                lineStart = wordStart
                lineWidth = wordWidth
            } else if (lineWidth + space + wordWidth > maxWidth) {
                block(lineStart, lineEnd, lineWidth)
                lines++
                lineStart = wordStart
                lineWidth = wordWidth
            } else lineWidth += space + wordWidth
            empty = false
            lineEnd = wordEnd
            if (wordEnd >= text.length) break
            if (text[wordEnd] == '\n') {
                block(lineStart, lineEnd, lineWidth)
                lines++
                empty = true
            }
            wordStart = wordEnd + 1
        }
        block(lineStart, lineEnd, lineWidth)
        return lines + 1
    }

    /** A plain filled rect, e.g. `rect(color(Col.Border), Sizing.Grow, Sizing.Fixed(2f))` as a divider. */
    fun rect(color: Color, width: Sizing, height: Sizing, borderColor: Color = color, borderWidth: Float = 0f) =
        box(width, height, color = color, borderColor = borderColor, borderWidth = borderWidth)

    inline fun button(text: String, onClick: () -> Unit) {
        val id = idFor(text)
        if (clicked(id)) onClick()
        val hovered = isHovered(id)
        box(
            padding = framePadding, id = id,
            color = color(if (hovered) Col.FieldHover else Col.Field),
            borderColor = color(Col.Border), borderWidth = if (hovered) 0f else 2f,
        ) { text(text) }
    }

    /** Checkbox followed by its label (both clickable): `checkbox("Enabled", enabled) { enabled = it }`. */
    inline fun checkbox(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
        val id = idFor(label)
        val newChecked = if (clicked(id)) !checked else checked
        if (newChecked != checked) onCheckedChange(newChecked)
        val hovered = isHovered(id)
        val side = lineHeight
        row(gap = padX, id = id) {
            box(
                Sizing.Fixed(side), Sizing.Fixed(side),
                color = color(Col.Surface), borderColor = color(Col.Border), borderWidth = 2f,
            ) {
                val mark = when {
                    newChecked -> color(if (hovered) Col.AccentHover else Col.Accent)
                    hovered -> color(Col.Field)
                    else -> Colors.transparent
                }
                drawRect(padX, padY, side - 2 * padX, side - 2 * padY, mark)
            }
            text(label)
        }
    }

    /** Open/closed state of [section]s (1 or 0), keyed by id since it has to survive between frames. */
    @PublishedApi
    internal val sectionsOpen = MutableIntIntMap()

    /**
     * Collapsible header (ImGui's CollapsingHeader), [block] only runs while it's open. Returns whether it's open.
     * Sections are identified by [label], so two sections shouldn't share one.
     */
    inline fun section(label: String, defaultOpen: Boolean = false, width: Sizing = Sizing.Fit(200f), block: () -> Unit): Boolean {
        val id = idFor(label)
        var open = sectionsOpen.getOrDefault(id, if (defaultOpen) 1 else 0) == 1
        if (clicked(id)) {
            open = !open
            sectionsOpen[id] = if (open) 1 else 0
        }
        box(
            width = width, padding = framePadding, id = id,
            color = color(if (isHovered(id)) Col.FieldHover else Col.Field),
        ) { text((if (open) "${Lucide.ChevronDown} " else "${Lucide.ChevronRight} ") + label) }
        // Indented, with an id to scope the ids inside it by the section
        if (open) column(padding = Padding(left = padX * 2), id = childId(id, 0), block = block)
        return open
    }

    /**
     * Horizontal slider: `slider("Speed", speed, 0f, 10f) { speed = it }`.
     * Widgets are identified by [label], so two sliders shouldn't share one.
     */
    inline fun slider(
        label: String, value: Float, min: Float = 0f, max: Float = 1f, width: Sizing = Sizing.Fixed(200f),
        onValueChange: (Float) -> Unit,
    ) {
        val id = idFor(label)
        val knobWidth = 12f
        var dragX = Float.NaN
        val click = clickPos
        if (click != null && clicked(id)) {
            activeId = id
            dragX = click.x.toFloat()
        } else if (activeId == id && inputState.isLeftClick) {
            dragX = inputState.cursorPos.x.toFloat()
        }
        // Press and release can land in the same frame, so release only after applying the click
        if (activeId == id && !inputState.isLeftClick) activeId = 0

        var newValue = value
        if (!dragX.isNaN()) {
            // This frame's position and width aren't known yet, so use last frame's
            val t = ((dragX - lastX(id) - knobWidth / 2) / (lastWidth(id) - knobWidth)).coerceIn(0f, 1f)
            newValue = min + t * (max - min)
            onValueChange(newValue)
        }

        val t = ((newValue - min) / (max - min)).coerceIn(0f, 1f)
        val highlighted = activeId == id || isHovered(id)
        // The knob sits after a spacer taking t of the width, minus the knob's own width, which the
        // padding on the right takes out of the inner width (the knob then overlaps it at t = 1)
        box(width, Sizing.Fixed(frameHeight), color = color(Col.Field), id = id, padding = Padding(right = knobWidth)) {
            box(Sizing.Percent(t), Sizing.Grow)
            box(Sizing.Fixed(knobWidth), Sizing.Grow, color = color(if (highlighted) Col.AccentHover else Col.Accent))
            drawText(padX, padY, "$label: ${round(newValue * 100) / 100}")
        }
    }

    /** Combo whose list is currently open, kept across frames. Only one can be open at a time. 0 when none. */
    private var openCombo = 0

    /**
     * Dropdown (ImGui's BeginCombo/Selectable), with [label] after the box: `combo("Projection", names, index) { index = it }`.
     * Widgets are identified by [label], so two combos shouldn't share one.
     *
     * The list floats below the box, so it's drawn on top of (and takes clicks from) everything else.
     * Any click closes it, clicks outside it still reach whatever they landed on.
     */
    fun combo(label: String, items: List<String>, selected: Int, width: Sizing = Sizing.Fixed(200f), onSelect: (Int) -> Unit) {
        val id = idFor(label)
        val listId = childId(id, 0)
        if (openCombo == id) {
            if (clickPos != null && activeId == 0) {
                for (i in items.indices) if (clickedId == childId(listId, i)) onSelect(i)
                openCombo = 0
            }
        } else if (clicked(id)) openCombo = id

        val open = openCombo == id
        val itemHeight = frameHeight
        row {
            box(
                width, Sizing.Fixed(itemHeight), padding = framePadding, alignY = Align.Center, id = id,
                color = color(if (isHovered(id) || open) Col.FieldHover else Col.Field),
                borderColor = color(if (open) Col.BorderActive else Col.Border), borderWidth = 2f,
            ) {
                text(items.getOrElse(selected) { "" })
                spacer()
                text((if (open) Lucide.ChevronUp else Lucide.ChevronDown).toString())
                if (open) box(
                    Sizing.Grow, direction = Direction.VERTICAL, id = listId,
                    color = color(Col.Surface), borderColor = color(Col.BorderActive), borderWidth = 1f,
                    floatAttach = Layout.PARENT, floatY = itemHeight, zIndex = Z_POPUP,
                ) {
                    for (i in items.indices) {
                        val itemId = childId(listId, i)
                        val fill = when {
                            isHovered(itemId) -> color(Col.FieldHover)
                            i == selected -> color(Col.Field)
                            else -> Colors.transparent
                        }
                        box(Sizing.Grow, Sizing.Fixed(itemHeight), padding = framePadding, color = fill, id = itemId) {
                            text(items[i])
                        }
                    }
                }
            }
            if (label.isNotEmpty()) text(label)
        }
    }

    @PublishedApi
    internal var dragStartX = 0.0

    @PublishedApi
    internal var dragStartValue = 0.0

    /**
     * Drag-able number box (ImGui's DragFloat): `dragFloat("X", x) { x = it }`.
     * Drag left/right to change the value by [speed] per pixel. The box is [width] wide (use [Sizing.Fit] to resize
     * as the number gains digits), with [label] after it (if any).
     * Widgets are identified by [label], so two drag fields shouldn't share one.
     */
    inline fun dragFloat(
        label: String, value: Float, speed: Float = 0.01f,
        min: Float = Float.NEGATIVE_INFINITY, max: Float = Float.POSITIVE_INFINITY, width: Sizing = Sizing.Fit,
        onValueChanged: (Float) -> Unit,
    ) {
        val id = idFor(label)
        val click = clickPos
        if (click != null && clicked(id)) {
            activeId = id
            dragStartX = click.x
            dragStartValue = value.toDouble()
            // Lock the cursor so dragging isn't stopped by the screen edges
            inputState.captureCursor(true)
        }
        if (activeId == id && inputState.isLeftClick) {
            onValueChanged((dragStartValue + (inputState.cursorPos.x - dragStartX) * speed).toFloat().coerceIn(min, max))
        }
        if (activeId == id && !inputState.isLeftClick) {
            activeId = 0
            inputState.captureCursor(false)
        }

        val highlighted = activeId == id || isHovered(id)
        row {
            box(
                width = width,
                padding = framePadding, alignX = Align.Center, id = id,
                color = color(if (highlighted) Col.FieldHover else Col.Field),
                borderColor = color(if (activeId == id) Col.BorderActive else Col.Border), borderWidth = 2f,
            ) { text((round(value * 100) / 100).toString()) }
            if (label.isNotEmpty()) text(label)
        }
    }

    // ---- Formatted text and text fields ----

    /** Reused for formatting text, valid until the next call that formats text. */
    private val textLayout = TextLayout()

    /** Lays out [text] with [formatter] in the current font, into a layout that's reused by the next call. */
    fun layoutText(text: String, formatter: TextFormatter = PlainText): TextLayout =
        textLayout.layout(text, formatter, font, fontSize)

    /** Read-only line of text formatted by [formatter], e.g. a parsed expression. */
    fun formattedText(text: String, formatter: TextFormatter, textColor: Color = color(Col.Text)): Int {
        val layout = layoutText(text, formatter)
        val n = openNode(
            0, Sizing.Fixed(layout.width), Sizing.Fixed(layout.height), Direction.HORIZONTAL, Padding.None, 0f,
            Align.Start, Align.Start, Colors.transparent, Colors.transparent, 0f, 0f,
        )
        layout.draw(canvas, 0f, layout.ascent, textColor)
        closeNode()
        return n
    }

    // State of the focused text field. Only one can be focused, so it's kept here rather than per field (like
    // ImGui's InputTextState). The selection is from anchor to cursor, as source indices.
    private var fieldCursor = 0
    private var fieldAnchor = 0
    private var fieldScroll = 0f
    private var fieldBlinkStart = 0.0

    /** Whether the focused field was declared this frame, so it can lose focus when it stops being drawn. */
    private var fieldSeen = false

    @PublishedApi
    internal var fieldSubmitted = false

    /**
     * Single-line text input: `textField("Expression", text) { text = it }`. Text that doesn't fit scrolls with the
     * caret and is clipped. Each glyph comes from [formatter], so e.g. a parser can color tokens or size brackets.
     * Click to focus and place the caret (drag to select), click elsewhere or press Escape to unfocus.
     * Enter calls [onSubmit]. Widgets are identified by [label], so two fields shouldn't share one.
     */
    inline fun textField(
        label: String, value: String, width: Sizing = Sizing.Grow,
        formatter: TextFormatter = PlainText, placeholder: String = "",
        onSubmit: () -> Unit = {},
        onChange: (String) -> Unit,
    ) {
        val edited = textFieldImpl(idFor(label), value, width, formatter, placeholder)
        if (edited !== value) onChange(edited)
        if (fieldSubmitted) {
            fieldSubmitted = false
            onSubmit()
        }
    }

    /** Handles input for and draws a text field, returning the edited text ([value] itself if unchanged). */
    @PublishedApi
    internal fun textFieldImpl(id: Int, value: String, width: Sizing, formatter: TextFormatter, placeholder: String): String {
        var text = value
        var layout = layoutText(text, formatter)
        // Mouse x as a caret position, against last frame's position since this frame's isn't known yet
        val textX = lastX(id) + padX - (if (focusedId == id) fieldScroll else 0f)

        val click = clickPos
        if (click != null && clicked(id)) {
            if (focusedId != id) {
                focusedId = id
                fieldScroll = 0f
            }
            fieldCursor = layout.indexAt(click.x.toFloat() - textX)
            fieldAnchor = fieldCursor
            // Held to select by dragging
            activeId = id
            fieldBlinkStart = Time.gameTime
        }
        if (activeId == id) {
            if (inputState.isLeftClick) fieldCursor = layout.indexAt(inputState.cursorPos.x.toFloat() - textX)
            else activeId = 0
        }

        val focused = focusedId == id
        if (focused) {
            fieldSeen = true
            // The text can change from elsewhere while focused
            fieldCursor = fieldCursor.coerceIn(0, text.length)
            fieldAnchor = fieldAnchor.coerceIn(0, text.length)
            for (i in 0 until keyPresses.size) {
                val edited = handleFieldKey(text, layout, keyPresses[i])
                if (edited !== text) {
                    text = edited
                    layout = layoutText(text, formatter)
                }
            }
            // NOTE: typed text is applied after all key presses, so their order within one frame is lost
            val typed = inputState.textInput
            if (typed.isNotEmpty()) {
                text = replaceSelection(text, typed.toString())
                layout = layoutText(text, formatter)
            }
            if (keyPresses.isNotEmpty() || typed.isNotEmpty()) fieldBlinkStart = Time.gameTime
            scrollToCaret(layout, lastWidth(id) - 2 * padX)
        }

        // Grows with tall glyphs (e.g. big brackets), but never shorter than a line of plain text
        val contentHeight = max(lineHeight, layout.height)
        val baseline = layout.ascent + (contentHeight - layout.height) / 2
        box(
            width, padding = framePadding, id = id,
            color = color(if (focused || isHovered(id)) Col.FieldHover else Col.Field),
            borderColor = color(if (focused) Col.BorderActive else Col.Border), borderWidth = 2f,
        ) {
            box(Sizing.Grow, Sizing.Fixed(contentHeight), clip = true, scrollX = if (focused) fieldScroll else 0f) {
                box(Sizing.Fixed(layout.width + CARET_WIDTH), Sizing.Fixed(contentHeight)) {
                    if (focused && fieldCursor != fieldAnchor) {
                        val from = layout.caretX[min(fieldCursor, fieldAnchor)]
                        val to = layout.caretX[max(fieldCursor, fieldAnchor)]
                        canvas.rect(from, 0f, to - from, contentHeight, color(Col.Selection), radius = 2f)
                    }
                    if (text.isEmpty() && !focused) drawText(0f, (contentHeight - lineHeight) / 2, placeholder, color(Col.Border))
                    else layout.draw(canvas, 0f, baseline, color(Col.Text))
                    // Blinks, but stays visible for a moment after any input
                    val blink = (Time.gameTime - fieldBlinkStart) % 1.0
                    if (focused && blink < 0.5) {
                        canvas.rect(layout.caretX[fieldCursor], 0f, CARET_WIDTH, contentHeight, color(Col.Text), radius = 0f)
                    }
                }
            }
        }
        return text
    }

    /** Scrolls the focused field so its caret is within [visibleWidth] (unknown, and so skipped, the first frame). */
    private fun scrollToCaret(layout: TextLayout, visibleWidth: Float) {
        if (visibleWidth <= 0f) return
        val caret = layout.caretX[fieldCursor]
        if (caret + CARET_WIDTH - fieldScroll > visibleWidth) fieldScroll = caret + CARET_WIDTH - visibleWidth
        if (caret < fieldScroll) fieldScroll = caret
        // Don't leave empty space at the end after deleting text
        fieldScroll = fieldScroll.coerceIn(0f, max(0f, layout.width + CARET_WIDTH - visibleWidth))
    }

    /** Applies [press] to the focused field, returning the edited text ([text] itself if unchanged). */
    private fun handleFieldKey(text: String, layout: TextLayout, press: KeyPress): String {
        val hasSelection = fieldCursor != fieldAnchor
        when (press.key) {
            "ArrowLeft", "ArrowRight" -> {
                val direction = if (press.key == "ArrowLeft") -1 else 1
                fieldCursor = when {
                    // Collapse the selection to the side we're moving towards
                    hasSelection && !press.shift ->
                        if (direction < 0) min(fieldCursor, fieldAnchor) else max(fieldCursor, fieldAnchor)
                    press.primary -> wordStop(text, layout, fieldCursor, direction)
                    else -> layout.nextStop(fieldCursor, direction)
                }
                if (!press.shift) fieldAnchor = fieldCursor
            }

            "Home", "End" -> {
                fieldCursor = if (press.key == "Home") 0 else text.length
                if (!press.shift) fieldAnchor = fieldCursor
            }

            "Backspace", "Delete" -> {
                if (!hasSelection) {
                    val direction = if (press.key == "Backspace") -1 else 1
                    fieldAnchor = if (press.primary) wordStop(text, layout, fieldCursor, direction)
                    else layout.nextStop(fieldCursor, direction)
                }
                return replaceSelection(text, "")
            }

            "a" -> if (press.primary) {
                fieldAnchor = 0
                fieldCursor = text.length
            }

            "Enter" -> fieldSubmitted = true
            "Escape" -> focusedId = 0
        }
        return text
    }

    /** Replaces the selection (or nothing, at the caret) with [inserted], leaving the caret after it. */
    private fun replaceSelection(text: String, inserted: String): String {
        val start = min(fieldCursor, fieldAnchor)
        val end = max(fieldCursor, fieldAnchor)
        fieldCursor = start + inserted.length
        fieldAnchor = fieldCursor
        if (start == end && inserted.isEmpty()) return text
        return text.replaceRange(start, end, inserted)
    }

    /** Caret stop at the end of the next word from [from] in [direction], skipping anything between words first. */
    private fun wordStop(text: String, layout: TextLayout, from: Int, direction: Int): Int {
        var i = from
        var inWord = false
        while (true) {
            val char = if (direction < 0) i - 1 else i
            if (char !in text.indices) break
            val isWord = text[char].isLetterOrDigit()
            if (inWord && !isWord) break
            inWord = inWord || isWord
            val next = layout.nextStop(i, direction)
            if (next == i) break
            i = next
        }
        return i
    }

    /** Positions of panels that have been dragged out of the layout by their header, kept across frames. */
    @PublishedApi
    internal val panelX = MutableIntFloatMap()

    @PublishedApi
    internal val panelY = MutableIntFloatMap()

    /** Where in the header a dragged panel was grabbed, so it doesn't jump to the mouse. */
    @PublishedApi
    internal var panelGrabX = 0f

    @PublishedApi
    internal var panelGrabY = 0f

    /** Widths of panels that have been resized, kept across frames. */
    @PublishedApi
    internal val panelWidth = MutableIntFloatMap()

    /**
     * Titled panel laid out with the other children of its parent, until it's dragged by its header.
     * From then on it floats at the dragged position and no longer takes up space in the layout.
     *
     * A [resizable] panel has a grip in its bottom-right corner to change its width, but never gets narrower than
     * its contents, so it's mostly useful for contents that [wrap][box] or Grow.
     *
     * A dragged panel floats above panels in the layout. Among floating panels, one declared later is drawn on top.
     */
    inline fun panel(name: String, minWidth: Float = 220f, resizable: Boolean = false, block: () -> Unit) {
        val id = idFor(name)
        val headerId = childId(id, 0)
        val gripId = childId(id, 1)
        if (activeId == gripId) {
            if (inputState.isLeftClick) panelWidth[id] = inputState.cursorPos.x.toFloat() - panelGrabX - lastX(id)
            else activeId = 0
        }
        // Moved before declaring so the panel doesn't lag a frame behind the mouse
        if (activeId == id) {
            if (inputState.isLeftClick) {
                panelX[id] = inputState.cursorPos.x.toFloat() - panelGrabX
                panelY[id] = inputState.cursorPos.y.toFloat() - panelGrabY
            } else activeId = 0
        }
        val click = clickPos
        if (click != null && clicked(headerId)) {
            activeId = id
            val x = lastX(id)
            val y = lastY(id)
            panelGrabX = click.x.toFloat() - x
            panelGrabY = click.y.toFloat() - y
            panelX[id] = x
            panelY[id] = y
        }
        if (click != null && clicked(gripId)) {
            activeId = gripId
            // Offset from the right edge, so the edge doesn't jump to the mouse
            panelGrabX = click.x.toFloat() - lastX(id) - lastWidth(id)
        }
        val floating = panelX.containsKey(id)
        val z = if (floating) Z_PANEL else 0
        openNode(
            id, Sizing.Fit(panelWidth.getOrDefault(id, minWidth).coerceAtLeast(0f)), Sizing.Fit, Direction.VERTICAL,
            Padding.None, 0f, Align.Start, Align.Start, color(Col.Surface), color(Col.Border), 1f, 4f,
            floatAttach = if (floating) Layout.ROOT else Layout.NONE,
            floatX = panelX.getOrDefault(id, 0f), floatY = panelY.getOrDefault(id, 0f), zIndex = z,
        )
        try {
            box(
                width = Sizing.Grow, padding = framePadding, id = headerId,
                color = color(if (activeId == id) Col.FieldActive else Col.Field),
            ) { text(name) }
            // The panel's id scopes the ids of widgets in it
            box(width = Sizing.Grow, direction = Direction.VERTICAL, padding = framePadding, gap = itemSpacing, block = block)
            if (resizable) {
                // Floats over the panel's bottom-right corner, without taking up space in it. As its own tree,
                // it's drawn above everything with the same z-index, so it gets the panel's to stay under later panels
                val size = 12f
                openNode(
                    gripId, Sizing.Fixed(size), Sizing.Fixed(size), Direction.HORIZONTAL, Padding.None, 0f,
                    Align.Start, Align.Start, Colors.transparent, Colors.transparent, 0f, 0f,
                    floatAttach = Layout.PARENT, floatAlignX = Align.End, floatAlignY = Align.End, zIndex = z,
                )
                val dot = color(if (activeId == gripId || isHovered(gripId)) Col.BorderActive else Col.Border)
                // Three dots making a triangle in the corner
                canvas.circle(size - 3f, size - 3f, 1.5f, dot)
                canvas.circle(size - 7f, size - 3f, 1.5f, dot)
                canvas.circle(size - 3f, size - 7f, 1.5f, dot)
                closeNode()
            }
        } finally {
            closeNode()
        }
    }

    // ---- Drag and drop: act on the last widget, like ImGui's BeginDragDropSource/Target ----

    /** Payload currently being dragged, kept until the mouse is released (cleared in [finish]). */
    var dragPayload: Any? = null
        private set
    private var dragLabel: String? = null

    /** Gives the last widget an id (if it doesn't have one) so it can be hit-tested, and returns it. */
    @PublishedApi
    internal fun lastItemId(label: String): Int {
        val n = layout.lastClosed
        val existing = layout.id[n]
        if (existing != 0) return existing
        val id = idFor(label)
        layout.setId(n, id)
        return id
    }

    /**
     * Makes the last widget draggable, carrying [payload] and showing [label] next to the cursor:
     * `text(name); dragSource(name, handle)`.
     */
    fun dragSource(label: String, payload: Any) {
        val id = lastItemId(label)
        if (clicked(id)) {
            // Being active blocks hover and clicks on other widgets, and makes the scene ignore the mouse
            activeId = id
            dragPayload = payload
            dragLabel = label
        }
    }

    /**
     * Makes the last widget accept dragged payloads of type [T], highlighting it while one hovers over it
     * and calling [onDrop] when it's released there: `text(slot); dropTarget<ShapeHandle> { slot = it }`.
     */
    inline fun <reified T : Any> dropTarget(onDrop: (T) -> Unit) {
        val n = layout.lastClosed
        val id = lastItemId("##dropTarget")
        val payload = dragPayload as? T ?: return
        // Not isHovered(), which is false while anything is active
        if (hoveredId != id) return
        // Drawn after the widget, so it's an outline on top
        canvas.fill(n, Colors.transparent, borderColor = color(Col.BorderActive), borderWidth = 2f)
        if (!inputState.isLeftClick) onDrop(payload)
    }

    // ---- Frame ----

    /** Builds this frame's GUI in [block], laid out in a root column of [width] x [height] (fitting its content if 0). */
    inline fun use(width: Float = 0f, height: Float = 0f, block: TinyGUI.() -> Unit) {
        if (!prepare()) {
            canvas.begin()
            return
        }
        begin(width, height)
        apply(block)
        finish()
    }

    fun begin(width: Float, height: Float) {
        // Last frame's layout is kept for hit-testing, and the one before that is reused for this frame
        val reused = lastLayout
        lastLayout = layout
        layout = reused
        canvas.begin()
        layout.begin(width, height, itemSpacing)
        canvas.anchor = Layout.ROOT
        theme.colors.copyInto(colors)
        idCounts.clear()
        hoveredId = hitTest(inputState.cursorPos)
        val click = clickPos
        clickedId = if (click != null) hitTest(click) else 0
        // Clicking anywhere but the focused field unfocuses it
        if (click != null && clickedId != focusedId) focusedId = 0
    }

    /**
     * This frame's click if it didn't land on the GUI, for the scene to handle (ImGui's !WantCaptureMouse).
     * Set in [finish], so read it after [use].
     */
    var unhandledClick: Vec2<Px>? = null
        private set

    fun finish() {
        dragLabel?.let { label ->
            val cursor = inputState.cursorPos
            openNode(
                0, Sizing.Fit, Sizing.Fit, Direction.HORIZONTAL, framePadding, 0f, Align.Start, Align.Start,
                color(Col.FieldActive), color(Col.FieldActive), 0f, 4f,
                floatAttach = Layout.ROOT, floatX = cursor.x.toFloat() + 12f, floatY = cursor.y.toFloat() + 12f,
                zIndex = Z_DRAG,
            )
            text(label)
            closeNode()
        }

        layout.end()
        canvas.resolve(layout)

        // Clicks on non-interactive parts of the GUI (panel backgrounds, text) still shouldn't reach the scene
        unhandledClick = clickPos.takeIf { clickedId == 0 && activeId == 0 }
        clickPos = null
        // Released here rather than in dragSource so drop targets see the payload on the release frame
        // regardless of draw order, and a source that stopped being drawn can't leave the drag stuck
        if (dragPayload != null && !inputState.isLeftClick) {
            dragPayload = null
            dragLabel = null
            activeId = 0
        }
        wantsMouse = hoveredId != 0 || activeId != 0
        if (!fieldSeen) focusedId = 0
        fieldSeen = false
        keyPresses.clear()
        inputState.textInput.clear()
    }

    companion object {
        const val CARET_WIDTH = 2f

        /** z-indices of floating boxes, higher is drawn on top. Everything else is at 0. */
        const val Z_PANEL = 1
        const val Z_POPUP = 2
        const val Z_DRAG = 3
    }
}
