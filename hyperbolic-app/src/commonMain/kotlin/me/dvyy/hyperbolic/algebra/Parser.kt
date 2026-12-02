package me.dvyy.hyperbolic.algebra

import me.dvyy.hyperbolic.algebra.Expr.Binary
import me.dvyy.hyperbolic.algebra.Expr.Logical
import me.dvyy.hyperbolic.algebra.TokenType.*
import me.dvyy.hyperbolic.model.construction.MutableIssues

class Parser(val tokens: List<Token>, val issues: MutableIssues) {
    private var current = 0

    fun parseSingle(): Stmt? = parse().singleOrNull()

    fun parse(): List<Stmt?> = buildList {
        while (!isAtEnd()) {
            add(declaration())
        }
    }

    private fun declaration(): Stmt? {
        try {
            return when {
                match(FUN) -> function("function")
//                match(VAR) -> varDeclaration()
                else -> statement()
            }
        } catch (error: ParseError) {
            synchronize()
            // TODO should we not raise the error here and stop execution?
            return null
        }
    }

    private fun function(kind: String): Stmt.Function {
        val name = consume(IDENTIFIER, "Expect $kind name.")
        consume(LEFT_PAREN, "Expect '(' after $kind name.")
        val parameters = buildList {
            if (!check(RIGHT_PAREN)) do {
                if (size >= 255) issues.error(peek(), "Can't have more than 255 parameters")
                add(consume(IDENTIFIER, "Expect parameter name."))
            } while (match(COMMA))
        }
        consume(RIGHT_PAREN, "Expect ')' after parameters.")
        consume(LEFT_BRACE, "Expect '{' before $kind body.")
        val body = block()
        return Stmt.Function(name, parameters, body)
    }

    private fun statement(): Stmt = when {
        match(FOR) -> forStatement()
        match(IF) -> ifStatement()
        match(PRINT) -> printStatement()
        match(RETURN) -> returnStatement()
        match(WHILE) -> whileStatement()
        match(LEFT_BRACE) -> Stmt.Block(block())
        else -> expressionStatement()
    }

    private fun returnStatement(): Stmt {
        val keyword = previous()
        val value = if (!check(SEMICOLON)) expression() else null
        consume(SEMICOLON, "Expect ';' after return value.")
        return Stmt.Return(keyword, value)
    }

    private fun forStatement(): Stmt {
        consume(LEFT_PAREN, "Expect '(' after 'for'.")
        val initializer = when {
            match(SEMICOLON) -> null
            else -> expressionStatement()
        }

        val condition = if (check(SEMICOLON)) Expr.Literal(true) else expression()
        consume(SEMICOLON, "Expect ';' after loop condition.")
        val increment = if (check(SEMICOLON)) null else expression()
        consume(RIGHT_PAREN, "Expect ')' after for clauses.")
        var body = statement()
        if (increment != null) body = Stmt.Block(listOf(body, Stmt.Expression(increment)))
        body = Stmt.While(condition, body)
        if (initializer != null) body = Stmt.Block(listOf(initializer, body))
        return body
    }

    private fun whileStatement(): Stmt {
        consume(LEFT_PAREN, "Expect '(' after 'while'.")
        val condition = expression()
        consume(RIGHT_PAREN, "Expect ')' after condition.")
        val body = statement()

        return Stmt.While(condition, body)
    }

    private fun block(): List<Stmt?> = buildList {
        while (!check(RIGHT_BRACE) && !isAtEnd()) {
            add(declaration())
        }
        consume(RIGHT_BRACE, "Expect '}' after block.")
    }

    private fun ifStatement(): Stmt {
        consume(LEFT_PAREN, "Expect '(' after 'if'.")
        val condition = expression()
        consume(RIGHT_PAREN, "Expect ')' after if condition.")

        val thenBranch = statement()
        val elseBranch = if (match(ELSE)) statement() else null
        return Stmt.If(condition, thenBranch, elseBranch)
    }

    private fun printStatement(): Stmt {
        val value = expression()
        consume(SEMICOLON, "Expect ';' after value.")
        return Stmt.Print(value)
    }

