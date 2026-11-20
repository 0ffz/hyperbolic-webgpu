package me.dvyy.hyperbolic.model.construction

import korlibs.math.roundDecimalPlaces
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import me.dvyy.engine.ui.text.AnnotatedString
import me.dvyy.engine.ui.text.TextStyle
import me.dvyy.engine.ui.text.buildAnnotatedString
import me.dvyy.engine.ui.theme.ColorScheme
import me.dvyy.hyperbolic.algebra.*
import me.dvyy.hyperbolic.model.geometry.LorentzMatrix
import me.dvyy.hyperbolic.model.geometry.asHyperbolic
import me.dvyy.hyperbolic.model.geometry.dotL
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import kotlin.math.sqrt

data class CodeCell(val id: Int, val text: String) {
    val tokens: List<Token> by lazy { Scanner(text).scanTokens() }
    val parsed by lazy { Parser(tokens).parse() }
    val declaration = parsed.filterIsInstance<Stmt.Var>().firstOrNull()

    var cachedTheme: ColorScheme? = null
    var cachedString: AnnotatedString? = null
    fun annotatedString(theme: ColorScheme): AnnotatedString {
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

/**
 * A construction of hyperbolic shapes. This allows creating shapes in terms of previously constructed shapes.
 *
 * Edits apply to [state] right away, but only enter the undo history on [commit],
 * so a continuous edit like a drag can update every frame and still undo as one step.
 */
class Construction {
    var state = ConstructionState()
        private set

    var nameToPrimitiveMap = persistentMapOf<String, Primitive>()

    data class VariableRef(val cell: CodeCell, val statement: Stmt.Var)


    fun addCells(vararg text: String) {
        var nextId = state.nextCellId
        state = state.copy(cells = state.cells.mutate { list ->
            text.forEach {
                list.add(CodeCell(nextId++, it))
            }
        }, nextCellId = nextId)
    }

    fun updateCell(line: Int, text: String) {
        //TODO persistent ids for easier dependency recalculation
//        val id = state.cells.getOrNull(line)?.id ?: state.nextCellId // keep same id if line exists, or get next one
        val newList = state.cells.set(line, CodeCell(line, text))
        state = state.copy(cells = newList)
    }

    fun updateFreePoint(name: String, value: HyperbolicPoint) {
        state.declarations[name]?.let { (cell, variable) ->
            val call = variable.initializer as Expr.Call
            val startPoint = (call.callee as Expr.Variable).name.end
            val endPoint = call.paren.end
            val new = StringBuilder(cell.text)
            new.setRange(startPoint, endPoint, "(${value.x.roundDecimalPlaces(2)}, ${value.y.roundDecimalPlaces(2)})")
            updateCell(cell.id, new.toString())
            evaluate()
        }
    }

    fun evaluate() {
        val interpreter = Interpreter().apply {
            globals.apply {
                define("pt", nativeLoxCallable(2) {
                    HyperbolicPoint(it[0] as Double, it[1] as Double).also { println("Point $it") }
                })
                define("line", nativeLoxCallable(2) {
                    Primitive.Geodesic((it[0] as HyperbolicPoint), (it[1] as HyperbolicPoint))
                })
                define("midpoint", nativeLoxCallable(2) {
                    val a = it[0] as HyperbolicPoint
                    val b = it[1] as HyperbolicPoint
                    val sum = a.toVector() + b.toVector()
                    (sum / sqrt(-(sum dotL sum))).asHyperbolic()
                })
                define("triangle", nativeLoxCallable(3) {
                    val a = it[0] as HyperbolicPoint
                    val b = it[1] as HyperbolicPoint
                    val c = it[2] as HyperbolicPoint
                    Primitive.Triangle(a, b, c)
                })
                define("circle", nativeLoxCallable(2) {
                    val center = it[0] as HyperbolicPoint
                    val rad = it[1] as Double
                    Primitive.Circle(center, rad)
                })
                define("boost", nativeLoxCallable(1) {
                    val length = it[0] as Double
                    LorentzMatrix.xAxisTranslation(length)
                })
                define("mul", nativeLoxCallable(2) {
                    val transform = it[0] as LorentzMatrix
                    val shape = it[1] as Primitive
                    transform * shape
                })
            }
        }
        state.cells.forEach {
            val parser = Parser(it.tokens)
            val parsed = parser.parse().filterNotNull()
            interpreter.interpret(parsed) //TODO catch errors on any line and stop
        }
        val mutated = nameToPrimitiveMap.mutate {
            it.clear()
            interpreter.globals.getAll().forEach { (key, value) ->
                if (value is Primitive) it[key] = value
            }
        }
        nameToPrimitiveMap = mutated
    }

    init {
        addCells(
            "var a = pt(0, 1);",
            "var M = boost(1);",
            "var b = mul(M, a);",
            "var l = line(a, b);",
            "var c = (0, 1);",
        )

        evaluate()
    }

    /** State at the last [commit], what [undo] returns to while there are uncommitted edits. */
    private var committed = state
    private val undoStack = ArrayDeque<ConstructionState>()
    private val redoStack = ArrayDeque<ConstructionState>()

    val primitives = mutableListOf<Primitive>()
    val selectedPoints = mutableSetOf<String>()

    //TODO extend to any shape
    fun select(point: String) {
//        selectedPoints += point
    }

    fun deselectAll() {
        selectedPoints.clear()
    }

    inline fun <reified T : Primitive> forEach(block: (name: String, primitive: T) -> Unit) {
        for ((handle, primitive) in nameToPrimitiveMap) {
            if (primitive is T) {
                block(handle, primitive)
            }
        }
    }

//    fun nameOf(handle: Var<*>): String = state.expressions[handle]?.name ?: "?"

//    fun <T : Primitive> add(name: String, primitive: T) {
//        state = state.copy(expressions = state.expressions.put(name, primitive), nextId = state.nextId + 1)
//    }
//
//    fun freePoint(coordinates: HyperbolicPoint = HyperbolicPoint(0f, 0f)): Var<HyperbolicPoint> {
//        val name = state.nextPoint
//        state = state.copy(nextPoint = name + 1)
//        return add(name.toString(), Expressions.freePoint(coordinates.x.lit, coordinates.y.lit))
//    }

    //    fun triangle(a: ConstructionHandle<HyperbolicPoint>, b: ConstructionHandle<HyperbolicPoint>, c: ConstructionHandle<HyperbolicPoint>): ConstructionHandle<Triangle> {
//        val name = state.nextTriangle
//        state = state.copy(nextTriangle = name + 1)
//        return add(name.toString(), Expression.Triangle(a, b, c))
//    }
//    /**
//     * Values of each [Var] evaluated for [cachedFor]. States are immutable and every edit makes a new one,
//     * so comparing by identity is enough to know when the cache is stale. Each [Var] then evaluates once per edit
//     * instead of once per lookup (and once per path through the dependency graph).
//     */
//    private val cache = HashMap<Var<*>, Any?>()
//    private var cachedFor: ConstructionState? = null
//

//    operator fun <T> get(handle: Atom<T>): T {
//        return when (handle) {
//            is Literal<T> -> handle.value
//            is Var<T> -> {
//                if (cachedFor !== state) {
//                    cache.clear()
//                    cachedFor = state
//                }
//                // Not getOrPut: evaluating recursively fills in dependencies, and the value may be null
//                if (handle in cache) cache[handle] as T
//                else (state.expressions[handle]?.expression?.evaluate() as T).also { cache[handle] = it }
//            }
//        }
//    }
//
//    operator fun <T> set(handle: Var<T>, expression: Expression<*, T>) {
//        state = state.copy(expressions = state.expressions.put(handle, Assignment(handle, nameOf(handle), expression)))
//    }

    /** Removes [handle] along with every shape that (transitively) depends on it. */
//    fun <T> remove(handle: Var<T>) {
//        val removed = mutableSetOf<Var<*>>(handle)
//        // Dependencies can point at later shapes (e.g. a slot reassigned by drag-and-drop), so loop until stable
//        do {
//            val before = removed.size
//            for ((other, entry) in state.expressions) {
//                if (other !in removed && entry.expression.uses.any { it in removed }) removed += other
//            }
//        } while (removed.size != before)
//        state = state.copy(expressions = state.expressions.mutate { shapes -> removed.forEach { shapes.remove(it) } })
//    }

    /** Records the current state as one undo step, if anything changed since the last commit. */
    fun commit() {
        if (state == committed) return
        undoStack.addLast(committed)
        redoStack.clear()
        committed = state
    }

    /** Commits the current state and forgets all history, e.g. after setting up an initial construction. */
    fun clearHistory() {
        committed = state
        undoStack.clear()
        redoStack.clear()
    }

    fun undo() {
        commit()
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(state)
        state = previous
        committed = previous
        evaluate()
    }

    fun redo() {
        // Uncommitted edits would be lost by jumping forward, so treat them as a new branch instead
        if (state != committed) return commit()
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(state)
        state = next
        committed = next
        evaluate()
    }

    private var builtFor: ConstructionState? = null

    /** Rebuilds [primitives], only when [state] changed since the last build. */
    fun build() {
        if (builtFor === state) return
        builtFor = state
        primitives.clear()
        primitives.add(Primitive.Background)
        for ((_, entry) in nameToPrimitiveMap) {
            val primitive = entry
            primitives.add(primitive)
        }
    }

//    fun <T : Primitive> expressionFor(handle: ConstructionHandle<T>): Expression<T> {
//        return state.expressions[handle]?.expression as Expression<T>
//    }

//    val freePoint = expr2({ a: Variable, b: Variable ->
//        HyperbolicPoint(a.value.toFloat(), b.value.toFloat())
//    })

    fun drag(e: Expr) {
        when (e) {
            is Expr.Assign -> {
                if (e.value is Expr.Call) {
                    if (e.value.arguments.all { it is Expr.Literal }) {
                        e.value.arguments.map { (it as Expr.Literal).value as Double }
                    }
                }
            }

            else -> {}
        }
    }

    fun applyTransform(rootHandle: Var<*>, original: ConstructionState, lorentzMatrix: LorentzMatrix) {
        val visited = mutableSetOf<Var<*>>()
        val leaves = mutableSetOf<Var<HyperbolicPoint>>()

        // Collect all free points, we call them "leaves" here
        fun collectLeaves(handle: Var<*>) {
            if (visited.contains(handle)) return
            visited.add(handle)
//            val expr = state.expressions[handle]?.expression ?: return
//            if (expr.type == Expressions.freePoint) {
////                TODO("Type safety")
//                leaves.add(handle as Var<HyperbolicPoint>)
//            }
//            expr.uses.forEach { collectLeaves(it) }
        }
        collectLeaves(rootHandle)

        // Apply our lorentz transform to any free points we found
//        state = original.copy(expressions = original.expressions.mutate { shapes ->
//            for (freePoint in leaves) {
//                val assignment = shapes[freePoint] ?: continue
//                val before = assignment.expression.evaluate() as HyperbolicPoint
//                val after = lorentzMatrix * before
//                shapes[freePoint] = Assignment(freePoint, assignment.name, Expressions.freePoint(after.x.lit, after.y.lit))
//            }
//        })
    }
}

