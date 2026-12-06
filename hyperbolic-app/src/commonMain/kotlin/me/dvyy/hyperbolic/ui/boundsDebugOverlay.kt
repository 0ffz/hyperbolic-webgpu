package me.dvyy.hyperbolic.ui

import io.ygdrasil.webgpu.Color
import me.dvyy.engine.math.BoundingRect
import me.dvyy.engine.math.NDC
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.*
import me.dvyy.engine.ui.drawing.DrawScope
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.engine.ui.layout.dp
import me.dvyy.engine.ui.theme.Colors
import me.dvyy.engine.ui.theme.Tailwind
import me.dvyy.hyperbolic.render.*

/**
 * Debug overlay for `calculateBoundingQuad`, drawn with UI draw commands over the scene:
 * - tiles where the search stopped, filled by [TileResult] (split tiles are covered by their quarters),
 * - a ring on the point whose signed distance decided each tile (normally its centre, a corner near the model's edge),
 * - a dot on every screen point converted to hyperbolic, grey when it hit the model, red when it missed,
 * - each shape's final quad (before stroke padding) outlined in blue.
 *
 * Tiles from every shape are drawn on top of each other, so overlapping shapes stack their colours.
 */
context(viewport: Viewport)
fun GUI.boundsDebugOverlay(debug: BoundsDebug, samples: ScreenSamples) {
    var quads = 0
    var truncated = false

    // Leave room in the UI quad buffer (UiResources.drawData) for the rest of the UI
    fun budget(): Boolean = (quads++ < QUAD_BUDGET).also { if (!it) truncated = true }

    val counts = IntArray(TileResult.entries.size)
    var sampleCount = 0
    var missCount = 0

    // Same as constructionLabels: drawing on the root node crashes, so wrap it in a node
    row(Fill, Fill) {
        drawBehind {
            debug.forEachTile { min, max, result, _ ->
                counts[result.ordinal]++
                val (fill, border) = tileColors(result) ?: return@forEachTile
                if (budget()) ndcRect(BoundingRect(min, max), fill, border, borderWidth = 1f)
            }
            for (quad in debug.quads) if (budget()) {
                ndcRect(quad, Colors.transparent, Tailwind.sky.s500, borderWidth = 2f)
            }
            samples.forEachComputed { ndc, hit ->
                sampleCount++
                if (!hit) missCount++
                val p = ndc.px
                if (budget()) circle(p.x.toFloat(), p.y.toFloat(), 1.5f, if (hit) SAMPLE_HIT else SAMPLE_MISS)
            }
            debug.forEachTile { _, _, _, evaluated ->
                val p = (evaluated ?: return@forEachTile).px
                if (budget()) circle(
                    p.x.toFloat(), p.y.toFloat(), 3.5f,
                    color = Colors.transparent, borderColor = Tailwind.sky.s400, borderWidth = 1f,
                )
            }
        }
    }

    // Legend
    box(Fill, Fill, alignX = Align.End, alignY = Align.End) {
        surface(color = theme.surfaceContainer.copy(a = 0.85), padding = 8.dp) {
            column(gap = 2.dp) {
                text("Bounds debug (Ctrl+B)")
                for (result in TileResult.entries) {
                    row(gap = 6.dp, align = Align.Center) {
                        val colors = tileColors(result)
                        surface(
                            width = 12.dp, height = 12.dp,
                            color = colors?.first ?: Colors.transparent,
                            borderColor = colors?.second ?: theme.outline,
                            borderPx = 1f,
                        ) {}
                        text("${result.name}: ${counts[result.ordinal]}")
                    }
                }
                text("SDF evaluations: ${counts.sum() - counts[TileResult.OffModel.ordinal]}")
                text("Screen samples: $sampleCount ($missCount off model)")
                text("Quads: ${debug.quads.size}")
                if (truncated) text("Truncated at $QUAD_BUDGET draw quads", color = SAMPLE_MISS)
            }
        }
    }
}

/** Fill and border of a tile with [result], or null for tiles that aren't drawn. */
private fun tileColors(result: TileResult): Pair<Color, Color>? = when (result) {
    TileResult.OffModel -> Tailwind.red.s500.copy(a = 0.06) to Tailwind.red.s500.copy(a = 0.25)
    TileResult.Empty -> Tailwind.slate.s500.copy(a = 0.05) to Tailwind.slate.s500.copy(a = 0.3)
    TileResult.Full -> Tailwind.green.s500.copy(a = 0.25) to Tailwind.green.s600.copy(a = 0.6)
    TileResult.Boundary -> Tailwind.amber.s400.copy(a = 0.35) to Tailwind.amber.s600.copy(a = 0.8)
    TileResult.Split -> null
}

context(viewport: Viewport)
private fun DrawScope.ndcRect(rect: BoundingRect<NDC>, fill: Color, border: Color, borderWidth: Float) {
    // NDC y points up and px y down, so the corners swap vertically
    val a = rect.min.px
    val b = rect.max.px
    rectAt(
        minOf(a.x, b.x).toFloat(), minOf(a.y, b.y).toFloat(), maxOf(a.x, b.x).toFloat(), maxOf(a.y, b.y).toFloat(),
        fill, border, borderWidth,
    )
}

private val SAMPLE_HIT = Tailwind.slate.s500.copy(a = 0.7)
private val SAMPLE_MISS = Tailwind.red.s500

/** Most quads the overlay emits; the UI quad buffer holds 16384 in total. */
private const val QUAD_BUDGET = 12000
