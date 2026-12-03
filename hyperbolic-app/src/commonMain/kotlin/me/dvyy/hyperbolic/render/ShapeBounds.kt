package me.dvyy.hyperbolic.render

import me.dvyy.engine.math.BoundingRect
import me.dvyy.engine.math.NDC
import me.dvyy.engine.math.Vec2
import me.dvyy.engine.math.distanceTo
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.HyperbolicShape
import me.dvyy.hyperbolic.model.primitive.Triangle

//TODO llm-generated: Previously I was calculating exact bounds for circles and lines but this added a lot of math that was partly unique to each projection,
// this is a prototype made by an llm for a subdivision, sort of quad-tree approach which seems much better and only relies on SDFs and projected positions.
// Need to update the docs to reflect this new method and go over it myself
// Seems mostly based on https://www.mattkeeter.com/research/mpr/keeter_mpr20.pdf
/**
 * Finds a bounding quad for correctly displaying this shape in the current projection, or null when no part of it
 * is on screen. Stroke/anti-aliasing padding is left to the caller.
 *
 * Works by splitting the screen into tiles and using the shape's signed distance to decide, per tile, whether the
 * shape is certainly absent, certainly present, or unknown. Unknown tiles get split into quarters and tested again
 * (see [cover]). The result is the bounding box of every tile that wasn't ruled out.
 *
 * Nothing here depends on the shape or the projection: it only needs [HyperbolicShape.signedDistance] and a way to go
 * from a point on screen back to a hyperbolic point. Since the search starts from the screen, it also never looks at
 * the parts of a shape that are off screen.
 *
 * see docs/content/technical/topics/optimal-quads.typ
 */
context(viewport: Viewport)
fun calculateBoundingQuad(shape: HyperbolicShape): BoundingRect<NDC>? {
    var bounds: BoundingRect<NDC>? = null
    for (tile in BoundingRect.fullscreen.grid(START_TILES)) {
        cover(shape, tile, depth = 0) { kept -> bounds = bounds?.include(kept) ?: kept }
    }
    return bounds
}

/**
 * Calls [keep] with every part of [tile] that may contain part of [shape].
 *
 * Let c be the hyperbolic point under the tile's centre, and ρ the largest hyperbolic distance from c to the points
 * under the tile's corners. The ball B(c, ρ) then covers the whole tile (see [tileRadius]). Any of the five points
 * works as c: for a tile straddling the edge of the model, whose centre misses it, we use a corner instead. The signed distance tells
 * us how far c is from the shape's boundary, so:
 * - sd(c) < -ρ: c is outside, and further from the shape than any point of the tile is from c. The tile is empty.
 * - sd(c) > ρ: c is inside, deeper than the ball reaches, so the shape covers the whole tile.
 * - otherwise the boundary might pass through the tile, so split it, or keep it once it's small enough.
 *
 * This only needs signedDistance to never overestimate the distance to the shape. Being exact isn't required:
 * [Triangle]'s underestimates outside the triangle, which just means a few more splits.
 */
context(viewport: Viewport)
private fun cover(shape: HyperbolicShape, tile: BoundingRect<NDC>, depth: Int, keep: (BoundingRect<NDC>) -> Unit) {
    // The tile's centre and corners, leaving out the ones that miss the model
    val points = (listOf(tile.center) + tile.corners).mapNotNull { toHyperbolic(it) }
    // Shortcut: if none of the five points hit the model, assume the whole tile misses it, see [START_TILES]
    if (points.isEmpty()) return

    // Use the centre as c when it's on the model, otherwise any point that is (tiles straddling the model's edge)
    val c = points.first()
    val rho = tileRadius(c, points)
    val sd = shape.signedDistance(c)
    // If some points missed the model, ρ only covers the part we hit, which can be far too small (e.g. a large tile
    // with the whole hyperboloid inside it, hitting only its centre). Only trust it once tiles are as small as they get.
    val trustRho = points.size == 5 || depth == MAX_DEPTH
    if (trustRho && sd < -rho) return
    if (trustRho && sd > rho) return keep(tile)

    if (depth == MAX_DEPTH) return keep(tile)
    for (quarter in tile.grid(2)) cover(shape, quarter, depth + 1, keep)
}

