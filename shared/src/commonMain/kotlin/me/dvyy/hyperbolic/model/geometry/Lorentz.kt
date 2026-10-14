package me.dvyy.hyperbolic.model.geometry

import korlibs.math.geom.Matrix3
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint

/**
 * TODO this is llm-generated as a placeholder, finish writing out in report first then rewrite this to the method I find there.
 *
 * Lorentz transformation (a pure boost along the geodesic) mapping [from] onto [to].
 *
 * With <a, b> the Minkowski product (signature +,+,-) and s = from + to:
 *   M v = v - 2 <from, v> to + <s, v> s / (1 - <from, to>)
 * Check: M from = from + 2 to - s = to.
 */
fun translation(from: HyperbolicPoint, to: HyperbolicPoint): Matrix3 {
    val p = from.toVector()
    val q = to.toVector()
    val s = p + q
    val k = 1f / (1f - (from dotM to))
    // <p, .> and <s, .> as row vectors: the metric flips the sign of the last component
    val jp = floatArrayOf(p.x, p.y, -p.z)
    val js = floatArrayOf(s.x, s.y, -s.z)
    val qa = floatArrayOf(q.x, q.y, q.z)
    val sa = floatArrayOf(s.x, s.y, s.z)
    val m = FloatArray(9)
    for (i in 0 until 3) for (j in 0 until 3) {
        m[i * 3 + j] = (if (i == j) 1f else 0f) - 2f * qa[i] * jp[j] + k * sa[i] * js[j]
    }
    return Matrix3.fromRows(
        m[0], m[1], m[2],
        m[3], m[4], m[5],
        m[6], m[7], m[8],
    )
}