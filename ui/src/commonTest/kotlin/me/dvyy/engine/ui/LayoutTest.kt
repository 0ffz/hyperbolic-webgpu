package me.dvyy.engine.ui

import me.dvyy.engine.ui.Sizing.Companion.Fit
import me.dvyy.engine.ui.Sizing.Companion.Fixed
import me.dvyy.engine.ui.Sizing.Companion.Grow
import me.dvyy.engine.ui.Sizing.Companion.Percent
import kotlin.test.Test
import kotlin.test.assertEquals

class LayoutTest {
    private val layout = Layout()

    private fun node(
        width: Sizing = Fit, height: Sizing = Fit, horizontal: Boolean = true,
        pad: Float = 0f, gap: Float = 0f, alignX: Align = Align.Start, alignY: Align = Align.Start,
        floatAttach: Int = Layout.NONE, floatX: Float = 0f, floatY: Float = 0f,
        wrap: Boolean = false, floatAlign: Float = 0f, clip: Boolean = false, scrollX: Float = 0f,
        padding: Padding = Padding.all(pad), zIndex: Int = 0, id: Int = 0,
        children: () -> Unit = {},
    ): Int {
        val n = layout.open(
            id, width, height, horizontal, padding, gap, alignX, alignY, floatAttach, floatX, floatY,
            wrap, floatAlign, floatAlign, clip, scrollX, zIndex = zIndex,
        )
        children()
        layout.close()
        return n
    }

    private fun assertRect(n: Int, x: Float, y: Float, width: Float, height: Float) {
        assertEquals(listOf(x, y, width, height), listOf(layout.x[n], layout.y[n], layout.width[n], layout.height[n]))
    }

    @Test
    fun sizingRoundTrips() {
        assertEquals(Sizing.FIXED, Fixed(12.5f).kind)
        assertEquals(12.5f, Fixed(12.5f).value)
        assertEquals(Sizing.FIT, Fit(220f).kind)
        assertEquals(220f, Fit(220f).value)
        assertEquals(Sizing.GROW, Grow.kind)
        assertEquals(0.25f, Percent(0.25f).value)
    }

    @Test
    fun fitWrapsChildrenWithPaddingAndGaps() {
        layout.begin(0f, 0f, gap = 0f)
        var a = 0; var b = 0; var row = 0
        row = node(pad = 4f, gap = 2f) {
            a = node(Fixed(10f), Fixed(5f))
            b = node(Fixed(20f), Fixed(8f))
        }
        layout.end()
        assertRect(row, 0f, 0f, 4f + 10f + 2f + 20f + 4f, 4f + 8f + 4f)
        assertRect(a, 4f, 4f, 10f, 5f)
        assertRect(b, 16f, 4f, 20f, 8f)
    }

    @Test
    fun growSplitsLeftoverSpaceAndFillsCrossAxis() {
        layout.begin(100f, 50f, gap = 0f)
        var a = 0; var b = 0; var c = 0
        node(Grow, Grow, gap = 10f) {
            a = node(Fixed(20f), Fixed(5f))
            b = node(Grow, Grow)
            c = node(Grow, Fixed(5f))
        }
        layout.end()
        // 100 - 20 - 2 gaps of 10 = 60 left over, split between b and c
        assertRect(a, 0f, 0f, 20f, 5f)
        assertRect(b, 30f, 0f, 30f, 50f)
        assertRect(c, 70f, 0f, 30f, 5f)
    }

    @Test
    fun alignmentUsesLeftoverSpace() {
        layout.begin(0f, 0f, gap = 0f)
        var child = 0
        node(Fixed(100f), Fixed(40f), alignX = Align.Center, alignY = Align.End) {
            child = node(Fixed(20f), Fixed(10f))
        }
        layout.end()
        assertRect(child, 40f, 30f, 20f, 10f)
    }

    @Test
    fun percentOfParentInnerSize() {
        layout.begin(0f, 0f, gap = 0f)
        var child = 0
        node(Fixed(110f), Fixed(10f), pad = 5f) {
            child = node(Percent(0.5f), Fixed(1f))
        }
        layout.end()
        assertEquals(50f, layout.width[child])
    }

    @Test
    fun floatingNodesSkipFlowAndAttachToTarget() {
        layout.begin(0f, 0f, gap = 0f)
        var target = 0; var popup = 0; var after = 0
        node(horizontal = false) {
            target = node(Fixed(30f), Fixed(10f))
            after = node(Fixed(30f), Fixed(10f))
        }
        popup = node(Fixed(50f), Fixed(50f), floatAttach = 2, floatY = 10f)
        layout.end()
        // The popup doesn't push anything around, and sits below its target
        assertRect(after, 0f, 10f, 30f, 10f)
        assertEquals(2, target)
        assertRect(popup, 0f, 10f, 50f, 50f)
        assertEquals(20f, layout.height[Layout.ROOT])
    }

