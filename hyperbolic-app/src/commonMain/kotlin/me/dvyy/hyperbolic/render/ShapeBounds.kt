package me.dvyy.hyperbolic.render

import me.dvyy.engine.math.*
import me.dvyy.hyperbolic.model.geometry.*
import me.dvyy.hyperbolic.model.primitive.*
import kotlin.math.*

/**
 * Finds a bounding quad for correctly displaying this shape in the current projection
 * by sampling hyperbolic points on or in the shape and projecting them, then bounding the result.
 *
 * The result is clamped to the screen. Returns null when no part of the shape is on screen,
 * so the caller can skip drawing it. Stroke/anti-aliasing padding is left to the caller.
 *
 * see docs/content/technical/topics/optimal-quads.typ
 */
context(viewport: Viewport)
fun calculateBoundingQuad(shape: HyperbolicShape, samples: Int = 50): BoundingRect<NDC>? {
    val proj = viewport.projection
    var bounds = emptyBounds()
    var anyBehindCamera = false
    // The hyperboloid is only drawn up to a height, so only sample what can show up on screen
    val maxT = if (proj is Projection.Hyperboloid) HYPERBOLOID_SAMPLE_MAX_T else Double.POSITIVE_INFINITY
    sampleShape(shape, samples, maxT) {
        val clip = viewport.viewProjectionMatrix * proj.toWorld(it).withW(1.0)
        // Behind the camera the perspective divide flips the point to the wrong side of the screen.
        if (clip.w <= 0.0) anyBehindCamera = true
        else bounds = bounds.include(clip.perspectiveDivide().xy)
    }
    if (bounds.isEmpty) return null
    // Part in front of the camera and part behind: its projection reaches off to infinity, so be safe.
    if (anyBehindCamera) return BoundingRect.fullscreen
    return bounds.clampedToScreen()
}

//TODO llm-generated, review sampling logic, see if we can simplify to reuse code across shapes,
// move some of the helpers written here to their respective classes after review
/**
 * Samples points on (and, for filled shapes, inside) [shape] on the hyperboloid.
 * [count] is the number of samples along each edge or around each ring.
 *
 * Only points with t <= [maxT] are given, i.e. the part of the shape inside the cap of the hyperboloid below that
 * height. Filled shapes that cross the cap's rim also get the points of the rim that lie inside them, so the bounds
 * still reach the rim where the shape is cut off rather than stopping at the last sample inside.
 */
private inline fun sampleShape(shape: HyperbolicShape, count: Int, maxT: Double, block: (HyperbolicPoint) -> Unit) {
    when (shape) {
        is HyperbolicPoint -> if (shape.t <= maxT) block(shape)
        // Lines clip themselves exactly, see sampleLine
        is Geodesic -> sampleLine(shape, count, maxT, block)
        is Triangle -> sampleTriangle(shape, count) { if (it.t <= maxT) block(it) }
        is Circle -> sampleCircle(shape, count, { if (it.t <= maxT) block(it) })
    }
    if (maxT.isFinite() && (shape is Triangle || shape is Circle)) {
        sampleRim(maxT, RIM_SAMPLES) { if (shape.signedDistance(it) >= 0) block(it) }
    }
}

/**
 * Samples the whole (infinite) line. Starts from the point on the line closest to the origin and walks out to
 * hyperbolic distance s on each side, with s = 2 atanh(τ) for τ evenly spaced. That's the distance from the origin
 * to Poincaré radius τ, so samples come out roughly evenly spaced on screen in the disk instead of bunching up.
 * [MAX_TAU] stops just short of the ideal points.
 *
 * With a finite [maxT], only the part of the line with t <= maxT is sampled, end to end. A point's t is cosh of its
 * distance from the origin, so by the hyperbolic Pythagorean theorem the point at distance s from the foot has
 * t = cosh(d) cosh(s) = foot.t cosh(s). The line therefore leaves the cap at s = ±acosh(maxT / foot.t).
 */
