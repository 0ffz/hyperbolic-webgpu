package me.dvyy.engine.math

/** Tag for the coordinate space a vector or matrix lives in. Open so applications can add their own (e.g. a Lorentzian space). */
interface Space

/** A space with the usual Euclidean dot product, so lengths, normalization and cross products mean what you'd expect. */
sealed interface Euclidean : Space

/**
 * Position in normalized device coordinates: [-1,1]x[-1,1]
 */
object NDC : Euclidean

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
