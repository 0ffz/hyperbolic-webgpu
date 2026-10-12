#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Signed distance fields

For many operations we don't just need to know whether we are inside an object or not, but also how *far* from an object's surface we are.
For instance, rendering geodesics, or outlines for triangles which correctly shrink towards the edges of the screen, we must be able to calculate distances to our shape's surface.

This problem is common enough in computer graphics that it has a name: signed distance fields. Evaluating an SDF at any point tells you its distance to the nearest surface, with negatives when inside.
Interestingly, this approach is sometimes used for rendering text with sharp edges, and will likewise help us draw smooth boundaries (anti-aliasing) for our shapes.

#figure(diagrams.sdf-rectangle, caption: [The SDF of a rectangle, drawn as bands of equal distance: red outside (positive), blue inside (negative).])<fig:sdf-rectangle>

To work correctly across different projections we should calculate these in the same space as our choice of point storage, the Hyperboloid.

== Distance between two points


== Distance to a geodesic

== Distance to a line segment

== Distance to a hyperbolic triangle
