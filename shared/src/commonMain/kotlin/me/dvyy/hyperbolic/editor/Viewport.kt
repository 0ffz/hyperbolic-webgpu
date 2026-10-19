package me.dvyy.hyperbolic.editor

import korlibs.math.PIF
import korlibs.math.geom.*
import me.dvyy.engine.helpers.times
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Owns the active [Projection] and the camera transform, and converts between pixels, screen space ([-1, 1]^2)
 * and hyperbolic points. Call [update] first each frame so every conversion that frame uses the current window size.
 */
class Viewport {
    var projection: Projection = Projection.PoincareDisk
        private set

    var viewMatrix: Matrix4 = Matrix4.IDENTITY
        private set
    var projectionMatrix: Matrix4 = Matrix4.IDENTITY
        private set
    private var viewProjectionInverse: Matrix4 = Matrix4.IDENTITY

    var viewProjectionMatrix: Matrix4 = Matrix4.IDENTITY
        private set

    var width = 1f
        private set
    var height = 1f
        private set

    val unitsPerPx get() = 2f / min(width, height)

    fun toggleProjection() {
        projection = when(projection) {
            Projection.UpperHalfPlane -> Projection.PoincareDisk
            Projection.PoincareDisk -> Projection.Hyperboloid
            Projection.Hyperboloid -> Projection.UpperHalfPlane
        }
    }

    fun update(windowSize: Vector2I) {
        width = windowSize.x.toFloat()
        height = windowSize.y.toFloat()
        when(projection) {
            Projection.Hyperboloid -> {
                val fov = 70.degrees
                val f = (1 / tan(fov / 2)).toFloat()
                val aspect = width / height
                val far = 100f
                val near = 0.1f
                projectionMatrix = Matrix4.fromRows(
                    f / aspect, 0f, 0f, 0f,
                    0f, f, 0f, 0f,
                    0f, 0f, far / (near - far), near * far / (near - far),
                    0f, 0f, -1f, 0f
                )
                val eye = vec(dist * sin(pitch) * cos(yaw), dist * sin(pitch) * sin(yaw), dist * cos(pitch)) // Eye/Camera position
                val target = vec(0f, 0f, 0f) // Center/Target position
                val up = vec(0f, 0f, 1f)  // Up vector
                val z = (eye - target).normalized()
                val x = (up cross z).normalized()
                val y = (z cross x).normalized()
                viewMatrix = Matrix4.fromRows(
                    x.x, x.y, x.z, -x.dot(eye),
                    y.x, y.y, y.z, -y.dot(eye),
                    z.x, z.y, z.z, -z.dot(eye),
                    0f, 0f, 0f, 1f,
                )
            }
            else -> {
                viewMatrix = Matrix4.IDENTITY
                projectionMatrix = projectionMatrix()
            }
        }
        viewProjectionMatrix = projectionMatrix * viewMatrix
        viewProjectionInverse = viewProjectionMatrix.inverted()
    }

    /** Transforms a position in pixels on screen to [-1, 1]^2, with the camera transform undone. */
    fun pxToNdc(px: Vector2F): ScreenPos {
        val uv = Vector2F(2 * px.x / width - 1, 1 - 2 * px.y / height)
        return ScreenPos(uv)
    }

    fun pxToRay(px: Vector2F): Ray3F {
        val ndc = pxToNdc(px).vec
        val from = (viewProjectionInverse * Vector4F(ndc.x, ndc.y, 0.5f, 1f)).let { it / it.w }
        val to = (viewProjectionInverse * Vector4F(ndc.x, ndc.y, 1f, 1f)).let { it / it.w }
        return Ray3F(from.xyz, (to.xyz - from.xyz).normalized())
    }

    /** Inverse of [pxToNdc]. */
    fun ndcToPx(pos: ScreenPos): Vector2F {
        val uv = (viewProjectionMatrix * Vector4F(pos.vec.x, pos.vec.y, 0f, 1f)).let { it / it.w }
        return Vector2F((uv.x + 1) / 2 * width, (1 - uv.y) / 2 * height)
    }

    fun rayToModelSpace(ray: Ray3F): HyperbolicPoint? {
        val t = -ray.pos.z / ray.dir.z
        if(t.isNaN()) return null
        val uv = (ray.pos + t * ray.dir)
        return projection.invProject(ScreenPos(Vector2F(uv.x,uv.y)))
    }

    fun pxToHyperbolic(px: Vector2F): HyperbolicPoint? = rayToModelSpace(pxToRay(px))

    fun hyperbolicToPx(point: HyperbolicPoint): Vector2F = ndcToPx(projection.project(point))

    var dist = 1f
    var yaw = 0f
    var pitch = PI.toFloat() / 4

    fun rotate3D(delta: Vector2F) {
        this.yaw -= 2 * PIF * delta.x / width
        this.pitch -= 2 * PIF * delta.y / height
        this.pitch = this.pitch.coerceIn(0.01f, PIF - 0.01f)
    }

    fun zoom(delta: Float) {
        dist *= 0.9f.pow(-delta)
    }

    // TODO Assume for now UpperHalfPlane should be flat plane in 3D space which I can orbit around, later this will be used for a hyperboloid instead
    private fun projectionMatrix(): Matrix4 {
        var viewMatrix = Matrix4.IDENTITY
        val ratio = width / height
        val scaleX = if (ratio >= 1f) 1f / ratio else 1f
        val scaleY = if (ratio >= 1f) 1f else ratio
        viewMatrix = viewMatrix.scaled(scaleX, scaleY, 1f, 1f)
        if (projection == Projection.UpperHalfPlane) viewMatrix = viewMatrix.translated(0, -1, 0)
        return viewMatrix
    }
}