    private fun expressionStatement(): Stmt {
        val values = mutableListOf<Expr>()
        // multiple assignments a, b, c = ...
        do {
            values += expression()
        } while (match(COMMA))

        if (match(EQUAL)) {
            val equals = previous()
            val assign = expression()

            if (values.all { it is Expr.Variable }) {
                val names = values.map { (it as Expr.Variable).name }
                consume(SEMICOLON, "Expect ';' after expression.")
                return Stmt.Var(names, assign)
            }/* else if(value is Expr.Tuple) {
                val name = (value.elements.first() as Expr.Variable).name
                consume(SEMICOLON, "Expect ';' after expression.")
                return Stmt.Var(name, Expr.Destructure(assign, 0))
            }*/
            issues.error(equals, "Invalid assignment target.")
        }
        if (values.size != 1) throw parseError(peek(), "Comma separated expressions must precede an '=' assignment")
        consume(SEMICOLON, "Expect ';' after expression.")
        return Stmt.Expression(values.first())
    }

    private fun expression() = or()

    private inline fun binary(next: () -> Expr, wrap: (Expr, Token, Expr) -> Expr, vararg operators: TokenType): Expr {
        var expr = next()
        while (match(*operators)) {
            val operator = previous()
            val right = next()
            expr = wrap(expr, operator, right)
        }
        return expr
    }

    private fun or(): Expr = binary(::and, ::Logical, OR)
    private fun and(): Expr = binary(::equality, ::Logical, AND)

    private fun equality(): Expr = binary(::comparison, ::Binary, BANG_EQUAL, EQUAL_EQUAL)
    private fun comparison(): Expr = binary(::term, ::Binary, GREATER, GREATER_EQUAL, LESS, LESS_EQUAL)
    private fun term(): Expr = binary(::factor, ::Binary, MINUS, PLUS)
    private fun factor(): Expr = binary(::unary, ::Binary, SLASH, STAR)
    private fun unary(): Expr {
        if (match(BANG, MINUS)) {
            val operator = previous()
            val right = unary()
            return Expr.Unary(operator, right)
        }
        return call()
    }

    fun call(): Expr {
        var expr: Expr = primary()

        while (true) {
            if (match(LEFT_PAREN)) {
                expr = finishCall(expr)
            } else {
                break
            }
        }

        return expr

    }

    private fun finishCall(callee: Expr): Expr {
        val arguments = buildList {
            if (!check(RIGHT_PAREN)) do {
                if (size >= 255) issues.error(peek(), "Can't have more than 255 arguments.")
                add(expression())
            } while (match(COMMA))
        }
        val paren = consume(RIGHT_PAREN, "Expect ')' after arguments.")
        return Expr.Call(callee, paren, arguments)
    }

    private fun primary(): Expr = when {
        match(FALSE) -> Expr.Literal(false, previous())
        match(TRUE) -> Expr.Literal(true, previous())
        match(NIL) -> Expr.Literal(null, previous())
        match(NUMBER, STRING) -> previous().let { Expr.Literal(it.literal, it) }
        match(IDENTIFIER) -> Expr.Variable(previous())
        match(LEFT_PAREN) -> {
            val paren = previous()
            val first = expression()
            if (match(COMMA)) {
                val elements = buildList {
                    add(first)
                    do add(expression()) while (match(COMMA))
                }
                val close = consume(RIGHT_PAREN, "Expect ')' after tuple elements.")
                Expr.Tuple(paren, elements, close)
            } else {
                val close = consume(RIGHT_PAREN, "Expect ')' after expression.")
                Expr.Grouping(paren, first, close)
            }
        }

        else -> throw parseError(peek(), "Expect expression.")
    }

    private fun synchronize() {
        advance()
        while (!isAtEnd()) {
            if (previous().type == SEMICOLON) return
            when (peek().type) {
                CLASS, FUN, VAR, FOR, IF, WHILE, PRINT, RETURN -> return
                else -> {}
            }
            advance()
        }
    }

    private fun consume(type: TokenType, message: String): Token {
        if (check(type)) return advance()
        throw parseError(peek(), message)
    }

    private fun parseError(token: Token, message: String): ParseError {
        issues.error(token, message)
        return ParseError()
    }

    private fun match(vararg types: TokenType): Boolean {
        return types.any { type -> check(type).also { if (it) advance() } }
    }

    private fun check(type: TokenType): Boolean {
        if (isAtEnd()) return false
        return peek().type == type
    }

    private fun advance(): Token {
        if (!isAtEnd()) current++
        return previous()
    }

    private fun isAtEnd() = peek().type == EOF
    private fun peek() = tokens[current]
    private fun previous() = tokens[current - 1]

    class ParseError : RuntimeException()
}