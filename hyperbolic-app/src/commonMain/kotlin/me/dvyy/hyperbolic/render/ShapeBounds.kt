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
 * [samples] caches the screen-to-hyperbolic conversions, share it between all shapes drawn with the same viewport.
 *
 * Nothing here depends on the shape or the projection: it only needs [HyperbolicShape.signedDistance] and a way to go
 * from a point on screen back to a hyperbolic point. Since the search starts from the screen, it also never looks at
 * the parts of a shape that are off screen.
 *
 * see docs/content/technical/topics/optimal-quads.typ
 */
context(viewport: Viewport)
fun calculateBoundingQuad(shape: HyperbolicShape, samples: ScreenSamples): BoundingRect<NDC>? {
    val bounds = LatticeBounds()
    val startSize = LATTICE_SIZE / START_TILES
    for (i in 0 until START_TILES) for (j in 0 until START_TILES) {
        cover(shape, samples, i * startSize, j * startSize, startSize, depth = 0, bounds)
    }
    return bounds.toNdc()
}

/**
 * Hyperbolic points under a grid of [LATTICE_SIZE] + 1 by [LATTICE_SIZE] + 1 points spread over the screen, computed
 * the first time they're asked for.
 *
 * Every tile corner and centre that [cover] visits is one of these points: neighbouring tiles share corners, and each
 * corner of a quarter is a corner or the centre of its parent tile. They don't depend on the shape either, so one
 * instance can serve every shape in a frame. Call [reset] whenever the viewport changes (simplest: once per frame).
 */
class ScreenSamples {
    private val points = arrayOfNulls<HyperbolicPoint>(SIDE * SIDE)
    private val computed = BooleanArray(SIDE * SIDE)

    fun reset() = computed.fill(false)

    /** The hyperbolic point under lattice point ([i], [j]), see [toHyperbolic]. */
    context(viewport: Viewport)
    operator fun get(i: Int, j: Int): HyperbolicPoint? {
        val index = i * SIDE + j
        if (!computed[index]) {
            points[index] = toHyperbolic(latticeToNdc(i, j))
            computed[index] = true
        }
        return points[index]
    }

    private companion object {
        const val SIDE = LATTICE_SIZE + 1
    }
}

/**
 * Includes every tile in [bounds] that may contain part of [shape]. Tiles are given in [ScreenSamples] lattice units:
 * the square from ([x0], [y0]) to ([x0] + [size], [y0] + [size]).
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
private fun cover(
    shape: HyperbolicShape,
    samples: ScreenSamples,
    x0: Int,
    y0: Int,
    size: Int,
    depth: Int,
    bounds: LatticeBounds,
) {
    // Use the centre as c when it's on the model, otherwise the first corner that is (tiles straddling the model's
    // edge). Points that miss the model are left out, see [tileRadius].
    val half = size / 2
    var c: HyperbolicPoint? = null
    var hits = 0
    var rho = 0.0
    for (k in 0 until 5) {
        val point = samples[x0 + POINT_OFFSETS_X[k] * half, y0 + POINT_OFFSETS_Y[k] * half] ?: continue
        hits++
        if (c == null) c = point else rho = maxOf(rho, tileRadius(c, point))
    }
    // Shortcut: if none of the five points hit the model, assume the whole tile misses it, see [START_TILES]
    if (c == null) return

    val sd = shape.signedDistance(c)
    // If some points missed the model, ρ only covers the part we hit, which can be far too small (e.g. a large tile
    // with the whole hyperboloid inside it, hitting only its centre). Only trust it once tiles are as small as they get.
    val trustRho = hits == 5 || depth == MAX_DEPTH
    if (trustRho && sd < -rho) return
    if (trustRho && sd > rho) return bounds.include(x0, y0, size)

    if (depth == MAX_DEPTH) return bounds.include(x0, y0, size)
    for (i in 0..1) for (j in 0..1) cover(shape, samples, x0 + i * half, y0 + j * half, half, depth + 1, bounds)
}

/** Centre first, then the corners, in units of half a tile. */
private val POINT_OFFSETS_X = intArrayOf(1, 0, 2, 2, 0)
private val POINT_OFFSETS_Y = intArrayOf(1, 0, 0, 2, 2)

/** Bounding box of the kept tiles, in lattice units, so nothing gets allocated per tile. */
private class LatticeBounds {
    var minX = Int.MAX_VALUE
    var minY = Int.MAX_VALUE
    var maxX = Int.MIN_VALUE
    var maxY = Int.MIN_VALUE

    fun include(x0: Int, y0: Int, size: Int) {
        minX = minOf(minX, x0)
        minY = minOf(minY, y0)
        maxX = maxOf(maxX, x0 + size)
        maxY = maxOf(maxY, y0 + size)
    }

    fun toNdc(): BoundingRect<NDC>? =
        if (minX > maxX) null else BoundingRect(latticeToNdc(minX, minY), latticeToNdc(maxX, maxY))
}

private fun latticeToNdc(i: Int, j: Int) = Vec2<NDC>(-1.0 + 2.0 * i / LATTICE_SIZE, -1.0 + 2.0 * j / LATTICE_SIZE)

/**
 * Hyperbolic distance from [center] to a [corner] of the tile. The largest of these covers the tile.
 *
 * Why the corners are enough in flat projections: hyperbolic balls are Euclidean disks in both the Poincaré disk
 * and the upper half plane, and ellipses in Klein and Gans (a plane section of the hyperboloid, projected centrally
 * or orthographically), so they are convex on the chart. The camera maps the chart to the screen with a
 * homography, which sends the tile to a convex quadrilateral: the convex hull of its corners. A convex ball holding
 * all four corners therefore holds the whole tile.
 *
 * Shortcuts, so this is not always conservative:
 * - On the hyperboloid and hemisphere, the tile's preimage is a patch of a curved surface, not the hull of its corners, so the ball
 *   can miss a little of it. Strokes/anti-aliasing padding added by the caller hide this in practice.
 * - Corners that miss the model (null from [toHyperbolic]) are dropped, so at the smallest tile size, tiles straddling
 *   the edge of the model only account for the part we did hit (see `trustRho` in [cover]).
 */
private fun tileRadius(center: HyperbolicPoint, corner: HyperbolicPoint): Double = center.distanceTo(corner)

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

/** Lattice points per side of the screen (minus one): fine enough that the centres of the smallest tiles land on it. */
private const val LATTICE_SIZE = START_TILES shl (MAX_DEPTH + 1)

/**
 * The hyperboloid is drawn up to t = 4 (see `HyperboloidProjection` in hyperbolic.slang, keep these in sync).
 * We go a little past that so the quad isn't cut right at the rim where strokes and anti-aliasing still draw.
 */
private const val HYPERBOLOID_MAX_T = 4.1
