/*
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

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.core.InputState
import me.dvyy.engine.core.text.Font
import me.dvyy.engine.structs.*
import me.dvyy.engine.ui.icons.Lucide
import me.dvyy.generated.shaders.*
import me.dvyy.hyperbolic.model.geometry.Px
import me.dvyy.hyperbolic.model.geometry.Vec2
import kotlin.math.max
import kotlin.math.round

enum class Direction {
    VERTICAL, HORIZONTAL
}

/**
 * A very simple immediate-mode UI system that emits directly to [UiQuad]s.
 * The full UI is evaluated every frame to avoid needing to track changes.
 *
 * A lot of this code is recreating logic from the excellent [Dear ImGUI](https://github.com/ocornut/imgui/),
 * we just can't use it directly because it's hard to compile for Wasm or JS with Kotlin.
 * Thus, much of this code is written with the help of an LLM, with instructions to base it on ImGUI,
 * which is why I've included the above copyright statement.
 */
class TinyGUI(val res: UiResources, val inputState: InputState) {
    var cursor = Vec2<Px>()
    var direction = Direction.VERTICAL
    var padding = Vec2<Px>(4f, 4f)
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

    /** Like [withColor] for several slots at once. Define [style] once and reuse it, so nothing is allocated per frame. */
    inline fun withStyle(style: Style, block: () -> Unit) {
        val prev = colors.copyOf()
        style.applyTo(colors)
        try {
            block()
        } finally {
            prev.copyInto(colors)
        }
    }

    var quadIndex = 0
    var clickPos: Vec2<Px>? = null

    /** Widget currently being interacted with (e.g. a slider being dragged), kept across frames. */
    var activeId: Int? = null

    /** True when the last frame's GUI was hovered or is being dragged, so the scene should ignore the mouse. */
    var wantsMouse = false
        private set

    @PublishedApi
    internal var groupStart = Vec2<Px>()
    @PublishedApi
    internal var groupMax = Vec2<Px>()
    @PublishedApi
    internal var hoveredThisFrame = false

    fun reset() {
        cursor = Vec2()
        direction = Direction.VERTICAL
        quadIndex = 0
        clickPos = null
        groupStart = Vec2<Px>()
        groupMax = Vec2<Px>()
        hoveredThisFrame = false
        theme.colors.copyInto(colors)
        idStack.clear()
        idStack.add(0)
        idCounts.clear()
    }

    fun withClick(position: Vec2<Px>) {
        clickPos = position
    }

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

    // ---- Widget identity ----

    @PublishedApi
    internal val idStack = ArrayList<Int>().apply { add(0) }
    @PublishedApi
    internal val idCounts = HashMap<Int, Int>()

    /**
     * Identifies a widget as hash(enclosing scopes, [label]). If the same id comes up twice in one frame
     * (e.g. two "x" drag fields in the same scope) the repeats get an occurrence number appended.
     *
     * NOTE: the occurrence number depends on call order, so if widgets in a scope appear/disappear while one
     * of them is being dragged, the ids after it shift and the drag can drop or jump to a neighbour. Wrap items
     * of dynamic lists in [withId] to avoid this. If that turns out to be too easy to forget or too limiting,
     * we may want something more robust (e.g. required explicit keys, or caller-owned widget state).
     */
    @PublishedApi
    internal fun idFor(label: String): Int {
        val base = 31 * idStack.last() + label.hashCode()
        val n = (idCounts[base] ?: 0) + 1
        idCounts[base] = n
        return if (n == 1) base else 31 * base + n
    }

    /** Scopes the ids of widgets in [block] under [key], e.g. `withId(point) { dragFloat("x", ...) }`. */
    inline fun withId(key: Any, block: () -> Unit) {
        idStack.add(31 * idStack.last() + key.hashCode())
        try {
            block()
        } finally {
            idStack.removeAt(idStack.lastIndex)
        }
    }

    // ---- Layout: the only functions that move the cursor ----

    fun appendCursor(size: Vec2<Px>) {
        cursor = if (direction == Direction.VERTICAL) cursor.copy(y = cursor.y + size.y + itemSpacing)
        else cursor.copy(x = cursor.x + size.x + itemSpacing)
    }

