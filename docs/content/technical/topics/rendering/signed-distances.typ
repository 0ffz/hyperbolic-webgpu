#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

= Signed distance functions <topic:sdfs>

In @topic:mapping-pixels we showed how to map pixels to hyperbolic points. Now, suppose we have a shape defined by a closed set $Omega subset H^2$.
To render it, all we would need to do is check if each mapped pixel is in $Omega$, and draw it when it is.

To extend this to shapes with zero area like hyperbolic lines, we actually want a way to know _distance_ to the shape's boundary to draw a few pixels near it. A _signed distance_ could then tell us whether a point was inside or outside the shape.

This idea is well-studied in computer graphics under the name of the _signed distance function_ (SDF). Evaluating an SDF at any point tells you its distance to a shape's boundary, with positive distance inside and negative outside. There are techniques for nicely drawing shapes defined by an SDF once we have one (see @PerfectingAntialiasingSigned).

#figure(
  diagrams.sdf-rectangle,
  caption: [The SDF of a rectangle, drawn as bands of equal distance: blue inside (positive), red outside (negative). Original visual from #link("https://numbersmithy.com/signed-distance-function-to-oriented-2d-boxes/")[this blog post]],
)<fig:sdf-rectangle>

We can think of these more formally as the minimum distance to the boundary of a shape. The following is adapted from #link("https://en.wikipedia.org/wiki/Signed_distance_function")[Wikipedia's definition] as well as @coulonRaymarchingThurstonGeometries2022.

#definition[SDF][
  Let $X$ be a metric space with metric $d$ and $emptyset != Omega subset X$ be closed.\
  We define the _signed distance function_ $sigma: X -> RR$ by
  $
    sigma(x) = cases(
      d(x, partial Omega) & "if" x in Omega,
      -d(x, partial Omega) & "if" x in.not Omega
    )
  $
  where $d(x, partial Omega) = inf_(y in partial Omega) d(x, y)$.
]<def:sdf>

#lemma[Ball form][
  In $RR^2$ and $H^2$, $sigma$ gives the largest ball centered at $x$ that does not intersect the boundary:
  $
    sigma(x) = cases(
      sup {r >= 0 : ball(x, r) subset.eq Omega} & "if" x in Omega,
      -sup {r >= 0 : ball(x, r) inter Omega = emptyset} & "if" x in.not Omega,
    )
  $
  where $ball(x, r) = {y in X : d(x, y) < r}$ is the open ball centered at $x$ of radius $r$.
]<lemma:sdf-balls>

We'll need the ball form when thinking about @topics:bounding-quads; the proof follows by showing any other point in the ball lying on the boundary would force $sigma$ to give a smaller radius but isn't super insightful for our work beyond requiring our space to have geodesics between points (you could show a counterexample for a disconnected metric space).
For now, all that's left to do is derive SDFs for our shapes.

== Deriving distances

For each shape we give a closed form for the SDF, then give a quick justification that it's indeed the right SDF.
@ref:hyperbolic-shapes can be useful to reference definitions of various shapes on the hyperboloid model.

=== Distance between two points

#definition(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[Hyperbolic distance $d_H$ in Lorentz $n$-space is given by: $ cosh d_(H)(x,y) = lorentz(-x, y) $]

Given a point $p$, we can ignore the interior case since a single point (or line) has no interior, so since $partial Omega = { p }$, we get
$ sigma(x) = -cosh^(-1)(lorentz(-x, p)) $
#remark[
  $lorentz(-x, y)>=1$ in this space so $cosh^(-1)$ is defined for any pair of points.
]

=== Distance to a geodesic

Working on the hyperboloid, any geodesic is defined by a plane with normal unit $arrow(n)$.
We find the SDF by assuming a simpler case then using the fact that isometries preserve hyperbolic distance:

- Given a point $x$, first suppose our geodesic is exactly the horizontal axis and our point lies above it on the vertical axis.
- Then we have $arrow(n) = (0,plus.minus 1,0)$ by choosing two points on the horizontal axis and calculating $crossL$, just consider the positive case for now.
- And $x = (0, sinh(d), cosh(d))$, where d is the distance between $x$ and our line. We can get this by applying a Lorentz boost with distance $d$ along the vertical axis to $(0,0,1)$.

#figure(
  diagrams.geodesic-distance,
  caption: [Our setup viewed above from the hyperboloid model.],
)<fig:geodesic-distance>

- Then, $lorentz(x, arrow(n)) = sinh(d)$ by writing out and cancelling inner product.

Now, for an arbitrary point and line, we can always shift such system to the origin as described above using a Lorentz transformation. Such transformation preserves the inner product and thus our formula holds generally (up to sign, based on the direction of the normal).

We can ignore the interior case as before, so this gives: $ sigma(x) = -|sinh^(-1)lorentz(x, arrow(n))| $

#proof(name: [$sigma$ gives the SDF for a geodesic $Omega$])[

  For any other $y in partial Omega$, we have another point on the geodesic which forms a right angle hyperbolic triangle, and $d_(H)(x, y)$ must be greater by hyperbolic Pythagorean theorem. So indeed we found the minimal distance to the boundary.
]

=== Distance to a line segment

Here extra care must be taken to ensure that beyond the endpoints of our segment, we measure distance to the endpoint rather than the full geodesic.

=== Distance to a hyperbolic circle

Given a point $x$ and circle center $C$ with radius $r$, our distance to the circle boundary is just $r$ minus the distance of both points, since by definition the boundary is $r$ away from the center in all directions.

So we want $r - d_(H)(x, C)$, giving:
$ sigma(x) = r - cosh^(-1)(lorentz(-x, C)) $

#proof(name: [$sigma$ gives the SDF for a disk $Omega$])[

  To check $sigma$ is an SDF, let $y in partial Omega$ be another point on the circle boundary. By definition $d_(H)(y, C) = r$. The reverse triangle inequality for our metric gives
  $ d_(H)(x, y) >= |d_(H)(x, C) - d_(H)(y, C)| = |d_(H)(x, C) - r| $
  And the point where the ray from $C$ through $x$ meets the circle gives this distance, so indeed we found the minimal distance.
  Lastly, when $x in Omega$, $d_(H)(x,C) <= r$ so $sigma$ is positive, and likewise negative when $x in.not Omega$.
]
