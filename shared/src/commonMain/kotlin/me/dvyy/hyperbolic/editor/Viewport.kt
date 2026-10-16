package me.dvyy.hyperbolic.editor

import korlibs.math.geom.Matrix4
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector2I
import korlibs.math.geom.Vector4F
import me.dvyy.engine.helpers.times
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint

/**
 * Owns the active [Projection] and the camera transform, and converts between pixels, screen space ([-1, 1]^2)
 * and hyperbolic points. Call [update] first each frame so every conversion that frame uses the current window size.
 */
class Viewport {
    var projection: Projection = Projection.PoincareDisk
        private set

    val isDisk get() = projection == Projection.PoincareDisk

    /** Camera for the 3D view, kept across toggles so it can be moved independently. */
    val hyperboloid = Projection.Hyperboloid()

    var matrix: Matrix4 = Matrix4.IDENTITY
        private set
    private var inverse: Matrix4 = Matrix4.IDENTITY

    var width = 1f
        private set
    var height = 1f
        private set

    fun toggleProjection() {
        projection = when (projection) {
            Projection.PoincareDisk -> Projection.UpperHalfPlane
            Projection.UpperHalfPlane -> hyperboloid
            is Projection.Hyperboloid -> Projection.PoincareDisk
        }
    }

    fun update(windowSize: Vector2I) {
        width = windowSize.x.toFloat()
        height = windowSize.y.toFloat()
        matrix = transformationMatrix()
        inverse = matrix.inverted()
    }

    /** Transforms a position in pixels on screen to [-1, 1]^2, with the camera transform undone. */
    fun pxToScreen(px: Vector2F): ScreenPos {
        val uv = Vector2F(2 * px.x / width - 1, 1 - 2 * px.y / height)
        val transformed = inverse * Vector4F(uv.x, uv.y, 0f, 1f)
        return ScreenPos(Vector2F(transformed.x, transformed.y))
    }

    /** Inverse of [pxToScreen]. */
    fun screenToPx(pos: ScreenPos): Vector2F {
        val uv = matrix * Vector4F(pos.vec.x, pos.vec.y, 0f, 1f)
        return Vector2F((uv.x + 1) / 2 * width, (1 - uv.y) / 2 * height)
    }

    fun pxToHyperbolic(px: Vector2F): HyperbolicPoint = projection.invProject(pxToScreen(px))

    fun hyperbolicToPx(point: HyperbolicPoint): Vector2F = screenToPx(projection.project(point))

    private fun transformationMatrix(): Matrix4 {
        var viewMatrix = Matrix4.IDENTITY
        val ratio = width / height
        val scaleX = if (ratio >= 1f) 1f / ratio else 1f
        val scaleY = if (ratio >= 1f) 1f else ratio
        viewMatrix = viewMatrix.scaled(scaleX, scaleY, 1f, 1f)
        if (projection == Projection.UpperHalfPlane) viewMatrix = viewMatrix.translated(0, -1, 0)
        return viewMatrix
    }
}