    /** Grows the current group's measured size to include this rect without moving the cursor. */
    fun extendBounds(pos: Vec2<Px>, size: Vec2<Px>) {
        groupMax = Vec2<Px>(max(groupMax.x, pos.x + size.x), max(groupMax.y, pos.y + size.y))
    }

    /** Reserves space for an item at the cursor and returns its top-left position. */
    fun allocate(size: Vec2<Px>): Vec2<Px> {
        val pos = cursor
        if (isInBounds(inputState.cursorPos, pos, size)) hoveredThisFrame = true
        lastItemPos = pos
        lastItemSize = size
        extendBounds(pos, size)
        appendCursor(size)
        return pos
    }

    /** Lays out [block] as a single item in the parent and returns its measured size. */
    inline fun group(dir: Direction = direction, block: () -> Unit): Vec2<Px> {
        val start = cursor
        val prevDir = direction
        val prevStart = groupStart
        val prevMax = groupMax
        direction = dir
        groupStart = start
        groupMax = start
        block()
        val size = groupMax - groupStart
        cursor = start
        direction = prevDir
        groupStart = prevStart
        groupMax = prevMax
        allocate(size)
        return size
    }

    inline fun horizontal(block: () -> Unit) = group(Direction.HORIZONTAL, block)

    inline fun padding(amount: Vec2<Px> = padding, block: () -> Unit): Vec2<Px> = group {
        cursor += amount
        block()
        extendBounds(groupStart, amount)
        groupMax += amount
    }

    // ---- Drawing: absolute positions, never touch the cursor ----

    fun reserveQuad(): Int = quadIndex++

    fun writeRect(index: Int, pos: Vec2<Px>, size: Vec2<Px>, color: Color, borderColor: Color = color, borderWidth: Float = 0f) {
        res.primitiveQuadData.edit(index) {
            color(color)
            borderColor(borderColor)
            rect(pos.x, pos.y, size.x, size.y)
            atlasBounds(0f, 0f, 0f, 0f)
            this.borderWidth = borderWidth
            cornerRadius = 4f
        }
    }

    fun drawRect(pos: Vec2<Px>, size: Vec2<Px>, color: Color, borderColor: Color = color, borderWidth: Float = 0f) {
        // Nothing visible, so don't spend a quad on it
        if (color.a.toFloat() == 0f && (borderWidth == 0f || borderColor.a.toFloat() == 0f)) return
        writeRect(reserveQuad(), pos, size, color, borderColor, borderWidth)
    }

    fun calcTextSize(text: String): Vec2<Px> {
        val width = text.sumOf { font.glyph(it)?.advance ?: 0.0 }.toFloat() * fontSize
        return Vec2<Px>(width, font.metrics.lineHeight.toFloat() * fontSize)
    }

    fun drawText(pos: Vec2<Px>, text: String, textColor: Color = color(Col.Text)) {
        val font = font
        var xOffset = pos.x
        val baseline = round(pos.y + (font.metrics.ascender * fontSize).toFloat())
        res.primitiveQuadData.edit {
            for (char in text) {
                val glyph = font.glyph(char) ?: continue
                val advance = glyph.advance.toFloat() * fontSize
                xOffset += advance
                // Whitespace has no plane bounds, only an advance
                val bounds = glyph.planeBounds ?: continue
                val width = bounds.width.toFloat() * fontSize
                val height = bounds.height.toFloat() * fontSize
                it[quadIndex] {
                    rect {
                        x = (xOffset - advance + bounds.left.toFloat() * fontSize).toFloat()
                        y = (baseline - bounds.top.toFloat() * fontSize).toFloat(); z = width; w = height
                    }
                    color(textColor)
                    atlasBounds {
                        val atlasBounds = glyph.atlasBounds ?: return@atlasBounds
                        val width = font.atlas.width.toFloat()
                        val height = font.atlas.height.toFloat()
                        x = atlasBounds.left.toFloat() / width
                        y = 1f - atlasBounds.top.toFloat() / height
                        z = atlasBounds.width.toFloat() / width
                        w = atlasBounds.height.toFloat() / height
                    }
                    borderWidth = 0f
                    borderColor.w = 0f
                }
                quadIndex++
            }
        }
    }

