package me.dvyy.hyperbolic.model.construction

import me.dvyy.engine.ui.text.AnnotatedString
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.engine.ui.text.buildAnnotatedString
import me.dvyy.engine.ui.theme.ColorScheme
import me.dvyy.hyperbolic.algebra.Expr
import me.dvyy.hyperbolic.algebra.Parser
import me.dvyy.hyperbolic.algebra.Scanner
import me.dvyy.hyperbolic.algebra.Token
import me.dvyy.hyperbolic.algebra.TokenType

data class CodeCell(val id: Int, val text: String) {
    val parsingText = if (text.endsWith(";")) text else "$text;"
    val tokens: List<Token> by lazy { Scanner(parsingText).scanTokens() }
    val stmt by lazy { Parser(tokens).parseSingle() }

    var cachedTheme: ColorScheme? = null
    var cachedString: AnnotatedString? = null
    fun annotatedString(
        theme: ColorScheme,
    ): AnnotatedString {
        val cached = cachedString
        if (cachedTheme == theme && cached != null) return cached
        val new = buildAnnotatedString {
            append(text)
            for (token in tokens) {
                val color = when (token.type) {
                    TokenType.VAR -> theme.primary
                    TokenType.LEFT_BRACE, TokenType.RIGHT_BRACE, TokenType.LEFT_PAREN, TokenType.RIGHT_PAREN, TokenType.SEMICOLON -> theme.outline
                    else -> null
                }
                if (color != null) style(token.start, token.end, TextStyle(color = color))
            }
        }
        cachedString = new
        cachedTheme = theme
        return new
    }
}

sealed interface CellResult {
    data class Assignment(val name: Token, val init: Expr?, val value: Any?) : CellResult
    data class Value(val value: Any?) : CellResult
    object Unit : CellResult
}