    @Test
    fun wrapBreaksLinesAtParentWidth() {
        layout.begin(0f, 0f, gap = 0f)
        var wrapping = 0
        val tiles = IntArray(5)
        // 5 tiles of 30 with gaps of 5 in 100 px: 3 per line (30 + 5 + 30 + 5 + 30 = 100), then 2
        node(Fixed(110f), Fit, pad = 5f, horizontal = false) {
            wrapping = node(Grow, Fit, gap = 5f, wrap = true, alignY = Align.End) {
                for (i in tiles.indices) tiles[i] = node(Fixed(30f), Fixed(if (i == 1) 20f else 10f))
            }
        }
        layout.end()
        // Lines of height 20 and 10, so 20 + 5 + 10 tall
        assertRect(wrapping, 5f, 5f, 100f, 35f)
        assertRect(tiles[0], 5f, 15f, 30f, 10f) // at the bottom of its line
        assertRect(tiles[2], 75f, 15f, 30f, 10f)
        assertRect(tiles[3], 5f, 30f, 30f, 10f)
        assertRect(tiles[4], 40f, 30f, 30f, 10f)
    }

    @Test
    fun wrapFitsWidestChildWhenUnconstrained() {
        layout.begin(0f, 0f, gap = 0f)
        val wrapping = node(Fit, Fit, gap = 10f, wrap = true) {
            node(Fixed(30f), Fixed(10f))
            node(Fixed(40f), Fixed(10f))
        }
        layout.end()
        assertRect(wrapping, 0f, 0f, 40f, 30f)
    }

    @Test
    fun floatingAttachPointLinesUpCorners() {
        layout.begin(0f, 0f, gap = 0f)
        val panel = node(Fixed(100f), Fixed(50f)) {
            node(Fixed(10f), Fixed(10f))
        }
        val grip = node(Fixed(12f), Fixed(12f), floatAttach = 1, floatAlign = 1f)
        layout.end()
        assertEquals(1, panel)
        assertRect(grip, 88f, 38f, 12f, 12f)
    }

    @Test
    fun clipScrollsChildrenAndIgnoresTheirSize() {
        layout.begin(0f, 0f, gap = 0f)
        var clipped = 0; var content = 0; var popup = 0
        node(Fixed(50f), Fit, pad = 5f) {
            clipped = node(Grow, Fixed(10f), clip = true, scrollX = 30f) {
                content = node(Fixed(200f), Fixed(10f))
                popup = node(Fixed(10f), Fixed(10f), floatAttach = 3)
            }
        }
        layout.end()
        // Doesn't grow to fit its 200 wide child
        assertRect(clipped, 5f, 5f, 40f, 10f)
        assertRect(content, -25f, 5f, 200f, 10f)
        assertEquals(listOf(5f, 5f, 45f, 15f), listOf(layout.clipX0[content], layout.clipY0[content], layout.clipX1[content], layout.clipY1[content]))
        // Floating nodes aren't clipped by their parent
        assertEquals(Layout.NO_CLIP, layout.clipX1[popup])
    }

    @Test
    fun paddingIsPerSide() {
        layout.begin(0f, 0f, gap = 0f)
        var child = 0
        val box = node(padding = Padding(left = 1f, right = 2f, top = 3f, bottom = 4f)) {
            child = node(Fixed(10f), Fixed(10f))
        }
        layout.end()
        assertRect(box, 0f, 0f, 13f, 17f)
        assertRect(child, 1f, 3f, 10f, 10f)
    }

    @Test
    fun floatingGrowTakesSizeOfWhatItsAttachedTo() {
        layout.begin(0f, 0f, gap = 0f)
        var popup = 0
        val anchor = node(Fixed(80f), Fixed(20f), pad = 5f) {
            popup = node(Grow, Percent(0.5f), floatAttach = Layout.PARENT, floatY = 20f) {
                node(Fixed(10f), Fixed(10f))
            }
        }
        layout.end()
        assertRect(popup, 0f, 20f, 80f, 10f)
        assertEquals(20f, layout.height[anchor])
    }

    @Test
    fun floatingTreesAreRankedByZIndexThenOrder() {
        layout.begin(0f, 0f, gap = 0f)
        var inRoot = 0; var high = 0; var low = 0; var inLow = 0
        node {
            inRoot = node(Fixed(10f), Fixed(10f))
            high = node(Fixed(10f), Fixed(10f), floatAttach = Layout.ROOT, zIndex = 2)
            low = node(Fixed(10f), Fixed(10f), floatAttach = Layout.ROOT, zIndex = 1) {
                inLow = node(Fixed(10f), Fixed(10f))
            }
        }
        val later = node(Fixed(10f), Fixed(10f), floatAttach = Layout.ROOT, zIndex = 1)
        layout.end()
        assertEquals(listOf(0, 3, 1, 1, 2), listOf(layout.rank[inRoot], layout.rank[high], layout.rank[low], layout.rank[inLow], layout.rank[later]))
    }

    @Test
    fun findsNodesByIdAndScopesByClosestId() {
        layout.begin(0f, 0f, gap = 0f)
        var inner = 0; var scopeInside = 0
        val outer = node(id = 42) {
            inner = node {
                scopeInside = layout.currentScope
            }
        }
        layout.end()
        assertEquals(42, scopeInside)
        assertEquals(outer, layout.find(42))
        assertEquals(Layout.NONE, layout.find(7))
        assertEquals(0, layout.id[inner])
    }
}