private inline fun sampleLine(line: Geodesic, count: Int, maxT: Double, block: (HyperbolicPoint) -> Unit) {
    val n = line.normal
    // Foot of the origin o = (0, 0, 1) on the line: drop o's n-component, then rescale back onto H².
    // (same as Geodesic.pointsOnLine, with o dotL n = -n.z)
    val s = -n.z
    val foot = (Vec3<Lorentz>(0.0, 0.0, 1.0) - n * s) / sqrt(1 + s * s)
    // Unit tangent along the line at the foot
    val dir = (n crossL foot).normalizedSpacelike()
    // The whole line is above the cap
    if (foot.z > maxT) return
    val maxTau = minOf(MAX_TAU, tanh(acosh(maxT / foot.z) / 2))
    for (i in 0 until count) {
        val tau = maxTau * (2.0 * i / (count - 1) - 1.0)
        val dist = 2.0 * atanh(tau)
        block((foot * cosh(dist) + dir * sinh(dist)).asHyperbolic())
    }
}

/**
 * Samples a barycentric grid over the triangle, edges included. Positive combinations αA + βB + γC of the corners,
 * rescaled back onto H², fill exactly the geodesic triangle (it's a straight-line triangle in the Klein model).
 * The interior matters for 3D views, where the surface can bulge past its edges on screen.
 *
 * Takes about count²/2 samples.
 */
private inline fun sampleTriangle(triangle: Triangle, count: Int, block: (HyperbolicPoint) -> Unit) {
    val a = triangle.a.toVector()
    val b = triangle.b.toVector()
    val c = triangle.c.toVector()
    val steps = count - 1
    for (i in 0..steps) for (j in 0..steps - i) {
        val k = steps - i - j
        block(onHyperboloid(a * i.toDouble() + b * j.toDouble() + c * k.toDouble()).asHyperbolic())
    }
}

/**
 * Samples rings of hyperbolic radius r·k/rings around the centre, filling the disk.
 * p(θ) = C cosh r + (E₁ cos θ + E₂ sin θ) sinh r, where E₁, E₂ are orthonormal tangent vectors at C.
 */
private inline fun sampleCircle(circle: Circle, count: Int, block: (HyperbolicPoint) -> Unit, rings: Int = 4) {
    val center = circle.center.toVector()
    // Project the x-axis onto the tangent plane at C (Lorentz-orthogonal to C, using C∘C = -1), then complete the basis.
    val xAxis = Vec3<Lorentz>(1.0, 0.0, 0.0)
    val e1 = (xAxis + center * (xAxis dotL center)).normalizedSpacelike()
    val e2 = (center crossL e1).normalizedSpacelike()
    block(circle.center)
    for (ring in 1..rings) {
        val r = circle.radius * ring / rings
        for (i in 0 until count) {
            val theta = 2 * PI * i / count
            block((center * cosh(r) + (e1 * cos(theta) + e2 * sin(theta)) * sinh(r)).asHyperbolic())
        }
    }
}

/** Samples the circle where the hyperboloid reaches height [t], i.e. the rim of the cap below it. */
private inline fun sampleRim(t: Double, count: Int, block: (HyperbolicPoint) -> Unit) {
    val r = sqrt(t * t - 1)
    for (i in 0 until count) {
        val theta = 2 * PI * i / count
        block(HyperbolicPoint(r * cos(theta), r * sin(theta)))
    }
}

/** Rescales a future-pointing time-like vector onto the hyperboloid. */
private fun onHyperboloid(v: Vec3<Lorentz>): Vec3<Lorentz> = v / sqrt(-(v dotL v))

/**
 * The hyperboloid is drawn up to t = 4 (see `HyperboloidProjection` in hyperbolic.slang, keep these in sync).
 * Sampling goes a little past that, so the quad isn't cut right at the rim where strokes and anti-aliasing still draw.
 */
private const val HYPERBOLOID_SAMPLE_MAX_T = 4.1

/** Rim samples for filled shapes crossing the hyperboloid's cutoff. */
private const val RIM_SAMPLES = 128

/** Just short of the disk's boundary: a Poincaré radius of 0.9999 is about 9.9 from the origin. */
private const val MAX_TAU = 0.9999

/** A rectangle containing nothing, so including any point gives a rectangle around just that point. */
private fun emptyBounds() = BoundingRect<NDC>(
    Vec2(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY),
    Vec2(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY),
)

private val BoundingRect<NDC>.isEmpty get() = min.x > max.x || min.y > max.y

/** Intersects with the screen, or null if they don't overlap. */
private fun BoundingRect<NDC>.clampedToScreen(): BoundingRect<NDC>? {
    val screen = BoundingRect.fullscreen
    val clamped = BoundingRect(max(min, screen.min), min(max, screen.max))
    return clamped.takeUnless { it.isEmpty }
}
