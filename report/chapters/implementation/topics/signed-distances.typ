#import "../../../lib/template.typ": *
#import "../../../figures/diagrams.typ"

= Signed distance fields <topic:sdfs>

In @topic:gpu-rendering we gave an example for rendering circles by checking whether pixels in a quad lay inside or outside the circle using their distance to the center.
There are ways to do something similar for hyperbolic shapes too, however there is a more general method with other benefits.

First, notice that we don't just need to know whether we are _inside_ an object or not, but also how _far_ from an object's surface we are.
For instance, to render geodesics or outlines of a fixed hyperbolic thickness (e.g. which correctly shrink towards the edges of the Poincare disk), we must be able to calculate distances to our shape's surface.

This problem is common enough in computer graphics that it has a name: signed distance fields. Evaluating an SDF at any point tells you its distance to the nearest surface, with positive distance inside and negative outside.

// TODO update sdf-rectangle to show positive distance inside, and some example points sampling it

#figure(diagrams.sdf-rectangle, caption: [The SDF of a rectangle, drawn as bands of equal distance: red outside (positive), blue inside (negative).])<fig:sdf-rectangle>

To work correctly across different projections we should calculate these in our underlying space, the hyperboloid.
@topic:mapping-pixels explains how we can find hyperbolic coordinates for any pixel, so all that's left is deriving SDFs which give the hyperbolic distance to a given shape's surface for any hyperbolic point.

== Deriving distances

@topics:hyperboloid introduces the Lorentz inner product, which we'll use extensively here.
@reference:hyperbolic-shapes acts as a reference for definitions of various shapes on the hyperboloid model.


=== Distance between two points

#definition(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[Hyperbolic distance $d_H$ in Minkowski space is given by: $ cosh d_(H)(x,y) = lorentz(-x, y) $]

So given two points $x,y$ we compute $cosh^(-1)(lorentz(-x, y))$ and are done.
#remark[
  Ratcliffe shows that indeed $d_H$ is a metric on $H^n$ in @ratcliffeFoundationsHyperbolicManifolds2006[§3.2], so $d_(H)(x,y) >= 0$ and thus $cosh^(-1)$ is defined for any pair of points.
]

=== Distance to a geodesic

Working on the hyperboloid, any geodesic is defined by a plane normal $arrow(n)$. Given a point $p$, first suppose our geodesic is exactly the x-axis and our point lies above it on the y-axis.

Then we have $arrow(n) = (0,1,0)$ by choosing an arbitrary point on the x-axis and calculating $crossL$

And $p = (0, sinh(d), cosh(d))$, where d is the distance between $p$ and our line. We can get this by applying a Lorentz boost with distance $d$ along the y-axis to $(0,0,1)$.

#figure(diagrams.geodesic-distance, caption: [Our setup viewed above from the hyperboloid model.])<fig:geodesic-distance>

Then, $lorentz(p, arrow(n)) = sinh(d)$ by writing out and cancelling inner product.

Now, for an arbitrary point and line, we can always shift such system to the origin as described above using a Lorentz transformation, namely a combination of rotation and translation. Such transformation preserves the inner product and thus our formula holds generally.

Thus, our distance function is given by: $sinh^(-1)lorentz(p, arrow(n))$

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
