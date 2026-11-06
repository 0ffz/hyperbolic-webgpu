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
        children: () -> Unit = {},
    ): Int {
        val n = layout.open(0, width, height, horizontal, pad, pad, gap, alignX, alignY, floatAttach, floatX, floatY)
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
}
