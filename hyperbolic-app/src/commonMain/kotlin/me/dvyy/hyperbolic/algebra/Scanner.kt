package me.dvyy.hyperbolic.algebra

import me.dvyy.hyperbolic.model.construction.MutableIssues

class Scanner(val source: String, val issues: MutableIssues) {
    private val tokens = mutableListOf<Token>()
    private var start = 0
    private var current = 0
    private var line = 1
    private val keywords: Map<String, TokenType> = mapOf(
//        "and" to TokenType.AND,
//        "class" to TokenType.CLASS,
//        "else" to TokenType.ELSE,
//        "false" to TokenType.FALSE,
//        "for" to TokenType.FOR,
//        "fun" to TokenType.FUN,
//        "if" to TokenType.IF,
//        "nil" to TokenType.NIL,
//        "or" to TokenType.OR,
//        "print" to TokenType.PRINT,
//        "return" to TokenType.RETURN,
//        "super" to TokenType.SUPER,
//        "this" to TokenType.THIS,
//        "true" to TokenType.TRUE,
        "var" to TokenType.VAR,
//        "while" to TokenType.WHILE,
    )

    fun scanTokens(): List<Token> {
        while (!isAtEnd()) {
            start = current
            scanToken()
        }
        tokens.add(Token(TokenType.EOF, "", null, line, current, 0))
        return tokens
    }

    private fun scanToken() {
        val c = advance()
        when (c) {
            '(' -> addToken(TokenType.LEFT_PAREN)
            ')' -> addToken(TokenType.RIGHT_PAREN)
            '{' -> addToken(TokenType.LEFT_BRACE)
            '}' -> addToken(TokenType.RIGHT_BRACE)
            ',' -> addToken(TokenType.COMMA)
            '.' -> addToken(TokenType.DOT)
            '-' -> addToken(TokenType.MINUS)
            '+' -> addToken(TokenType.PLUS)
            ';' -> addToken(TokenType.SEMICOLON)
            '*' -> addToken(TokenType.STAR)
            '!' -> addToken(if (match('=')) TokenType.BANG_EQUAL else TokenType.BANG)
            '=' -> addToken(if (match('=')) TokenType.EQUAL_EQUAL else TokenType.EQUAL)
            '<' -> addToken(if (match('=')) TokenType.LESS_EQUAL else TokenType.LESS)
            '>' -> addToken(if (match('=')) TokenType.GREATER_EQUAL else TokenType.GREATER)
            '/' -> if (match('/')) while (peek() != '\n' && !isAtEnd()) advance() else addToken(TokenType.SLASH)
            else if (c == ' ' || c == '\r' || c == '\t') -> {}
            '\n' -> line++
            '"' -> string()
            else if c.isDigit() -> number()
            else if c.isAlpha() -> identifier()
            else -> issues.error(line, "Unexpected character '$c'")
        }
    }

    private fun string() {
        while (peek() != '"' && !isAtEnd()) {
            if (peek() == '\n') line++
            advance()
        }
        if (isAtEnd()) {
            issues.error(line, "Unterminated string")
            return
        }
        advance() // The closing "
        val value = source.substring(start + 1, current - 1) // Trim surrounding quotes
        addToken(TokenType.STRING, value)
    }

    private fun number() {
        while (peek().isDigit()) advance()

        // Look for a fractional part.
        if (peek() == '.' && peekNext().isDigit()) {
            // Consume the "."
            advance()

            while (peek().isDigit()) advance()
        }
        if (peek() == 'E') {
            // Consume exponent E
            advance()
            if (peek() == '-') advance() // consume negative sign if it's there
            while (peek().isDigit()) advance() // consume power
        }
        val substring = source.substring(start, current)
        val valid = !substring.endsWith('E') // exponent without anything after is an error. TODO actually output an error token, not just null
        addToken(TokenType.NUMBER, if(valid) source.substring(start, current).toDouble() else null)
    }

    private fun identifier() {
        while (peek().isAlpha()) advance()
        val text = source.substring(start, current)
        val type = keywords[text] ?: TokenType.IDENTIFIER
        addToken(type)
    }

    private fun advance(): Char = source[current++]

    private fun addToken(type: TokenType, literal: Any? = null) {
        val text = source.substring(start, current)
        tokens.add(Token(type, text, literal, line, start, current))
    }

    private fun match(expected: Char): Boolean {
        if (isAtEnd()) return false
        if (source[current] != expected) return false
        current++
        return true
    }

    private fun peek() = if (isAtEnd()) null else source[current]
    private fun peekNext() = if (current + 1 >= source.length) null else source[current + 1]
    private fun isAtEnd() = current >= source.length

    private fun Char?.isAlpha() = (this in 'a'..'z') || (this in 'A'..'Z') || this == '_' || (this in '0'..'9')
    private fun Char?.isDigit() = (this in '0'..'9')
}