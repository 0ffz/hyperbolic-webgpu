#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Signed distance fields

For many operations we don't just need to know whether we are inside an object or not, but also how *far* from an object's surface we are.
For instance, rendering geodesics, or outlines for triangles which correctly shrink towards the edges of the screen, we must be able to calculate distances to our shape's surface.

This problem is common enough in computer graphics that it has a name: signed distance fields. Evaluating an SDF at any point tells you its distance to the nearest surface, with positive distance inside and negative outside.
Interestingly, this approach is sometimes used for rendering text with sharp edges, and will likewise help us draw smooth boundaries (anti-aliasing) for our shapes.

// TODO update sdf-rectangle to show positive distance inside

#figure(diagrams.sdf-rectangle, caption: [The SDF of a rectangle, drawn as bands of equal distance: red outside (positive), blue inside (negative).])<fig:sdf-rectangle>

== Deriving distances

To work correctly across different projections we should calculate these in the same space as our choice of point storage, the Hyperboloid.

=== Distance between two points

#definition(name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]])[Hyperbolic distance $d_H$ in Minkowski space is given by: $ cosh d_H(x,y) = lorentz(-x, y) $]

So given two points $x,y$ we compute `acosh(-x dotM y)` and are done.

=== Distance to a geodesic

Working on the hyperboloid, any geodesic is defined by a plane normal $n$. Given a point $p$, first suppose our geodesic is exactly the x-axis and our point lies above it on the y-axis.

Then we have $n = (0,1,0)$ (since the only plane intersecting fully with the x-axis has a normal pointing in the y-axis.)

And $p = (0, sinh(d), cosh(d))$, where d is the distance between $p$ and our line. We can get this by applying a Lorentz boost with distance $d$ along the y-axis to $(0,0,1)$.

#figure(diagrams.geodesic-distance, caption: [Our setup viewed above from the hyperboloid model.])<fig:geodesic-distance>

Then, $lorentz(p, n) = sinh(d)$ (by definition).

Now, for an arbitrary point and line, we can always shift such system to the origin as described above using a Lorentz transformation, namely a combination of rotation and translation. Such transformation preserves the inner product and thus our formula holds generally.

Thus, our distance function is given by: `asinh(point dotM normal)`

=== Distance to a line segment

Here extra care must be taken to ensure that beyond the endpoints of our segment, we measure distance to the endpoint rather than the full geodesic.

=== Distance to a hyperbolic triangle



=== Distance to a hyperbolic circle

Given a point $p$ and circle center $c$ with radius $r$, our distance to the circle boundary is just the distance of both points minus $r$, since by definition the boundary is defined as being $r$ away from the center in all directions.

So we want $d_H(p, c) - r = cosh^(-1)(lorentz(-p,c)) - r$, or `acosh(-point dotM center) - r`. Notice this automatically gives us negative values when inside the circle as wanted.

== Antialiasing

== Further reading

- #link("https://blog.pkh.me/p/44-perfecting-anti-aliasing-on-signed-distance-functions.html")[Perfecting anti-aliasing on signed distance functions] explains the main goal with antialiasing, stepping functions, and why taking a derivative of the distance function gives a good approximation of pixel size.
- #link("https://www.redblobgames.com/articles/sdf-fonts/")[Guide to SDF+MSDF Fonts] for more info on SDFs in font rendering and tricks used there. We use this method for the UI too.
