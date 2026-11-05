package me.dvyy.hyperbolic.model.geometry

sealed interface Space

/** A space with the usual Euclidean dot product, so lengths, normalization and cross products mean what you'd expect. */
sealed interface Euclidean : Space

/**
 * Position in normalized device coordinates: [-1,1]x[-1,1]
 */
object NDC : Euclidean {
    val fullBounds = Projection.BoundingRect<NDC>(Vec2(-1f, -1f), Vec2(1f, 1f))
}

/**
 * Coordinates in a flat model's own chart, e.g. the unit disk for the Poincare disk. This is what [FlatProjection.project] returns.
 * It is *not* screen space: the viewport's view-projection (aspect correction, panning) still has to be applied to reach [NDC].
 */
object Chart : Euclidean

/**
 * Position in pixels on screen. ex. for an HD screen this falls in [0,1920]x[0,1080].
 */
object Px : Euclidean

/**
 * Position in 3D Euclidean world space. This represents a hyperbolic model's actual embedding in 3D space,
 * i.e. for the Poincare disk we get the disk of radius 1 at the origin, with z=0, for the Hyperboloid we map z=t.
 */
object World : Euclidean

/**
 * Camera (eye) space: [World] translated and rotated so the camera sits at the origin looking down -z.
 * Flat projections have no camera, so there [World] and [View] coincide.
 */
object View : Euclidean
/**
 * Lorentzian 3-space R^{2,1} with coordinates (x, y, t) and Lorentzian inner product x ∘ y = x1*x2 + y1*y2 - t1*t2, the ambient space of the hyperboloid.
 * Only Lorentzian operations (dotL, crossL, normSquaredL) are defined here; Euclidean dot/length/normalized are meaningless for these vectors.
 */
object Lorentz : Space