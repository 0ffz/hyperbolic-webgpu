package me.dvyy.engine.math

data class BoundingRect<S : Space>(
    val min: Vec2<S>,
    val max: Vec2<S>,
) {
    val width get() = max.x - min.x
    val height get() = max.y - min.y
    fun include(point: Vec2<S>): BoundingRect<S> {
        return BoundingRect(min(min, point), max(max, point))
    }

    fun include(bounds: BoundingRect<S>): BoundingRect<S> {
        return BoundingRect(min(min, bounds.min), max(max, bounds.max))
    }

    /** Grows the rectangle by [amount] on every side, per axis. */
    fun inflate(amount: Vec2<S>): BoundingRect<S> = BoundingRect(min - amount, max + amount)

    companion object {
        /** Returns a minimal rectangle that bounds [p1] and [p2]*/
        fun <S : Space> of(p1: Vec2<S>, p2: Vec2<S>): BoundingRect<S> {
            return BoundingRect(min(p1, p2), max(p1, p2))
        }

        /** The whole [NDC] square. */
        val fullscreen get() = BoundingRect<NDC>(Vec2(-1f, -1f), Vec2(1f, 1f))
    }
}