/**
 * Hyperbolic radius around [center] covering the tile, given the points under its corners in [points].
 *
 * Why the corners are enough in flat projections: hyperbolic balls are Euclidean disks in both the Poincaré disk
 * and the upper half plane, so they are convex on the chart. The camera maps the chart to the screen with a
 * homography, which sends the tile to a convex quadrilateral: the convex hull of its corners. A convex ball holding
 * all four corners therefore holds the whole tile.
 *
 * Shortcuts, so this is not always conservative:
 * - On the hyperboloid, the tile's preimage is a patch of a curved surface, not the hull of its corners, so the ball
 *   can miss a little of it. Strokes/anti-aliasing padding added by the caller hide this in practice.
 * - Corners that miss the model (null from [toHyperbolic]) are dropped, so at the smallest tile size, tiles straddling
 *   the edge of the model only account for the part we did hit (see `trustRho` in [cover]).
 */
private fun tileRadius(center: HyperbolicPoint, points: List<HyperbolicPoint>): Double =
    points.maxOf { center.distanceTo(it) }

/** The hyperbolic point under [ndc], or null if it isn't on the visible part of the model. */
context(viewport: Viewport)
private fun toHyperbolic(ndc: Vec2<NDC>): HyperbolicPoint? {
    val point = viewport.pxToHyperbolic(viewport.ndcToPx(ndc)) ?: return null
    // The hyperboloid continues past where it's drawn, treat that part as off the model
    if (viewport.projection is Projection.Hyperboloid && point.t > HYPERBOLOID_MAX_T) return null
    // Flat projections clamp points past the ideal boundary back inside instead of returning null. Those land
    // somewhere else on screen when projected back, so we can catch them without knowing how each projection clamps.
    if (viewport.worldSpaceToNDC(viewport.projection.toWorld(point)).distanceTo(ndc) > ROUND_TRIP_TOLERANCE) return null
    return point
}

/** How far (in NDC) a point may move when converted to hyperbolic and back, before we call it clamped. */
private const val ROUND_TRIP_TOLERANCE = 1e-6

/**
 * Tiles per side to start from. Starting finer than 1 matters because of the shortcut in [cover] which skips tiles
 * whose five points all miss the model: the edge of the model can still poke into such a tile between its corners.
 * The smaller the tile, the thinner that missed sliver (about 0.008 NDC for 8 tiles across the Poincaré disk).
 */
private const val START_TILES = 8

/** Times a tile can be split, each halving its size: 8 tiles over 2 NDC, split 4 times, gives leaves of ~0.016 NDC. */
private const val MAX_DEPTH = 4

/**
 * The hyperboloid is drawn up to t = 4 (see `HyperboloidProjection` in hyperbolic.slang, keep these in sync).
 * We go a little past that so the quad isn't cut right at the rim where strokes and anti-aliasing still draw.
 */
private const val HYPERBOLOID_MAX_T = 4.1

private val BoundingRect<NDC>.center get() = (min + max) * 0.5

private val BoundingRect<NDC>.corners
    get() = listOf(min, Vec2(max.x, min.y), max, Vec2(min.x, max.y))

/** Splits into [n] × [n] equal tiles. */
private fun BoundingRect<NDC>.grid(n: Int): List<BoundingRect<NDC>> {
    val size = Vec2<NDC>(width / n, height / n)
    return (0 until n).flatMap { i ->
        (0 until n).map { j ->
            val tileMin = min + Vec2(size.x * i, size.y * j)
            BoundingRect(tileMin, tileMin + size)
        }
    }
}
