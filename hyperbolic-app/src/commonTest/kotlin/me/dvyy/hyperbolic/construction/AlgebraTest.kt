package me.dvyy.hyperbolic.construction

import me.dvyy.hyperbolic.algebra.Expr
import me.dvyy.hyperbolic.algebra.Parser
import me.dvyy.hyperbolic.algebra.Stmt
import me.dvyy.hyperbolic.model.construction.Construction
import kotlin.test.Test

class AlgebraTest {
    @Test
    fun test() {
        Construction().update {
            addCells("a, b = intersect((0,0), (1,1))")
        }
//        val construction = Construction()
//        val firstLine = construction.lines.first()
//        val parsed = firstLine.parsed
//        println(firstLine.text)
//        val variable = parsed.first() as Stmt.Var
//        val call = variable.initializer  as Expr.Call
//        val startPoint = (call.callee as Expr.Variable).name.end
//        val endPoint = call.paren.end
//        val new = StringBuilder(firstLine.text)
//        new.setRange(startPoint, endPoint, "(0, 100)")
//        println(new.toString())
    }
}