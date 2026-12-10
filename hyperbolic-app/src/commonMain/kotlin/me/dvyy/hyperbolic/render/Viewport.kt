package me.dvyy.hyperbolic.render

import me.dvyy.engine.core.resources.Size
import me.dvyy.engine.math.*
import me.dvyy.hyperbolic.model.geometry.FlatProjection
import me.dvyy.hyperbolic.model.geometry.Projection
import me.dvyy.hyperbolic.model.geometry.Ray3
import me.dvyy.hyperbolic.model.primitive.HyperbolicPoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Owns the active [Projection] and the camera transform, and converts between pixels, screen space ([-1, 1]^2)
 * and hyperbolic points. Call [update] first each frame so every conversion that frame uses the current window size.
 */
class Viewport {
    var projection: Projection = Projection.PoincareDisk
        private set

    var viewMatrix: Mat4<World, View> = Mat4.identityBetween()
        private set
    var projectionMatrix: Mat4<View, NDC> = Mat4.identityBetween()
        private set
    var viewProjectionMatrix: Mat4<World, NDC> = Mat4.identityBetween()
        private set
    var viewProjectionInverse: Mat4<NDC, World> = Mat4.identityBetween()
        private set

    var width = 1.0
        private set
    var height = 1.0
        private set
    val aspect get() = width / height

    /** Size of [px] pixels along each screen axis, as a delta in [NDC]. Differs per axis unless the window is square. */
    fun pxToNdcSize(px: Double) = Vec2<NDC>(2 * px / width, 2 * px / height)

    val projections = listOf(Projection.PoincareDisk, Projection.UpperHalfPlane, Projection.Klein, Projection.Gans, Projection.Band, Projection.Hyperboloid, Projection.Hemisphere)
    val modelNames = projections.map { it.name }

    fun setProjection(projection: Projection) {
        this.projection = projection
        dist = 1.0
    }

    fun update(windowSize: Size.Fixed) {
        width = windowSize.width.toDouble()
        height = windowSize.height.toDouble()
        when (val projection = projection) {
            Projection.Hyperboloid, Projection.Hemisphere -> {
                projectionMatrix = Mat4.perspective(fovY = 70.0 * PI / 180, aspect = aspect, near = 0.01, far = 100.0)
                // Both orbit the same camera, the hemisphere is just smaller (radius 1 vs. the hyperboloid drawn up to t = 4)
                val isHemisphere = projection == Projection.Hemisphere
                val target = Vec3<World>(0.0, 0.0, if (isHemisphere) 0.3 else 1.5)
                val dist = if (isHemisphere) dist * 0.4 else dist
                val eye = target + Vec3(dist * sin(pitch) * cos(yaw), dist * sin(pitch) * sin(yaw), dist * cos(pitch))
                viewMatrix = Mat4.lookAt(eye, target, up = Vec3(0.0, 0.0, 1.0))
            }

            is FlatProjection -> {
                // Flat models have no camera, but panning the chart is a view transform, so it lives here rather than in the projection
                val offset = if (projection == Projection.UpperHalfPlane) -1.0 else 0.0
                val scale = 1.0 / projection.chartExtent
                viewMatrix = Mat4.identityBetween<World, View>() * Mat4.scale(scale, scale, 1.0) * Mat4.translation(0.0, offset, 0.0)
                projectionMatrix = aspectCorrection()
            }
        }
        viewProjectionMatrix = projectionMatrix * viewMatrix
        viewProjectionInverse = viewProjectionMatrix.inverted()
    }

    fun pxToNdc(px: Vec2<Px>): Vec2<NDC> {
        return Vec2(2 * px.x / width - 1, 1 - 2 * px.y / height)
    }

    /**
     * Unprojects the pixel at the near (depth 0) and far (depth 1) planes and returns the ray between them.
     * An NDC point lifted with w = 1 is a valid homogeneous (clip space) point, so the inverse view-projection applies directly.
     */
    fun pxToRay(px: Vec2<Px>): Ray3<World> {
        val ndc = pxToNdc(px)
        val from = (viewProjectionInverse * Vec4(ndc.x, ndc.y, 0.0, 1.0)).perspectiveDivide()
        val to = (viewProjectionInverse * Vec4(ndc.x, ndc.y, 1.0, 1.0)).perspectiveDivide()
        return Ray3(from, (to - from).normalized())
    }

    /** Inverse of [pxToNdc]. */
    fun ndcToPx(pos: Vec2<NDC>): Vec2<Px> {
        return Vec2((pos.x + 1) / 2 * width, (1 - pos.y) / 2 * height)
    }

    fun pxToHyperbolic(px: Vec2<Px>): HyperbolicPoint? = projection.intersect(pxToRay(px))

    fun hyperbolicToPx(point: HyperbolicPoint): Vec2<Px> = ndcToPx(worldSpaceToNDC(projection.toWorld(point)))

    fun worldSpaceToNDC(vec: Vec3<World>): Vec2<NDC> = (viewProjectionMatrix * vec.withW(1.0)).perspectiveDivide().xy

    //TODO llm generated to prevent points from being rendered when behind surface. In the future, replace with writing to the depth buffer and culling automatically from there.
    // This also lets text/points be partially rendered instead of immediately disappearing
    /**
     * Whether [point] sits behind the 3D embedding's surface from the camera's point of view. Casts a ray from the
     * camera's near plane towards the point: [Projection.intersect] returns the nearest surface hit along it, and if that
     * hit is closer than the point itself, the surface covers it. Flat models are a single plane, so nothing is hidden.
     */
    fun isOccluded(point: HyperbolicPoint): Boolean {
        if (projection is FlatProjection) return false
        val world = projection.toWorld(point)
        val ndc = worldSpaceToNDC(world)
        val from = (viewProjectionInverse * Vec4(ndc.x, ndc.y, 0.0, 1.0)).perspectiveDivide()
        val pointDist = from.distanceTo(world)
        val hit = projection.intersect(Ray3(from, (world - from).normalized())) ?: return false
        val hitDist = from.distanceTo(projection.toWorld(hit))
        // Relative tolerance: the point lies on the surface itself, so its own hit is ~equal to pointDist
        return hitDist < pointDist * (1 - 1e-3)
    }

    var dist = 1.0
    var yaw = 0.0
    var pitch = PI / 4

    fun rotate3D(delta: Vec2<Px>) {
        yaw -= 2 * PI * delta.x / width
        pitch -= 2 * PI * delta.y / height
        pitch = pitch.coerceIn(0.01, PI - 0.01)
    }

    fun zoom(delta: Double) {
        dist *= 0.9.pow(-delta)
    }

    /** Scales the shorter screen axis so the chart keeps its proportions, fitting [-1, 1] along the shorter side. */
    private fun aspectCorrection(): Mat4<View, NDC> {
        val scaleX = if (aspect >= 1.0) 1.0 / aspect else 1.0
        val scaleY = if (aspect >= 1.0) 1.0 else aspect
        return Mat4.identityBetween<View, NDC>() * Mat4.scale(scaleX / dist, scaleY / dist, 1.0)
    }
}

//TODO does it make sense to use functions instead? toPx(), etc...
context(viewport: Viewport)
val Vec2<NDC>.px get() = viewport.ndcToPx(this)

context(viewport: Viewport)
val Vec2<Px>.ndc get() = viewport.pxToNdc(this)

context(viewport: Viewport)
val Vec3<World>.ndc get() = viewport.worldSpaceToNDC(this)
