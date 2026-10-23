#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Signed distance fields

For many operations we don't just need to know whether we are inside an object or not, but also how *far* from an object's surface we are.
For instance, rendering geodesics, or outlines for triangles which correctly shrink towards the edges of the screen, we must be able to calculate distances to our shape's surface.

This problem is common enough in computer graphics that it has a name: signed distance fields. Evaluating an SDF at any point tells you its distance to the nearest surface, with positive distance inside and negative outside.
Interestingly, this approach is sometimes used for rendering text with sharp edges, and will likewise help us draw smooth boundaries (anti-aliasing) for our shapes.

// TODO update sdf-rectangle to show positive distance inside

#figure(diagrams.sdf-rectangle, caption: [The SDF of a rectangle, drawn as bands of equal distance: red outside (positive), blue inside (negative).])<fig:sdf-rectangle>

To work correctly across different projections we should calculate these in the same space as our choice of point storage, the Hyperboloid.

== Distance between two points

#definition(name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]])[Hyperbolic distance $d_H$ in Minkowski space is given by: $ cosh d_H(x,y) = lorentz(-x, y) $]

So given two points $x,y$ we compute `acosh(-x dotM y)` and are done.

== Distance to a geodesic

`asinh(point dotM normal)`

== Distance to a line segment

== Distance to a hyperbolic triangle
