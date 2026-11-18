package me.dvyy.hyperbolic.algebra

object AlgLang {
    var hadError = false
    var hadRuntimeError = false
//    private val interpreter = Interpreter()

    fun parse(source: String): List<Stmt?> {
        val scanner = Scanner(source)
        val tokens = scanner.scanTokens()
        val parser = Parser(tokens)
        val statements = parser.parse()
        return statements
    }

    fun runSource(source: String) {
        val scanner = Scanner(source)
        val tokens = scanner.scanTokens()
        val parser = Parser(tokens)
        val statements = parser.parse()
        if (hadError) error("Had errors while running program!")
//        interpreter.interpret(statements.filterNotNull())
    }

    fun error(line: Int, message: String?) {
        report(line, "", message)
    }

    fun error(token: Token, message: String?) {
        if (token.type == TokenType.EOF) {
            report(token.line, " at end", message);
        } else {
            report(token.line, " at '${token.lexeme}'", message);
        }
    }

    fun runtimeError(error: Interpreter.RuntimeError) {
        //TODO print as error
        println("${error.message}\n[line ${error.token.line}]")
        hadRuntimeError = true
    }

    private fun report(
        line: Int, where: String,
        message: String?,
    ) {
        println("[line $line] Error$where: $message")
        hadError = true
    }
}


