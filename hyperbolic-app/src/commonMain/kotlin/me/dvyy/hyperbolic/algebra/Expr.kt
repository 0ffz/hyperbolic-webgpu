package me.dvyy.hyperbolic.algebra

sealed interface Expr {
    val start: Int
    val end: Int

    //    data class Assign(val name: Token, val value: Expr): Expr
    data class Binary(val left: Expr, val operator: Token, val right: Expr) : Expr {
        override val start: Int = left.start
        override val end: Int = right.start
    }

    data class Call(val callee: Expr, val paren: Token, val arguments: List<Expr>) : Expr {
        override val start: Int = callee.start
        override val end: Int = paren.end
    }

    data class Grouping(val open: Token, val expression: Expr, val close: Token) : Expr {
        override val start: Int = open.start
        override val end: Int = close.end
    }

    data class Tuple(val open: Token, val elements: List<Expr>, val close: Token) : Expr {
        override val start: Int = open.start
        override val end: Int = close.end
    }

    data class Literal(val value: Any?, val token: Token? = null) : Expr {
        override val start: Int = token?.start ?: -1
        override val end: Int = token?.end ?: -1
    }

    data class Logical(val left: Expr, val operator: Token, val right: Expr) : Expr {
        override val start: Int = left.start
        override val end: Int = right.end
    }

    data class Unary(val operator: Token, val right: Expr) : Expr {
        override val start: Int = operator.start
        override val end: Int = right.end
    }

    data class Variable(val name: Token) : Expr {
        override val start: Int = name.start
        override val end: Int = name.end
    }
}

