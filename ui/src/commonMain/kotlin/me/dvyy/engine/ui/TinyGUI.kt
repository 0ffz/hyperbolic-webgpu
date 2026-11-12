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
package me.dvyy.engine.ui

import androidx.collection.MutableIntIntMap
import androidx.collection.MutableIntObjectMap
import io.ygdrasil.webgpu.Color
import me.dvyy.engine.Time
import me.dvyy.engine.core.InputState
import me.dvyy.engine.core.KeyPress
import me.dvyy.engine.math.Px
import me.dvyy.engine.math.Vec2
import me.dvyy.engine.ui.icons.Lucide
import me.dvyy.engine.ui.text.Font
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * A very simple immediate-mode UI system that emits directly to [UiQuad][me.dvyy.generated.shaders.UiQuad]s.
 * The full UI is evaluated every frame to avoid needing to track changes.
 *
 * Layout is [RectCut](https://halt.software/p/rectcut-for-dead-simple-ui-layouts): the current container is a
 * [Rect] plus a [Side], and each widget [place]s itself by cutting its size off that side. A widget's rect is
 * known the moment it's declared, so it handles input and draws right away, against this frame's positions.
 * Sizes flow down only: a container never asks its children how big they are.
 *
 * Overlapping things (panels, popups) are "windows". The window under the mouse is picked from last frame's
 * windows, and only widgets in that window can be hovered or clicked, like ImGui's HoveredWindow.
 *
 * Input (clicks, scrolling, key presses, typed text) is read from [inputState], which collects it between frames.
 *
 * Widgets that take a lambda are `inline` so the lambda doesn't allocate, and do their work in a non-inline
 * `...Impl` function that returns the new value. The wrapper then only calls the lambda when something changed,
 * which keeps the state the widgets use private.
 *
 * A lot of this code is recreating logic from the excellent [Dear ImGUI](https://github.com/ocornut/imgui/),
 * we just can't use it directly because it's hard to compile for Wasm or JS with Kotlin.
 * Thus, much of this code is written with the help of an LLM, with instructions to base it on ImGUI,
 * which is why I've included the above copyright statement.
 */
class TinyGUI(val res: UiResources, val inputState: InputState) {
    val canvas = Canvas(res.primitiveQuadData)

    /** Space between a framed widget's edge and its contents. */
    var padX = 4f
    var padY = 4f

    /** Default gap between things placed in a container. */
    var itemSpacing = 4f

    // ---- Colors ----

    /** Base colors, which every frame starts from. */
    var theme = Theme.dark

    /** This frame's colors, changed in a scope with [withColor] and [withStyle]. */
    private val colors = theme.colors.copyOf()

    /** Colors from before each [withStyle] still in progress, all of [colors] per call. */
    private val colorStack = ArrayList<Color>()

    fun color(slot: Col): Color = colors[slot.ordinal]

    /** Draws widgets in [block] with [slot] set to [color], like ImGui's PushStyleColor/PopStyleColor. */
    inline fun withColor(slot: Col, color: Color, block: () -> Unit) {
        val prev = setColor(slot, color)
        try {
            block()
        } finally {
            setColor(slot, prev)
        }
    }

    /** Sets [slot] to [color] and returns what it was. */
    @PublishedApi
    internal fun setColor(slot: Col, color: Color): Color {
        val prev = colors[slot.ordinal]
        colors[slot.ordinal] = color
        return prev
    }

    /** Like [withColor] for several slots at once. Define [style] once and reuse it. */
    inline fun withStyle(style: Style, block: () -> Unit) {
        pushStyle(style)
        try {
            block()
        } finally {
            popStyle()
        }
    }

    @PublishedApi
    internal fun pushStyle(style: Style) {
        for (color in colors) colorStack.add(color)
        style.applyTo(colors)
    }

    @PublishedApi
    internal fun popStyle() {
        for (i in colors.lastIndex downTo 0) colors[i] = colorStack.removeAt(colorStack.lastIndex)
    }

    // ---- Input ----

    /** This frame's left click ([InputState.leftPressPos]), null if there wasn't one. */
    var clickPos: Vec2<Px>? = null
        private set

    /** This frame's mouse wheel movement, until a [scroll] area uses it. */
    private var scrollDelta = 0f

    /**
     * Widget being held (e.g. a slider being dragged), which blocks every other widget. Set by [press], and released
     * in [finish] once the left button is up. 0 when none.
     */
    var activeId = 0
        private set

    /** Text field being typed into, kept across frames. 0 when none. */
    var focusedId = 0
        private set

    /** True when the last frame's GUI was hovered or is being dragged, so the scene should ignore the mouse. */
    var wantsMouse = false
        private set

    /** True while a text field is focused, so the scene should ignore key presses (ImGui's WantCaptureKeyboard). */
    val wantsKeyboard get() = focusedId != 0

    // ---- Fonts ----

    /** Available after [prepare] returns true. */
    lateinit var fonts: Fonts
        private set

    /** Font and size used to measure and draw text, swapped with [withFont]. Reset every frame. */
    lateinit var font: Font
    var fontSize = 20f

    /** Size [fontSize] starts at every frame, in [fonts]' default font. */
    var defaultFontSize = 20f

    /** Returns false while the font atlas is still loading, in which case nothing should be drawn. */
    fun prepare(): Boolean {
        fonts = res.fonts.getOrNull() ?: return false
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

    fun textWidth(text: String) = font.textWidth(text, fontSize)
    val lineHeight get() = font.lineHeight(fontSize)

    /** Height of widgets with a frame around a line of text, e.g. buttons and drag fields. */
    val frameHeight get() = lineHeight + 2 * padY

    // ---- Ids, for widgets that keep state between frames ----

    /** Id that [idFor] hashes labels with, so e.g. two panels can each have an "x" field. Set with [withId]. */
    @PublishedApi
    internal var scope = 0
    private val idCounts = MutableIntIntMap()

    /**
     * Id for a widget named [label] in the current [scope]. Repeats of a label get numbered, but that depends on
     * call order, so give items of dynamic lists their own scope: `withId(item.name) { dragFloat("x", ...) }`.
     * Only widgets with state (focus, dragging, open/closed) need ids, plain buttons don't.
     */
    fun idFor(label: String): Int {
        // FNV-1a
        var hash = scope xor -0x7ee3623b
        for (char in label) hash = (hash xor char.code) * 16777619
        val n = idCounts.getOrDefault(hash, 0)
        idCounts[hash] = n + 1
        return if (n == 0) nonZero(hash) else childId(hash, n)
    }

    /** Id for the [index]-th part of widget [parent], e.g. a panel's resize grip. */
    fun childId(parent: Int, index: Int): Int {
        var hash = (parent * 31 + index) * -0x61c88647
        hash = hash xor (hash ushr 15)
        return nonZero(hash)
    }

    private fun nonZero(hash: Int) = if (hash == 0) 1 else hash

    /** Scopes the ids of widgets in [block] by [id], like ImGui's PushID/PopID. */
    inline fun withId(id: Int, block: () -> Unit) {
        val prev = scope
        scope = id
        try {
            block()
        } finally {
            scope = prev
        }
    }

    inline fun withId(label: String, block: () -> Unit) = withId(idFor(label), block)

    // ---- Layout ----

    @PublishedApi
    internal class Container(val rect: Rect, var side: Side, val gap: Float)

    @PublishedApi
    internal val containers = ArrayList<Container>()

    @PublishedApi
    internal fun pushContainer(rect: Rect, side: Side, gap: Float) {
        containers += Container(rect, side, gap)
    }

    @PublishedApi
    internal fun popContainer() {
        containers.removeAt(containers.lastIndex)
    }

    /** Whole screen, the root container's rect at the start of the frame. */
    var screen = Rect(0f, 0f, 0f, 0f)
        private set

    /** Space left in the current container, e.g. to wrap text to its width. */
    val space: Rect get() = containers.last().rect

    /** Rect of the last thing [place]d (or row/column), e.g. for [dragSource]. Like ImGui's last item. */
    var item = Rect(0f, 0f, 0f, 0f)

    /**
     * Cuts a [width] x [height] slot off the current container's side and returns it. Only the size along that
     * side is used: across it, the slot takes the container's whole extent. [Rest] takes whatever is left.
     * A slot that doesn't fit keeps its size and sticks out of the container, which clips it (see [within]).
     */
    fun place(width: Float, height: Float): Rect {
        val c = containers.last()
        val size = if (c.side.horizontal) width else height
        // Rounded so text and edges stay on whole pixels
        val r = c.rect.cut(c.side, round(size))
        c.rect.cut(c.side, c.gap)
        check(r.width.isFinite() && r.height.isFinite()) { "Rest has no size inside a scroll area, give it a size" }
        item = r
        return r
    }

    /**
     * Lays out [block] inside [rect], placing things from [side] [gap] apart. Cuts shrink [rect], which is how
     * callers like [scroll] tell how much of it was used. Also the escape hatch for laying out inside any rect.
     *
     * Whatever doesn't fit in [rect] is clipped, so it's cut off at the edge rather than drawn over its neighbours.
     */
    inline fun within(rect: Rect, side: Side = Side.Top, gap: Float = itemSpacing, block: () -> Unit) {
        // Copied first, since cutting shrinks rect
        withClip(rect.copy()) {
            pushContainer(rect, side, gap)
            try {
                block()
            } finally {
                popContainer()
            }
        }
    }

    /** Places children left to right. In a row, give it a [width], since it would otherwise take the rest. */
    inline fun row(width: Float = Rest, height: Float = frameHeight, gap: Float = itemSpacing, block: () -> Unit) =
        container(width, height, Side.Left, gap, block)

    /** Places children top to bottom. In a column, give it a [height], since it would otherwise take the rest. */
    inline fun column(width: Float = Rest, height: Float = Rest, gap: Float = itemSpacing, block: () -> Unit) =
        container(width, height, Side.Top, gap, block)

    /** Places a [width] x [height] slot and lays out [block] in it from [side], like [row] and [column]. */
    inline fun container(width: Float, height: Float, side: Side, gap: Float = itemSpacing, block: () -> Unit) {
        val r = place(width, height)
        val bounds = r.copy()
        within(r, side, gap, block)
        // The container as a whole is the last item, rather than whatever was placed in it last
        item = bounds
    }

    /**
     * Places [block]'s widgets from the far side of the current container: the right of a row, the bottom of a column.
     * The first one placed is outermost. Place these before anything sized [Rest], which would take their space.
     */
    inline fun end(block: () -> Unit) {
        val c = containers.last()
        val side = c.side
        c.side = side.opposite
        try {
            block()
        } finally {
            c.side = side
        }
    }

    /** Moves the left edge of the current container in by [amount] for [block], like ImGui's Indent. */
    inline fun indent(amount: Float = 2 * padX, block: () -> Unit) {
        val rect = containers.last().rect
        rect.x0 += amount
        try {
            block()
        } finally {
            rect.x0 -= amount
        }
    }

    /** Cuts quads drawn in [block] (and hit-testing) off outside [rect], within the current clip. */
    inline fun withClip(rect: Rect, block: () -> Unit) {
        val prev = canvas.clip
        canvas.clip = prev.intersect(rect)
        try {
            block()
        } finally {
            canvas.clip = prev
        }
    }

    // ---- Windows and interaction ----

    /**
     * Something that's hit-tested as a whole, so things under it can't be hovered or clicked. Keeps [rect] itself
     * rather than a copy, so a window that only knows its size at the end (a [Fit] panel) can shrink it in place.
     */
    private class Window(val id: Int, val rect: Rect, val layer: Int)

    /** This frame's windows, and last frame's for hit-testing, swapped each frame. */
    private var windows = ArrayList<Window>()
    private var lastWindows = ArrayList<Window>()

    /** Window being declared, 0 for the screen itself. */
    @PublishedApi
    internal var currentWindow = 0

    /** Topmost window under the cursor / this frame's click, 0 when none. */
    private var hoveredWindow = 0
    private var clickedWindow = 0

    /** Topmost of last frame's windows at ([x], [y]): the highest layer, then the one declared last. */
    private fun windowAt(x: Float, y: Float): Int {
        var top: Window? = null
        for (w in lastWindows) if (w.rect.contains(x, y) && (top == null || w.layer >= top.layer)) top = w
        return top?.id ?: 0
    }

    @PublishedApi
    internal fun beginWindow(id: Int, rect: Rect, layer: Int) {
        windows += Window(id, rect, layer)
        currentWindow = id
        canvas.layer = layer
        // Windows aren't clipped by whatever they're declared in, so a popup isn't cut off by its panel
        canvas.clip = rect
    }

    /**
     * Lays out [block] in [rect] as window [id]: drawn on [layer] and on top of earlier windows on the same layer,
     * and blocking the mouse from what's below it. For popups, see [combo].
     */
    inline fun window(id: Int, rect: Rect, layer: Int, gap: Float = itemSpacing, block: () -> Unit) {
        val prevWindow = currentWindow
        val prevLayer = canvas.layer
        val prevClip = canvas.clip
        beginWindow(id, rect, layer)
        try {
            within(rect.copy(), Side.Top, gap, block)
        } finally {
            currentWindow = prevWindow
            canvas.layer = prevLayer
            canvas.clip = prevClip
        }
    }

    private fun inClip(x: Float, y: Float) = canvas.clip.contains(x, y)

    /** True if the mouse is over [r] in the current window, even while something is active (e.g. for drop targets). */
    fun mouseOver(r: Rect): Boolean {
        val x = inputState.cursorPos.x.toFloat()
        val y = inputState.cursorPos.y.toFloat()
        return currentWindow == hoveredWindow && r.contains(x, y) && inClip(x, y)
    }

    /** True if the mouse is over [r] and no widget is being dragged. */
    fun isHovered(r: Rect) = activeId == 0 && mouseOver(r)

    /** True if this frame's click landed on [r] in the current window, and no widget is being dragged. */
    fun clicked(r: Rect): Boolean {
        val click = clickPos ?: return false
        val x = click.x.toFloat()
        val y = click.y.toFloat()
        return activeId == 0 && currentWindow == clickedWindow && r.contains(x, y) && inClip(x, y)
    }

    /**
     * Makes [id] the [activeId] if this frame's click landed on [r], returning true if it did. It then stays active
     * (see [held]) until the left button is released, like ImGui's ButtonBehavior. For things that are dragged.
     */
    fun press(id: Int, r: Rect): Boolean {
        if (!clicked(r)) return false
        activeId = id
        return true
    }

    /**
     * True while [id] is active and the left button is down, e.g. to keep dragging a slider after its [press].
     * False on the frame it was pressed if the button was already released by then.
     */
    fun held(id: Int) = activeId == id && inputState.isLeftClick

    /** Widget that hid the cursor with [captureCursor], shown again once it's released. 0 when none. */
    private var captureId = 0

    /** Hides and locks the cursor while the active widget is held, so dragging isn't stopped by the screen edges. */
    fun captureCursor() {
        captureId = activeId
        inputState.captureCursor(true)
    }

    // ---- Drawing ----

    fun drawText(x: Float, y: Float, text: String, textColor: Color = color(Col.Text)) =
        canvas.text(x, y, text, font, fontSize, textColor)

    fun drawText(pos: Vec2<Px>, text: String, textColor: Color = color(Col.Text)) =
        drawText(pos.x.toFloat(), pos.y.toFloat(), text, textColor)

    /** Draws a line of [text] vertically centered in [r] and aligned in it by [alignX]. */
    fun drawText(r: Rect, text: String, alignX: Align = Align.Start, textColor: Color = color(Col.Text)) =
        drawText(
            round(r.x0 + (r.width - textWidth(text)) * alignX.factor), r.y0 + (r.height - lineHeight) / 2,
            text, textColor,
        )

    /**
     * Background of an interactive widget (ImGui's RenderFrame): [Col.Field], or [Col.FieldHover] while [hovered]
     * or [active], with a border that turns [Col.BorderActive] while [active] (focused, open or dragged).
     */
    fun drawFrame(r: Rect, hovered: Boolean, active: Boolean = false) = canvas.rect(
        r, color(if (hovered || active) Col.FieldHover else Col.Field),
        borderColor = color(if (active) Col.BorderActive else Col.Border), borderWidth = 2f,
    )

    // ---- Widgets ----

    /** A line of text, in a slot [width] wide and aligned within that by [alignX]. */
    fun text(text: String, width: Float = textWidth(text), alignX: Align = Align.Start, textColor: Color = color(Col.Text)): Rect {
        val r = place(width, lineHeight)
        drawText(r, text, alignX, textColor)
        return r
    }

    /**
     * Text broken onto new lines at spaces (or '\n') to fit [width], with each line aligned by [alignX].
     * A word wider than [width] gets a line to itself and overflows.
     */
    fun wrappedText(text: String, width: Float = space.width, alignX: Align = Align.Start, textColor: Color = color(Col.Text)): Rect {
        val r = place(width, wrappedTextHeight(text, width))
        var y = r.y0
        forEachLine(text, width) { start, end, lineWidth ->
            canvas.text(round(r.x0 + (r.width - lineWidth) * alignX.factor), y, text, start, end, font, fontSize, textColor)
            y += lineHeight
        }
        return r
    }

    /** Height [wrappedText] takes for [text] at [width], to size a container for it up front. */
    fun wrappedTextHeight(text: String, width: Float) = forEachLine(text, width) { _, _, _ -> } * lineHeight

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
            val wordWidth = font.textWidth(text, fontSize, wordStart, wordEnd)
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

    /** Thin line across the container, e.g. between list items. */
    fun divider(thickness: Float = 2f, lineColor: Color = color(Col.Border)) {
        canvas.rect(place(thickness, thickness), lineColor, radius = 0f)
    }

    /** Button with [text] on it: `button("Undo") { construction.undo() }`. */
    inline fun button(text: String, width: Float = textWidth(text) + 2 * padX, onClick: () -> Unit) {
        if (buttonImpl(text, width)) onClick()
    }

    /** Draws a button, returning whether it was clicked. */
    @PublishedApi
    internal fun buttonImpl(text: String, width: Float): Boolean {
        val r = place(width, frameHeight)
        drawFrame(r, isHovered(r))
        drawText(r, text, Align.Center)
        return clicked(r)
    }

    /** Checkbox followed by its label (both clickable): `checkbox("Enabled", enabled) { enabled = it }`. */
    inline fun checkbox(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
        if (checkboxImpl(label, checked)) onCheckedChange(!checked)
    }

    /** Draws a checkbox, returning whether it was clicked, which toggles it. */
    @PublishedApi
    internal fun checkboxImpl(label: String, checked: Boolean): Boolean {
        val side = lineHeight
        val r = place(side + padX + textWidth(label), frameHeight)
        val toggled = clicked(r)
        val newChecked = checked != toggled
        val hovered = isHovered(r)
        val box = Rect(r.x0, r.y0 + (r.height - side) / 2, r.x0 + side, r.y0 + (r.height + side) / 2)
        canvas.rect(box, color(Col.Surface), borderColor = color(Col.Border), borderWidth = 2f)
        val mark = when {
            newChecked -> color(if (hovered) Col.AccentHover else Col.Accent)
            hovered -> color(Col.Field)
            else -> Colors.transparent
        }
        canvas.rect(box.inset(padX, padY), mark)
        drawText(r.copy(x0 = box.x1 + padX), label)
        return toggled
    }

    /** Open/closed state of [section]s (1 or 0), keyed by id since it has to survive between frames. */
    private val sectionsOpen = MutableIntIntMap()

    /**
     * Collapsible header (ImGui's CollapsingHeader), [block] runs indented below it while it's open, in the same
     * container. Returns whether it's open. Sections are identified by [label], so two shouldn't share one.
     */
    inline fun section(label: String, defaultOpen: Boolean = false, width: Float = Rest, block: () -> Unit): Boolean {
        val id = sectionHeader(label, defaultOpen, width)
        if (id != 0) withId(id) { indent(block = block) }
        return id != 0
    }

    /** Draws a [section]'s header, returning the section's id while it's open, or 0 while it's closed. */
    @PublishedApi
    internal fun sectionHeader(label: String, defaultOpen: Boolean, width: Float): Int {
        val id = idFor(label)
        var open = sectionsOpen.getOrDefault(id, if (defaultOpen) 1 else 0) == 1
        val r = place(width, frameHeight)
        if (clicked(r)) {
            open = !open
            sectionsOpen[id] = if (open) 1 else 0
        }
        drawFrame(r, isHovered(r))
        drawText(r.inset(padX, 0f), (if (open) "${Lucide.ChevronDown} " else "${Lucide.ChevronRight} ") + label)
        return if (open) id else 0
    }

    /** Places a [width] wide field with [label] after it (if any), and returns the field's rect. */
    fun placeWithLabel(width: Float, label: String): Rect {
        val labelWidth = if (label.isEmpty()) 0f else itemSpacing + textWidth(label)
        val slot = place(width + labelWidth, frameHeight)
        if (label.isNotEmpty()) drawText(slot.copy(x0 = slot.x0 + width + itemSpacing), label)
        return slot.copy(x1 = slot.x0 + width)
    }

    /**
     * Horizontal slider: `slider("Speed", speed, 0f, 10f) { speed = it }`.
     * Widgets are identified by [label], so two sliders shouldn't share one.
     */
    inline fun slider(
        label: String, value: Float, min: Float = 0f, max: Float = 1f, width: Float = 200f,
        onValueChange: (Float) -> Unit,
    ) {
        val newValue = sliderImpl(label, value, min, max, width)
        if (newValue != value) onValueChange(newValue)
    }

    /** Handles input for and draws a slider, returning its new value. */
    @PublishedApi
    internal fun sliderImpl(label: String, value: Float, min: Float, max: Float, width: Float): Float {
        val id = idFor(label)
        val r = place(width, frameHeight)
        val knobWidth = 12f
        val click = clickPos
        val pressed = click != null && press(id, r)
        val dragX = when {
            held(id) -> inputState.cursorPos.x.toFloat()
            // Pressed and released since the last frame, so it still jumps to the click
            pressed && click != null -> click.x.toFloat()
            else -> Float.NaN
        }
        val newValue =
            if (dragX.isNaN()) value
            else min + ((dragX - r.x0 - knobWidth / 2) / (r.width - knobWidth)).coerceIn(0f, 1f) * (max - min)

        val t = ((newValue - min) / (max - min)).coerceIn(0f, 1f)
        val highlighted = activeId == id || isHovered(r)
        canvas.rect(r, color(Col.Field))
        val knobX = r.x0 + t * (r.width - knobWidth)
        canvas.rect(knobX, r.y0, knobWidth, r.height, color(if (highlighted) Col.AccentHover else Col.Accent))
        drawText(r.inset(padX, 0f), "$label: ${formatNumber(newValue)}")
        return newValue
    }

    /** Combo whose list is currently open, kept across frames. Only one can be open at a time. 0 when none. */
    private var openCombo = 0

    /**
     * Dropdown (ImGui's BeginCombo/Selectable), with [label] after the box: `combo("Projection", names, index) { index = it }`.
     * Widgets are identified by [label], so two combos shouldn't share one.
     *
     * The list is a window below the box, so it's drawn on top of (and takes clicks from) everything else.
     * Any click closes it, clicks outside it still reach whatever they landed on.
     */
    inline fun combo(label: String, items: List<String>, selected: Int, width: Float = 200f, onSelect: (Int) -> Unit) {
        val newSelected = comboImpl(label, items, selected, width)
        if (newSelected != selected) onSelect(newSelected)
    }

    /** Handles input for and draws a combo, returning the newly selected index ([selected] if unchanged). */
    @PublishedApi
    internal fun comboImpl(label: String, items: List<String>, selected: Int, width: Float): Int {
        val id = idFor(label)
        val r = placeWithLabel(width, label)
        val wasOpen = openCombo == id
        if (!wasOpen && clicked(r)) openCombo = id
        val open = openCombo == id

        drawFrame(r, isHovered(r), active = open)
        val inner = r.inset(padX, 0f)
        drawText(inner, items.getOrElse(selected) { "" })
        drawText(inner, (if (open) Lucide.ChevronUp else Lucide.ChevronDown).toString(), Align.End)

        var newSelected = selected
        if (open) {
            val itemHeight = frameHeight
            val list = Rect(r.x0, r.y1, r.x1, r.y1 + items.size * itemHeight)
            window(childId(id, 0), list, Z_POPUP, gap = 0f) {
                canvas.rect(list, color(Col.Surface), borderColor = color(Col.BorderActive), borderWidth = 1f)
                for (i in items.indices) {
                    val itemRect = place(Rest, itemHeight)
                    if (clicked(itemRect)) newSelected = i
                    val fill = when {
                        isHovered(itemRect) -> color(Col.FieldHover)
                        i == selected -> color(Col.Field)
                        else -> Colors.transparent
                    }
                    canvas.rect(itemRect, fill)
                    drawText(itemRect.inset(padX, 0f), items[i])
                }
            }
        }
        // Closed after handling the list, so a click on an item selects it first
        if (wasOpen && clickPos != null && activeId == 0) openCombo = 0
        return newSelected
    }

    /** Where the [dragFloat] being dragged was pressed, and its value then. */
    private var dragStartX = 0.0
    private var dragStartValue = 0.0

    fun formatNumber(value: Float) = (round(value * 100) / 100).toString()

    /**
     * Drag-able number box (ImGui's DragFloat): `dragFloat("X", x) { x = it }`.
     * Drag left/right to change the value by [speed] per pixel. The box is [width] wide (by default fitting the
     * number), with [label] after it (if any). Widgets are identified by [label], so two shouldn't share one.
     */
    inline fun dragFloat(
        label: String, value: Float, speed: Float = 0.01f,
        min: Float = Float.NEGATIVE_INFINITY, max: Float = Float.POSITIVE_INFINITY,
        width: Float = textWidth(formatNumber(value)) + 2 * padX,
        onValueChanged: (Float) -> Unit,
    ) {
        val newValue = dragFloatImpl(label, value, speed, min, max, width)
        if (newValue != value) onValueChanged(newValue)
    }

    /** Handles input for and draws a drag field, returning its new value. */
    @PublishedApi
    internal fun dragFloatImpl(label: String, value: Float, speed: Float, min: Float, max: Float, width: Float): Float {
        val id = idFor(label)
        val r = placeWithLabel(width, label)
        val click = clickPos
        if (click != null && press(id, r)) {
            dragStartX = click.x
            dragStartValue = value.toDouble()
            captureCursor()
        }
        val newValue =
            if (held(id)) (dragStartValue + (inputState.cursorPos.x - dragStartX) * speed).toFloat().coerceIn(min, max)
            else value

        drawFrame(r, isHovered(r), active = activeId == id)
        drawText(r, formatNumber(newValue), Align.Center)
        return newValue
    }

    // ---- Scrolling ----

    @PublishedApi
    internal class ScrollState {
        var offset = 0f

        /** Furthest it could scroll last frame, to clamp to before this frame's content is known. */
        var max = 0f
    }

    private val scrolls = MutableIntObjectMap<ScrollState>()

    /**
     * Column of [height] whose contents scroll vertically with the mouse wheel, clipped to it.
     * Inside, there's no bottom to the space, so nothing in it can be sized [Rest] along the column.
     */
    inline fun scroll(label: String, height: Float = Rest, block: () -> Unit) {
        val id = idFor(label)
        val area = place(Rest, height)
        val state = beginScroll(id, area)
        val content = Rect(area.x0, area.y0 - state.offset, area.x1 - SCROLLBAR_WIDTH - itemSpacing, Float.POSITIVE_INFINITY)
        val top = content.y0
        withClip(area) { within(content, Side.Top, block = block) }
        // However far the cuts got is the content's height, no need to measure it beforehand
        endScroll(state, area, contentHeight = max(0f, content.y0 - top - itemSpacing))
    }

    @PublishedApi
    internal fun beginScroll(id: Int, area: Rect): ScrollState {
        val state = scrolls.getOrPut(id) { ScrollState() }
        if (scrollDelta != 0f && mouseOver(area)) {
            state.offset -= scrollDelta * SCROLL_SPEED
            scrollDelta = 0f
        }
        state.offset = round(state.offset.coerceIn(0f, state.max))
        return state
    }

    @PublishedApi
    internal fun endScroll(state: ScrollState, area: Rect, contentHeight: Float) {
        state.max = max(0f, contentHeight - area.height)
        state.offset = state.offset.coerceIn(0f, state.max)
        if (state.max == 0f) return
        val thumbHeight = area.height * area.height / contentHeight
        val thumbY = area.y0 + (area.height - thumbHeight) * state.offset / state.max
        canvas.rect(area.x1 - SCROLLBAR_WIDTH, thumbY, SCROLLBAR_WIDTH, thumbHeight, color(Col.Border), radius = SCROLLBAR_WIDTH / 2)
    }

    // ---- Formatted text and text fields ----

    /** Reused for formatting text, valid until the next call that formats text. */
    private val textLayout = TextLayout()

    /** Lays out [text] with [formatter] in the current font, into a layout that's reused by the next call. */
    fun layoutText(text: String, formatter: TextFormatter = PlainText): TextLayout =
        textLayout.layout(text, formatter, font, fontSize)

    /** Read-only line of text formatted by [formatter], e.g. a parsed expression. */
    fun formattedText(text: String, formatter: TextFormatter, textColor: Color = color(Col.Text)): Rect {
        val layout = layoutText(text, formatter)
        val r = place(layout.width, layout.height)
        layout.draw(canvas, r.x0, r.y0 + (r.height - layout.height) / 2 + layout.ascent, textColor)
        return r
    }

    // State of the focused text field. Only one can be focused, so it's kept here rather than per field (like
    // ImGui's InputTextState). The selection is from anchor to cursor, as source indices.
    private var fieldCursor = 0
    private var fieldAnchor = 0
    private var fieldScroll = 0f
    private var fieldBlinkStart = 0.0

    /** Whether the focused field was declared this frame, so it can lose focus when it stops being drawn. */
    private var fieldSeen = false

    /** Whether Enter was pressed in the focused field, until [takeSubmit] reads it. */
    private var fieldSubmitted = false

    /**
     * Single-line text input: `textField("Expression", text) { text = it }`. Text that doesn't fit scrolls with the
     * caret and is clipped. Each glyph comes from [formatter], so e.g. a parser can color tokens or size brackets.
     * Click to focus and place the caret (drag to select), click elsewhere or press Escape to unfocus.
     * Enter calls [onSubmit]. Widgets are identified by [label], so two fields shouldn't share one.
     */
    inline fun textField(
        label: String, value: String, width: Float = Rest,
        formatter: TextFormatter = PlainText, placeholder: String = "",
        onSubmit: () -> Unit = {},
        onChange: (String) -> Unit,
    ) {
        val edited = textFieldImpl(label, value, width, formatter, placeholder)
        if (edited !== value) onChange(edited)
        if (takeSubmit()) onSubmit()
    }

    /** True once after Enter was pressed in the focused field. */
    @PublishedApi
    internal fun takeSubmit(): Boolean {
        val submitted = fieldSubmitted
        fieldSubmitted = false
        return submitted
    }

    /** Handles input for and draws a text field, returning the edited text ([value] itself if unchanged). */
    @PublishedApi
    internal fun textFieldImpl(label: String, value: String, width: Float, formatter: TextFormatter, placeholder: String): String {
        val id = idFor(label)
        var text = value
        var layout = layoutText(text, formatter)
        // Grows with tall glyphs (e.g. big brackets), but never shorter than a line of plain text
        val contentHeight = max(lineHeight, layout.height)
        val r = place(width, contentHeight + 2 * padY)
        val inner = r.inset(padX, padY)
        // Mouse x as a caret position
        val textX = inner.x0 - (if (focusedId == id) fieldScroll else 0f)

        val click = clickPos
        if (click != null && press(id, r)) {
            if (focusedId != id) {
                focusedId = id
                fieldScroll = 0f
            }
            fieldCursor = layout.indexAt(click.x.toFloat() - textX)
            fieldAnchor = fieldCursor
            fieldBlinkStart = Time.gameTime
        } else if (click != null && focusedId == id) {
            // Clicking anywhere else unfocuses
            focusedId = 0
        }
        // Held to select by dragging
        if (held(id)) fieldCursor = layout.indexAt(inputState.cursorPos.x.toFloat() - textX)

        val focused = focusedId == id
        if (focused) {
            fieldSeen = true
            // The text can change from elsewhere while focused
            fieldCursor = fieldCursor.coerceIn(0, text.length)
            fieldAnchor = fieldAnchor.coerceIn(0, text.length)
            val presses = inputState.keyPresses
            for (i in 0 until presses.size) {
                val edited = handleFieldKey(text, layout, presses[i])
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
            if (presses.isNotEmpty() || typed.isNotEmpty()) fieldBlinkStart = Time.gameTime
            scrollToCaret(layout, inner.width)
        }

        drawFrame(r, isHovered(r), active = focused)
        withClip(inner) {
            val x = inner.x0 - (if (focused) fieldScroll else 0f)
            // Centered, since in a row the field is as tall as the row
            val y = round(inner.y0 + (inner.height - contentHeight) / 2)
            if (focused && fieldCursor != fieldAnchor) {
                val from = layout.caretX[min(fieldCursor, fieldAnchor)]
                val to = layout.caretX[max(fieldCursor, fieldAnchor)]
                canvas.rect(x + from, y, to - from, contentHeight, color(Col.Selection), radius = 2f)
            }
            if (text.isEmpty() && !focused) drawText(x, y + (contentHeight - lineHeight) / 2, placeholder, color(Col.Border))
            else layout.draw(canvas, x, y + layout.ascent + (contentHeight - layout.height) / 2, color(Col.Text))
            // Blinks, but stays visible for a moment after any input
            val blink = (Time.gameTime - fieldBlinkStart) % 1.0
            if (focused && blink < 0.5) {
                canvas.rect(x + layout.caretX[fieldCursor], y, CARET_WIDTH, contentHeight, color(Col.Text), radius = 0f)
            }
        }
        return text
    }

    /** Scrolls the focused field so its caret is within [visibleWidth]. */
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

    // ---- Panels ----

    /** A panel's position and size, kept across frames. */
    @PublishedApi
    internal class PanelState(val id: Int, val gripId: Int, val rightEdgeId: Int, val bottomEdgeId: Int) {
        /** Set once it's been dragged out of the layout by its header, from then on it's at ([x], [y]). */
        var floating = false
        var x = 0f
        var y = 0f

        /** Size the user resized it to, NaN until then. */
        var width = Float.NaN
        var height = Float.NaN

        // This frame
        var rect = Rect(0f, 0f, 0f, 0f)
        var fit = false
        var background = -1
    }

    private val panels = MutableIntObjectMap<PanelState>()

    /** Where in the header (or from the bottom-right corner) a panel was grabbed, so it doesn't jump to the mouse. */
    private var grabX = 0f
    private var grabY = 0f

    /**
     * Titled panel, placed in the current container like any widget until it's dragged by its header.
     * From then on it floats at the dragged position on top of the rest, and no longer takes up space.
     *
     * [height] can be [Fit], to be as tall as its contents: those are laid out first, and the panel takes
     * however much room they used. [resize] picks which of its edges can be dragged to resize it
     * (see [PanelResize]), after which it keeps the size it was dragged to. Contents are clipped to the panel.
     *
     * A panel without a [header] has no title, and one that isn't [movable] stays docked in its container
     * (without a header, there's nothing to drag it by either).
     */
    inline fun panel(
        name: String,
        width: Float = 220f,
        height: Float = Fit,
        resize: PanelResize = PanelResize.Both,
        movable: Boolean = true,
        header: Boolean = true,
        block: () -> Unit,
    ) {
        val p = beginPanel(name, width, height)
        val rect = p.rect
        window(p.id, rect, if (p.floating) Z_PANEL else canvas.layer, gap = 0f) {
            val body = panelHeader(p, name, header, movable)
            val bodyTop = body.y0
            withId(p.id) { within(body, block = block) }
            // Cuts moved the body's top down to below the last thing in it
            endPanel(p, bodyTop, contentBottom = body.y0, resize)
        }
        // Takes up its room in the container only now, since a Fit panel's height wasn't known before
        if (!p.floating) place(rect.width, rect.height)
    }

    /** Moves or resizes panel [name] while it's being dragged, and works out its rect for this frame. */
    @PublishedApi
    internal fun beginPanel(name: String, width: Float, height: Float): PanelState {
        val id = idFor(name)
        val p = panels.getOrPut(id) { PanelState(id, childId(id, 0), childId(id, 1), childId(id, 2)) }
        val cursorX = inputState.cursorPos.x.toFloat()
        val cursorY = inputState.cursorPos.y.toFloat()
        // Moved before laying out so the panel doesn't lag a frame behind the mouse
        if (held(id)) {
            p.x = cursorX - grabX
            p.y = cursorY - grabY
        }
        val space = space
        val x0 = if (p.floating) p.x else space.x0
        val y0 = if (p.floating) p.y else space.y0
        // grabX/Y are the offset from the dragged edge, so it doesn't jump to the mouse
        if (held(p.gripId) || held(p.rightEdgeId)) p.width = max(MIN_PANEL_SIZE, cursorX - grabX - x0)
        if (held(p.gripId) || held(p.bottomEdgeId)) p.height = max(MIN_PANEL_SIZE, cursorY - grabY - y0)

        val w = if (p.width.isNaN()) width else p.width
        val h = if (p.height.isNaN()) height else p.height
        p.fit = h.isNaN()
        // Docked panels stay in their container, floating ones can go anywhere
        val maxX = if (p.floating) x0 + w else space.x1
        val maxY = if (p.floating) y0 + screen.height else space.y1
        p.rect = Rect(x0, y0, min(x0 + w, maxX), if (p.fit) maxY else min(y0 + h, maxY))
        return p
    }

    /**
     * Draws a panel's background and, if it [hasHeader], its header (which drags it when [movable]).
     * Returns the rect left for its contents.
     */
    @PublishedApi
    internal fun panelHeader(p: PanelState, name: String, hasHeader: Boolean, movable: Boolean): Rect {
        val rect = p.rect
        // Drawn now so it's behind the contents, and resized in endPanel once a Fit panel knows its height
        p.background = canvas.rect(rect, color(Col.Surface), borderColor = color(Col.Border), borderWidth = 1f)
        if (!hasHeader) return space.inset(padX, padY)
        val header = place(Rest, frameHeight)
        val click = clickPos
        if (movable && click != null && press(p.id, header)) {
            grabX = click.x.toFloat() - rect.x0
            grabY = click.y.toFloat() - rect.y0
            p.floating = true
            p.x = rect.x0
            p.y = rect.y0
            p.width = rect.width
            if (!p.fit) p.height = rect.height
        }
        canvas.rect(header, color(if (activeId == p.id) Col.FieldActive else Col.Field))
        drawText(header.inset(padX, 0f), name)
        return space.inset(padX, padY)
    }

    /**
     * Fits a [Fit] panel's height to its contents, which went from [bodyTop] to [contentBottom] (plus a gap),
     * and handles the edges and grip that [resize] it.
     */
    @PublishedApi
    internal fun endPanel(p: PanelState, bodyTop: Float, contentBottom: Float, resize: PanelResize) {
        val rect = p.rect
        if (p.fit) {
            // Minus the gap after the last thing placed, if anything was
            val bottom = if (contentBottom > bodyTop) contentBottom - itemSpacing else bodyTop
            // Also shrinks the window registered for this panel, which hit-tests with this same rect
            rect.y1 = bottom + padY
        }
        canvas.setRect(p.background, rect)

        // Grip first, so it wins over the edges in the corner
        if (resize == PanelResize.Both) resizeGrip(p, rect)
        // Edges are the padding around the body, so they don't cover any of the contents
        if (resize.width) {
            val edge = Rect(rect.x1 - padX, rect.y0, rect.x1, rect.y1)
            resizeEdge(p.rightEdgeId, edge, Rect(rect.x1 - 2f, rect.y0, rect.x1, rect.y1))
        }
        if (resize.height) {
            val edge = Rect(rect.x0, rect.y1 - padY, rect.x1, rect.y1)
            resizeEdge(p.bottomEdgeId, edge, Rect(rect.x0, rect.y1 - 2f, rect.x1, rect.y1))
        }
    }

    /** Draggable corner of a panel, resizing both ways. */
    private fun resizeGrip(p: PanelState, rect: Rect) {
        val size = 12f
        val grip = Rect(rect.x1 - size, rect.y1 - size, rect.x1, rect.y1)
        val click = clickPos
        if (click != null && press(p.gripId, grip)) {
            // Offset from the corner, so the corner doesn't jump to the mouse
            grabX = click.x.toFloat() - rect.x1
            grabY = click.y.toFloat() - rect.y1
        }
        val dot = color(if (activeId == p.gripId || isHovered(grip)) Col.BorderActive else Col.Border)
        // Three dots making a triangle in the corner
        canvas.circle(rect.x1 - 3f, rect.y1 - 3f, 1.5f, dot)
        canvas.circle(rect.x1 - 7f, rect.y1 - 3f, 1.5f, dot)
        canvas.circle(rect.x1 - 3f, rect.y1 - 7f, 1.5f, dot)
    }

    /** Draggable [edge] of a panel (its right or bottom), highlighting [line] while hovered or dragged. */
    private fun resizeEdge(id: Int, edge: Rect, line: Rect) {
        val click = clickPos
        if (click != null && press(id, edge)) {
            // Offset from the far side of the edge, which is the panel's x1 or y1
            grabX = click.x.toFloat() - edge.x1
            grabY = click.y.toFloat() - edge.y1
        }
        if (activeId == id || isHovered(edge)) canvas.rect(line, color(Col.BorderActive))
    }

    // ---- Drag and drop: act on the last item, like ImGui's BeginDragDropSource/Target ----

    /** Payload currently being dragged, kept until the mouse is released (cleared in [finish]). */
    var dragPayload: Any? = null
        private set
    private var dragLabel: String? = null

    /**
     * Makes the last [item] draggable, carrying [payload] and showing [label] next to the cursor:
     * `text(name); dragSource(name, handle)`.
     */
    fun dragSource(label: String, payload: Any) {
        // Being active blocks hover and clicks on other widgets, and makes the scene ignore the mouse
        if (press(idFor(label), item)) {
            dragPayload = payload
            dragLabel = label
        }
    }

    /**
     * Makes the last [item] accept dragged payloads of type [T], highlighting it while one hovers over it
     * and calling [onDrop] when it's released there: `text(slot); dropTarget<ShapeHandle> { slot = it }`.
     */
    inline fun <reified T : Any> dropTarget(onDrop: (T) -> Unit) {
        val payload = dragPayload as? T ?: return
        val r = item
        // Not isHovered(), which is false while anything is active
        if (!mouseOver(r)) return
        canvas.rect(r, Colors.transparent, borderColor = color(Col.BorderActive), borderWidth = 2f)
        if (!inputState.isLeftClick) onDrop(payload)
    }

    // ---- Frame ----

    /** Builds this frame's GUI in [block], laid out in a root column of [width] x [height]. */
    inline fun use(width: Float, height: Float, block: TinyGUI.() -> Unit) {
        if (!prepare()) {
            canvas.begin()
            return
        }
        begin(width, height)
        apply(block)
        finish()
    }

    fun begin(width: Float, height: Float) {
        canvas.begin()
        theme.colors.copyInto(colors)
        colorStack.clear()
        font = fonts.default
        fontSize = defaultFontSize
        idCounts.clear()
        scope = 0
        screen = Rect(0f, 0f, width, height)
        containers.clear()
        pushContainer(screen.copy(), Side.Top, itemSpacing)

        clickPos = inputState.leftPressPos
        scrollDelta = inputState.frameScroll.y.toFloat()

        // Last frame's windows are kept for hit-testing, and the list from the one before is reused
        val reused = lastWindows
        lastWindows = windows
        windows = reused
        windows.clear()
        currentWindow = 0
        hoveredWindow = windowAt(inputState.cursorPos.x.toFloat(), inputState.cursorPos.y.toFloat())
        val click = clickPos
        clickedWindow = if (click != null) windowAt(click.x.toFloat(), click.y.toFloat()) else 0
    }

    /**
     * This frame's click if it didn't land on the GUI, for the scene to handle (ImGui's !WantCaptureMouse).
     * Set in [finish], so read it after [use].
     */
    var unhandledClick: Vec2<Px>? = null
        private set

    fun finish() {
        dragLabel?.let { label ->
            canvas.layer = Z_DRAG
            canvas.clip = Canvas.NO_CLIP
            val x = inputState.cursorPos.x.toFloat() + 12f
            val y = inputState.cursorPos.y.toFloat() + 12f
            val r = Rect(x, y, x + textWidth(label) + 2 * padX, y + frameHeight)
            canvas.rect(r, color(Col.FieldActive))
            drawText(r, label, Align.Center)
        }
        canvas.finish()

        // Clicks on non-interactive parts of the GUI (panel backgrounds, text) still shouldn't reach the scene
        unhandledClick = clickPos.takeIf { clickedWindow == 0 && activeId == 0 }
        clickPos = null
        scrollDelta = 0f
        // Whatever was held is released here rather than by each widget, so drop targets see the payload on the
        // release frame regardless of draw order, and a widget that stopped being drawn can't stay active
        if (!inputState.isLeftClick) {
            activeId = 0
            dragPayload = null
            dragLabel = null
        }
        if (captureId != 0 && activeId != captureId) {
            inputState.captureCursor(false)
            captureId = 0
        }
        wantsMouse = hoveredWindow != 0 || activeId != 0
        if (!fieldSeen) focusedId = 0
        fieldSeen = false
    }

    companion object {
        const val CARET_WIDTH = 2f
        const val SCROLLBAR_WIDTH = 4f
        const val SCROLL_SPEED = 40f
        const val MIN_PANEL_SIZE = 60f

        /** Layers of floating windows, higher is drawn on top. Everything else is at 0. */
        const val Z_PANEL = 1
        const val Z_POPUP = 2
        const val Z_DRAG = 3
    }
}

/** Which way a [TinyGUI.panel] can be resized: by dragging its right edge, its bottom edge, or either and its corner. */
enum class PanelResize(val width: Boolean, val height: Boolean) {
    None(false, false),
    Width(true, false),
    Height(false, true),
    Both(true, true),
}
