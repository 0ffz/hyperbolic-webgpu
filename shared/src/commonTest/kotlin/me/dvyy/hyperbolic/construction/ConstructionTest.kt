package me.dvyy.hyperbolic.construction

import me.dvyy.hyperbolic.HyperbolicPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConstructionTest {
    private fun setup() = Construction().apply {
        triangle(point(), point(), point())
        clearHistory()
    }

    @Test
    fun dragUndoesAsOneStep() {
        val c = setup()
        val a = ShapeHandle(0)
        repeat(10) { c.setPoint(a, HyperbolicPoint(it.toFloat(), 0f)) }
        c.commit()
        c.undo()
        assertEquals(HyperbolicPoint(0f, 0f), c.getPoint(a))
        c.redo()
        assertEquals(HyperbolicPoint(9f, 0f), c.getPoint(a))
    }

    @Test
    fun removeCascadesAndUndoRestoresHandles() {
        val c = setup()
        val a = ShapeHandle(0)
        val tri = ShapeHandle(3)
        c.remove(a)
        c.commit()
        assertNull(c[a])
        assertNull(c[tri])
        c.undo()
        assertEquals(Constructed.Triangle(a, ShapeHandle(1), ShapeHandle(2)), c[tri])
        assertEquals("A", c.nameOf(a))
    }

    @Test
    fun handlesAreNotReusedAfterRemove() {
        val c = setup()
        c.remove(ShapeHandle(1))
        assertEquals(ShapeHandle(4), c.point())
    }
}