    // ---- Widgets ----

    /** [alignToFrame] pads the text vertically like framed widgets (buttons, drag fields), so it lines up beside them. */
    fun text(text: String, alignToFrame: Boolean = false) {
        val textSize = calcTextSize(text)
        if (!alignToFrame) return drawText(allocate(textSize), text)
        val pos = allocate(textSize + Vec2<Px>(0.0, padding.y * 2))
        drawText(pos + Vec2<Px>(0.0, padding.y), text)
    }

    fun rect(color: Color, size: Vec2<Px>, borderColor: Color = color, borderWidth: Float = 0f) =
        drawRect(allocate(size), size, color, borderColor, borderWidth)

    /** Positions of panels that have been dragged out of the layout by their header, kept across frames. */
    @PublishedApi
    internal val panelPositions = HashMap<Int, Vec2<Px>>()

    /** Where in the header a dragged panel was grabbed, so it doesn't jump to the mouse. */
    @PublishedApi
    internal var panelGrabOffset = Vec2<Px>()

    /**
     * Titled panel laid out at the cursor, until it's dragged by its header. From then on it floats at the
     * dragged position and no longer takes up space in the layout.
     *
     * NOTE: there's no z-order yet, so where floating panels overlap, the one drawn first gets the clicks
     * while the one drawn last is on top.
     */
    inline fun panel(name: String, minWidth: Float = 220f, block: () -> Unit) {
        val id = idFor(name)
        // Moved before drawing so the panel doesn't lag a frame behind the mouse
        if (activeId == id) {
            if (inputState.isLeftClick) panelPositions[id] = inputState.cursorPos - panelGrabOffset
            else activeId = null
        }
        val floatingPos = panelPositions[id]
        val layoutCursor = cursor
        val layoutMax = groupMax
        if (floatingPos != null) cursor = floatingPos

        // Backgrounds are drawn under the children but sized after them, so reserve their quads up front
        val background = reserveQuad()
        val header = reserveQuad()
        val pos = cursor
        val size = group {
            extendBounds(pos, Vec2<Px>(minWidth, 0f))
            padding {
                text(name)
                withId(name, block)
            }
        }
        val headerSize = Vec2<Px>(size.x, calcTextSize(name).y + padding.y * 2)
        val click = clickPos
        if (click != null && consumeClick(pos, headerSize)) {
            activeId = id
            panelGrabOffset = click - pos
            panelPositions[id] = pos
        }
        // Floating panels sit outside the layout, so undo the space group() allocated for them
        if (floatingPos != null) {
            cursor = layoutCursor
            groupMax = layoutMax
        }
        val dragging = activeId == id
        writeRect(background, pos, size, color(Col.Surface), color(Col.Border), 1f)
        writeRect(header, pos, headerSize, color(if (dragging) Col.FieldActive else Col.Field))
    }

    fun isInBounds(position: Vec2<Px>?, cursor: Vec2<Px>, size: Vec2<Px>): Boolean {
        return position != null && position.x in cursor.x..(cursor.x + size.x) && position.y in cursor.y..(cursor.y + size.y)
    }

    /** True if the mouse is over this rect and no other widget is being dragged. */
    fun isHovered(pos: Vec2<Px>, size: Vec2<Px>) = activeId == null && isInBounds(inputState.cursorPos, pos, size)

    /** True once if this frame's click landed in this rect, consuming the click so widgets underneath don't see it. */
    fun consumeClick(pos: Vec2<Px>, size: Vec2<Px>): Boolean {
        if (activeId != null || !isInBounds(clickPos, pos, size)) return false
        clickPos = null
        return true
    }

    inline fun button(text: String, onClick: () -> Unit) {
        val size = calcTextSize(text) + padding + padding
        val pos = allocate(size)
        if (consumeClick(pos, size)) onClick()
        val hovered = isHovered(pos, size)
        val fill = color(if (hovered) Col.FieldHover else Col.Field)
        drawRect(pos, size, fill, borderColor = color(Col.Border), borderWidth = if (hovered) 0f else 2f)
        drawText(pos + padding, text)
    }

