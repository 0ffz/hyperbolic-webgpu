package me.dvyy.hyperbolic.editor

import korlibs.math.PIF
import korlibs.math.geom.*
import me.dvyy.engine.helpers.times
import me.dvyy.hyperbolic.model.geometry.NDC
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.geometry.Px
import me.dvyy.hyperbolic.model.geometry.Ray3
import me.dvyy.hyperbolic.model.geometry.Vec2
import me.dvyy.hyperbolic.model.geometry.Vec3
import me.dvyy.hyperbolic.model.geometry.World
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.*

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
    var viewProjectionInverse: Matrix4 = Matrix4.IDENTITY
        private set

    var viewProjectionMatrix: Matrix4 = Matrix4.IDENTITY
        private set

    var width = 1f
        private set
    var height = 1f
        private set
    val aspect get() = width / height


    /** Size of [px] pixels along each screen axis, as a delta in [NDC]. Differs per axis unless the window is square. */
    fun pxToNdcSize(px: Float) = Vec2<NDC>(2 * px / width, 2 * px / height)

    val projections = listOf(Projection.PoincareDisk, Projection.UpperHalfPlane, Projection.Hyperboloid)

    fun setProjection(projection: Projection) {
        this.projection = projection
    }

    fun update(windowSize: Vector2I) {
        width = windowSize.x.toFloat()
        height = windowSize.y.toFloat()
        when (projection) {
            Projection.Hyperboloid -> {
                val fov = 70.degrees
                val f = (1 / tan(fov / 2)).toFloat()
                val far = 100f
                val near = 0.1f
                projectionMatrix = Matrix4.fromRows(
                    f / aspect, 0f, 0f, 0f,
                    0f, f, 0f, 0f,
                    0f, 0f, far / (near - far), near * far / (near - far),
                    0f, 0f, -1f, 0f
                )
                val target = vec(0f, 0f, 1.5f) // Center/Target position
                val eye = target + vec(dist * sin(pitch) * cos(yaw), dist * sin(pitch) * sin(yaw), dist * cos(pitch)) // Eye/Camera position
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

    fun pxToNdc(px: Vec2<Px>): Vec2<NDC> {
        return Vec2(2 * px.vec.x / width - 1, 1 - 2 * px.vec.y / height)
    }

    fun pxToRay(px: Vec2<Px>): Ray3<World> {
        val ndc = pxToNdc(px).vec
        val from = (viewProjectionInverse * Vector4F(ndc.x, ndc.y, 0f, 1f)).let { it / it.w }
        val to = (viewProjectionInverse * Vector4F(ndc.x, ndc.y, 1f, 1f)).let { it / it.w }
        return Ray3<World>(Vec3(from.xyz), Vec3((to.xyz - from.xyz).normalized()))
    }

    /** Inverse of [pxToNdc]. */
    fun ndcToPx(pos: Vec2<NDC>): Vec2<Px> {
        val uv = pos.vec//(viewProjectionMatrix * Vector4F(pos.vec.x, pos.vec.y, 0f, 1f)).let { it / it.w }
        return Vec2((uv.x + 1) / 2 * width, (1 - uv.y) / 2 * height)
    }

    fun pxToHyperbolic(px: Vec2<Px>): HyperbolicPoint? = projection.intersect(pxToRay(px))

    //TODO correct safe types for Pixel space, NDC, world space, "chart"? space
    fun hyperbolicToPx(point: HyperbolicPoint): Vec2<Px> = ndcToPx(worldSpaceToNDC(projection.toWorld(point)))

    fun worldSpaceToNDC(vec: Vec3<World>) = Vec2<NDC>((viewProjectionMatrix * vec.vec.toVector4(1f)).let { it / it.w }.xy)

    var dist = 5f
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

val Vector4F.xy: Vector2F get() = Vector2F(x, y)
val Vector3F.xy: Vector2F get() = Vector2F(x, y)

//TODO does it make sense to use functions instead? toPx(), etc...
context(viewport: Viewport)
val Vec2<NDC>.px get() = viewport.ndcToPx(this)

context(viewport: Viewport)
val Vec2<Px>.ndc get() = viewport.pxToNdc(this)

context(viewport: Viewport)
val Vec3<World>.ndc get() = viewport.worldSpaceToNDC(this)