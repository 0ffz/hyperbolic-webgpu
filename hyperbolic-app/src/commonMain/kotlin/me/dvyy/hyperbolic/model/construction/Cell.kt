package me.dvyy.hyperbolic.model.construction

import androidx.collection.ObjectList
import me.dvyy.engine.ui.text.AnnotatedString
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.engine.ui.text.buildAnnotatedString
import me.dvyy.engine.ui.theme.ColorScheme
import me.dvyy.hyperbolic.algebra.*

data class Cell(
    val id: Int,
    val text: String,
    val render: DisplayOptions,
) {
    val parsingText = if (text.endsWith(";")) text else "$text;"
    val issues: Issues
        field = MutableIssues()
    val tokens: List<Token> = Scanner(parsingText, issues).scanTokens()
    val stmt = Parser(tokens, issues).parseSingle()

    fun update(text: String? = null, render: DisplayOptions? = null): Cell {
        return Cell(id, text ?: this.text, render ?: this.render)
    }
}

data class EvaluatedCell(
    val cell: Cell,
    val result: CellResult,
    val runtimeIssues: Issues,
) {
    //TODO feels like this shouldn't be owned by this class, move to a viewmodel of sorts?
    private var cachedTheme: ColorScheme? = null
    private var cachedString: AnnotatedString? = null

    inline fun forEachError(block: (MutableIssues.CodeError) -> Unit) {
        cell.issues.errors.forEach { block(it) }
        runtimeIssues.errors.forEach { block(it) }
    }

    fun annotatedString(
        theme: ColorScheme,
    ): AnnotatedString {
        val cached = cachedString
        if (cachedTheme == theme && cached != null) return cached
        val new = buildAnnotatedString {
            append(cell.text)
            for (token in cell.tokens) {
                val color = when (token.type) {
                    TokenType.VAR -> theme.primary
                    TokenType.LEFT_BRACE, TokenType.RIGHT_BRACE, TokenType.LEFT_PAREN, TokenType.RIGHT_PAREN, TokenType.SEMICOLON -> theme.outline
                    else -> null
                }
                if (color != null) style(token.start, token.end, TextStyle(color = color))
            }
            // TODO color calls vs variable references differently, requires walking the parsed Stmt, would like some helpers to make it more clean first
            forEachError { issue ->
                style(issue.token.start, issue.token.end, TextStyle(underline = theme.error))
            }
        }
        cachedString = new
        cachedTheme = theme
        return new
    }
}

data class Assignment(val name: Token, val init: Expr?, val value: Any?)
sealed interface CellResult {
    data class Assignments(val assignments: ObjectList<Assignment>) : CellResult
    data class Value(val value: Any?) : CellResult
    object Unit : CellResult
}