    /** Checkbox followed by its label (both clickable): `checkbox("Enabled", enabled) { enabled = it }`. */
    inline fun checkbox(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
        val textSize = calcTextSize(label)
        val boxSize = Vec2<Px>(textSize.y, textSize.y)
        val size = Vec2<Px>(boxSize.x + padding.x + textSize.x, textSize.y)
        val pos = allocate(size)
        val newChecked = if (consumeClick(pos, size)) !checked else checked
        if (newChecked != checked) onCheckedChange(newChecked)
        val hovered = isHovered(pos, size)
        drawRect(pos, boxSize, color(Col.Surface), color(Col.Border), 2f)
        if (newChecked) drawRect(
            pos + padding, boxSize - padding - padding,
            color(if (hovered) Col.AccentHover else Col.Accent)
        )
        else if (hovered) drawRect(pos + padding, boxSize - padding - padding, color(Col.Field))
        drawText(pos + Vec2<Px>(boxSize.x + padding.x, 0.0), label)
    }

    /** Open/closed state of [section]s, keyed by label since it has to survive between frames. */
    @PublishedApi
    internal val sectionsOpen = mutableMapOf<Int, Boolean>()

    /**
     * Collapsible header (ImGui's CollapsingHeader), [block] only runs while it's open. Returns whether it's open.
     * Sections are identified by [label], so two sections shouldn't share one.
     */
    inline fun section(label: String, defaultOpen: Boolean = false, width: Double = 200.0, block: () -> Unit): Boolean {
        val id = idFor(label)
        val textSize = calcTextSize("${Lucide.ChevronDown} $label")
        val size = Vec2<Px>(max(width, textSize.x + padding.x * 2), textSize.y + padding.y * 2)
        val pos = allocate(size)
        var open = sectionsOpen.getOrPut(id) { defaultOpen }
        if (consumeClick(pos, size)) {
            open = !open
            sectionsOpen[id] = open
        }
        drawRect(pos, size, color(if (isHovered(pos, size)) Col.FieldHover else Col.Field))
        drawText(pos + padding, (if (open) "${Lucide.ChevronDown} " else "${Lucide.ChevronRight} ") + label)
        if (open) group {
            cursor += Vec2<Px>(padding.x * 2, 0.0)
            withId(label, block)
        }
        return open
    }

    /**
     * Horizontal slider: `slider("Speed", speed, 0f, 10f) { speed = it }`.
     * Widgets are identified by [label], so two sliders shouldn't share one.
     */
    inline fun slider(
        label: String, value: Float, min: Float = 0f, max: Float = 1f, width: Double = 200.0,
        onValueChange: (Float) -> Unit,
    ) {
        val id = idFor(label)
        val size = Vec2<Px>(width, calcTextSize(label).y + padding.y * 2)
        val pos = allocate(size)
        val knobWidth = 12.0

        var dragX: Double? = null
        val click = clickPos
        if (activeId == null && click != null && isInBounds(click, pos, size)) {
            activeId = id
            clickPos = null
            dragX = click.x
        } else if (activeId == id && inputState.isLeftClick) {
            dragX = inputState.cursorPos.x
        }
        // Press and release can land in the same frame, so release only after applying the click
        if (activeId == id && !inputState.isLeftClick) activeId = null

        var newValue = value
        if (dragX != null) {
            val t = ((dragX - pos.x - knobWidth / 2) / (size.x - knobWidth)).toFloat().coerceIn(0f, 1f)
            newValue = min + t * (max - min)
            onValueChange(newValue)
        }

        val t = ((newValue - min) / (max - min)).coerceIn(0f, 1f)
        val highlighted = activeId == id || isHovered(pos, size)
        drawRect(pos, size, color(Col.Field))
        drawRect(
            Vec2<Px>(pos.x + t * (size.x - knobWidth), pos.y), Vec2<Px>(knobWidth, size.y),
            color(if (highlighted) Col.AccentHover else Col.Accent)
        )
        drawText(pos + padding, "$label: ${round(newValue * 100) / 100}")
    }

    /** Combo whose list is currently open, kept across frames. Only one can be open at a time. */
    private var openCombo: Int? = null

    private class ComboPopup(val pos: Vec2<Px>, val itemSize: Vec2<Px>, val items: List<String>, val selected: Int, val hovered: Int?)

