package me.dvyy.hyperbolic.algebra

data class Token(
    val type: TokenType,
    val lexeme: String,
    val literal: Any?,
    val line: Int,
    val start: Int,
    val end: Int
) {
    override fun toString(): String = "$type $lexeme $literal"
}