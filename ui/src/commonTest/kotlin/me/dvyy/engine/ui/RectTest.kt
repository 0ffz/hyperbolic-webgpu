package me.dvyy.engine.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class RectTest {
    @Test
    fun cutTakesSliceAndShrinks() {
        val r = Rect(0f, 0f, 100f, 50f)
        assertEquals(Rect(0f, 0f, 30f, 50f), r.cut(Side.Left, 30f))
        assertEquals(Rect(80f, 0f, 100f, 50f), r.cut(Side.Right, 20f))
        assertEquals(Rect(30f, 0f, 80f, 50f), r)
        assertEquals(Rect(30f, 0f, 80f, 10f), r.cut(Side.Top, 10f))
        assertEquals(Rect(30f, 40f, 80f, 50f), r.cut(Side.Bottom, 10f))
        assertEquals(Rect(30f, 10f, 80f, 40f), r)
    }

    @Test
    fun restTakesWhatsLeft() {
        val r = Rect(0f, 0f, 100f, 50f)
        r.cut(Side.Left, 40f)
        assertEquals(Rect(40f, 0f, 100f, 50f), r.cut(Side.Left, Rest))
        assertEquals(0f, r.width)
        assertEquals(0f, r.cut(Side.Left, Rest).width)
    }

    @Test
    fun cutsThatDontFitOverflow() {
        val r = Rect(0f, 0f, 100f, 50f)
        r.cut(Side.Top, 40f)
        // Keeps its size, sticking out past the bottom
        assertEquals(Rect(0f, 40f, 100f, 60f), r.cut(Side.Top, 20f))
        assertEquals(-10f, r.height)
    }

    @Test
    fun insetAndIntersect() {
        assertEquals(Rect(4f, 2f, 96f, 48f), Rect(0f, 0f, 100f, 50f).inset(4f, 2f))
        assertEquals(Rect(50f, 10f, 100f, 50f), Rect(0f, 10f, 100f, 50f).intersect(Rect(50f, 0f, 200f, 200f)))
    }
}