    /** The open combo's list, drawn in [finish] so it ends up on top of everything else. */
    private var pendingPopup: ComboPopup? = null

    /**
     * Dropdown (ImGui's BeginCombo/Selectable), with [label] after the box: `combo("Projection", names, index) { index = it }`.
     * Widgets are identified by [label], so two combos shouldn't share one.
     *
     * Clicks on the list are handled here, while it's drawn later in [finish], so it's on top of widgets
     * below it and takes their clicks. A click anywhere else closes it, but only if no widget drawn before
     * the combo already consumed it.
     */
    fun combo(label: String, items: List<String>, selected: Int, width: Double = 200.0, onSelect: (Int) -> Unit) {
        val id = idFor(label)
        val size = Vec2<Px>(width, calcTextSize("").y + padding.y * 2)
        var pos = Vec2<Px>()
        horizontal {
            pos = allocate(size)
            if (label.isNotEmpty()) text(label, alignToFrame = true)
        }

        val popupPos = pos + Vec2<Px>(0.0, size.y)
        val popupSize = Vec2<Px>(size.x, size.y * items.size)
        val click = clickPos
        if (openCombo == id) {
            if (click != null && activeId == null) {
                if (isInBounds(click, popupPos, popupSize)) {
                    onSelect(((click.y - popupPos.y) / size.y).toInt().coerceIn(0, items.lastIndex))
                    clickPos = null
                } else if (isInBounds(click, pos, size)) clickPos = null
                openCombo = null
            }
        } else if (consumeClick(pos, size)) openCombo = id

        val open = openCombo == id
        val hovered = isHovered(pos, size)
        drawRect(
            pos, size, color(if (hovered || open) Col.FieldHover else Col.Field),
            borderColor = color(if (open) Col.BorderActive else Col.Border), borderWidth = 2f,
        )
        drawText(pos + padding, items.getOrElse(selected) { "" })
        val arrow = if (open) Lucide.ChevronUp else Lucide.ChevronDown
        drawText(pos + Vec2<Px>(size.x - calcTextSize("$arrow").x - padding.x, padding.y), "$arrow")

        if (open) {
            val cursor = inputState.cursorPos
            val inPopup = isInBounds(cursor, popupPos, popupSize)
            if (inPopup) hoveredThisFrame = true
            val hoveredItem = if (inPopup) ((cursor.y - popupPos.y) / size.y).toInt().coerceIn(0, items.lastIndex) else null
            pendingPopup = ComboPopup(popupPos, size, items, selected, hoveredItem)
        }
    }

    @PublishedApi
    internal var dragStartX = 0.0

    @PublishedApi
    internal var dragStartValue = 0.0

    /**
     * Drag-able number box (ImGui's DragFloat), returns the updated value: `x = dragFloat("X", x)`.
     * Drag left/right to change the value by [speed] per pixel. The box fits its text unless [width] is set, with [label] after it
     * (if any). Fitting means the box resizes as the number gains digits.
     * Widgets are identified by [label], so two drag fields shouldn't share one.
     */
    inline fun dragFloat(
        label: String, value: Float, speed: Float = 0.01f,
        min: Float = Float.NEGATIVE_INFINITY, max: Float = Float.POSITIVE_INFINITY, width: Double = 80.0,
        onValueChanged: (Float) -> Unit,
    ) {
        val id = idFor(label)
        val valueText = (round(value * 100) / 100).toString()
        val valueSize = calcTextSize(valueText)
        val size = Vec2<Px>(if (width > 0f) width else valueSize.x + padding.x * 2, valueSize.y + padding.y * 2)
        var pos = Vec2<Px>()
        horizontal {
            pos = allocate(size)
            if (label.isNotEmpty()) text(label, alignToFrame = true)
        }

        val click = clickPos
        if (activeId == null && click != null && isInBounds(click, pos, size)) {
            activeId = id
            clickPos = null
            dragStartX = click.x
            dragStartValue = value.toDouble()
            // Lock the cursor so dragging isn't stopped by the screen edges
            inputState.captureCursor(true)
        }
        if (activeId == id && inputState.isLeftClick) {
            onValueChanged((dragStartValue + (inputState.cursorPos.x - dragStartX) * speed).toFloat().coerceIn(min, max))
        }
        if (activeId == id && !inputState.isLeftClick) {
            activeId = null
            inputState.captureCursor(false)
        }

        val highlighted = activeId == id || isHovered(pos, size)
        drawRect(
            pos, size, color(if (highlighted) Col.FieldHover else Col.Field),
            borderColor = color(if (activeId == id) Col.BorderActive else Col.Border), borderWidth = 2f,
        )
        drawText(pos + Vec2<Px>((size.x - valueSize.x) / 2, padding.y), valueText)
    }

