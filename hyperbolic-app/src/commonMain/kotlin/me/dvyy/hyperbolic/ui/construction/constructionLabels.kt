package me.dvyy.hyperbolic.ui.construction

import me.dvyy.engine.math.Vec2
import me.dvyy.engine.ui.GUI
import me.dvyy.engine.ui.components.foundation.row
import me.dvyy.engine.ui.layout.Fill
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.render.Viewport
import me.dvyy.hyperbolic.render.ndc
import me.dvyy.hyperbolic.render.px

/**
 * Draws text labels for each construction element on the projected screen position.
 */
context(viewport: Viewport)
fun GUI.constructionLabels(construction: Construction) {
    //TODO emitting drawBehind on root node currently crashes, we wrap a node inside. Ideally this should be done as a popup too so this element
    // could be emitted from anywhere not just root
    row(Fill, Fill) {
        drawBehind {
            construction.forEach<Primitive> { (name, constructed) ->
                when (constructed) {
                    is HyperbolicPoint -> {
                        val clip = viewport.viewProjectionMatrix * viewport.projection.toWorld(constructed).withW(1.0)
                        if (clip.w <= 0.0) return@forEach
                        // Hide labels along with their points when the 3D surface covers them
                        if (viewport.isOccluded(constructed)) return@forEach
                        val pos = viewport.projection.toWorld(constructed).ndc.px + Vec2(5f, 5f)
                        if (pos.x.isFinite() && pos.y.isFinite())
                            textLine(name, fonts.math, 24f, theme.onSurface, x = pos.x.toFloat(), y = pos.y.toFloat())
                    }

                    else -> {}
                }
            }
        }
    }
}