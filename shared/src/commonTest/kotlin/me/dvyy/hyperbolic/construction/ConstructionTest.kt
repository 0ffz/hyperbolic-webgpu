package me.dvyy.hyperbolic.construction

import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.construction.Expression
import me.dvyy.hyperbolic.model.construction.PrimitiveHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConstructionTest {
    private fun setup() = Construction().apply {
        triangle(freePoint(), freePoint(), freePoint())
        clearHistory()
    }
    //TODO reimplement
//
//    @Test
//    fun dragUndoesAsOneStep() {
//        val c = setup()
//        val a = PrimitiveHandle(0)
//        repeat(10) { c.setPoint(a, HyperbolicPoint(it.toFloat(), 0f)) }
//        c.commit()
//        c.undo()
//        assertEquals(HyperbolicPoint(0f, 0f), c.getPoint(a))
//        c.redo()
//        assertEquals(HyperbolicPoint(9f, 0f), c.getPoint(a))
//    }
//
//    @Test
//    fun removeCascadesAndUndoRestoresHandles() {
//        val c = setup()
//        val a = PrimitiveHandle(0)
//        val tri = PrimitiveHandle(3)
//        c.remove(a)
//        c.commit()
//        assertNull(c[a])
//        assertNull(c[tri])
//        c.undo()
//        assertEquals(Expression.Triangle(a, PrimitiveHandle(1), PrimitiveHandle(2)), c[tri])
//        assertEquals("A", c.nameOf(a))
//    }

    @Test
    fun handlesAreNotReusedAfterRemove() {
        val c = setup()
        c.remove(PrimitiveHandle(1))
        assertEquals(PrimitiveHandle(4), c.freePoint())
    }
}