    // ---- Drag and drop: act on the last allocated item, like ImGui's BeginDragDropSource/Target ----

    /** Rect of the last allocated item (a group counts as one item), which drag and drop attaches to. */
    var lastItemPos = Vec2<Px>()
        private set
    var lastItemSize = Vec2<Px>()
        private set

    /** Payload currently being dragged, kept until the mouse is released (cleared in [finish]). */
    var dragPayload: Any? = null
        private set
    private var dragLabel: String? = null

    /**
     * Makes the last item draggable, carrying [payload] and showing [label] next to the cursor:
     * `text(name); dragSource(name, handle)`.
     */
    fun dragSource(label: String, payload: Any) {
        val id = idFor(label)
        if (consumeClick(lastItemPos, lastItemSize)) {
            // Being active blocks hover and clicks on other widgets, and makes the scene ignore the mouse
            activeId = id
            dragPayload = payload
            dragLabel = label
        }
    }

    /**
     * Makes the last item accept dragged payloads of type [T], highlighting it while one hovers over it
     * and calling [onDrop] when it's released there: `text(slot); dropTarget<ShapeHandle> { slot = it }`.
     */
    inline fun <reified T : Any> dropTarget(onDrop: (T) -> Unit) {
        val payload = dragPayload as? T ?: return
        // Not isHovered(), which is false while anything is active
        if (!isInBounds(inputState.cursorPos, lastItemPos, lastItemSize)) return
        drawRect(lastItemPos, lastItemSize, Colors.transparent, color(Col.BorderActive), 2f)
        if (!inputState.isLeftClick) onDrop(payload)
    }

    inline fun use(block: TinyGUI.() -> Unit) {
        if (!prepare()) {
            res.quadCount = 0
            return
        }
        apply(block)
        finish()
        reset()
    }

    /**
     * This frame's click if it didn't land on the GUI, for the scene to handle (ImGui's !WantCaptureMouse).
     * Set in [finish], so read it after [use].
     */
    var unhandledClick: Vec2<Px>? = null
        private set

    fun finish() {
        // Clicks on non-interactive parts of the GUI (panel backgrounds, text) still shouldn't reach the scene
        unhandledClick = clickPos.takeIf { !hoveredThisFrame && activeId == null }
        pendingPopup?.let { popup ->
            val height = popup.itemSize.y * popup.items.size
            drawRect(popup.pos, Vec2<Px>(popup.itemSize.x, height), color(Col.Surface), color(Col.BorderActive), 1f)
            popup.items.forEachIndexed { i, item ->
                val pos = popup.pos + Vec2<Px>(0.0, popup.itemSize.y * i)
                if (i == popup.hovered) drawRect(pos, popup.itemSize, color(Col.FieldHover))
                else if (i == popup.selected) drawRect(pos, popup.itemSize, color(Col.Field))
                drawText(pos + padding, item)
            }
            pendingPopup = null
        }
        // Drawn last so the dragged label is on top of everything
        dragLabel?.let { label ->
            val pos = inputState.cursorPos + Vec2<Px>(12f, 12f)
            drawRect(pos, calcTextSize(label) + padding + padding, color(Col.FieldActive))
            drawText(pos + padding, label)
        }
        // Released here rather than in dragSource so drop targets see the payload on the release frame
        // regardless of draw order, and a source that stopped being drawn can't leave the drag stuck
        if (dragPayload != null && !inputState.isLeftClick) {
            dragPayload = null
            dragLabel = null
            activeId = null
        }
        // quadIndex already points one past the last written quad
        res.quadCount = quadIndex
        wantsMouse = hoveredThisFrame || activeId != null
    }
}
