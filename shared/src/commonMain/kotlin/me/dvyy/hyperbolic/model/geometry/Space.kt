package me.dvyy.hyperbolic.model.geometry

sealed interface Space

/**
 * Position in normalized device coordinates: [-1,1]x[-1,1]
 */
object NDC : Space {
    val fullBounds = Projection.BoundingRect<NDC>(Vec2(-1f, -1f), Vec2(1f, 1f))
}

/**
 * Position in pixels on screen. ex. for an HD screen this falls in [0,1920]x[0,1080].
 */
object Px : Space

/**
 * Position in 3D Euclidean world space. This represents a hyperbolic model's actual embedding in 3D space,
 * i.e. for the Poincare disk we get the disk of radius 1 at the origin, with z=0, for the Hyperboloid we map z=t.
 */
object World : Space
object Model : Space