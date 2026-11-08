#import "../lib/template.typ": *
#import "../figures/diagrams.typ"
#import "../figures/diagrams-3d.typ"

= Rendering hyperbolic shapes

Our GPU speaks in triangles, even for a point we must send some tesselation and decide which pixels to keep to render a point.
To simplify things a little, we actually benefit from using a single tesselation for all our hyperbolic shapes, in particular a *quad*, composed of two triangles aligned to the x and y axes like so:

#figure(diagrams.quad, caption: [A quad made of two triangles, with the #text(fill: accent)[_uv_] parameter at each vertex.])<fig:quad>

#remark[Actually certain graphics APIs support drawing points or lines of any given width directly, but this is hardly useful when our projection has bent hyperbolic lines, and WebGPU only supports drawing these with 1 pixel widths.]

== Circular points

To render a point as a circle, we pass a relatively small quad, along with a _uv_ parameter that goes over $[0,1] times [0,1]$.
This lets us calculate the distance of each pixel to the center point at $(1/2, 1/2)$.
Then we can simply discard pixels greater than a certain distance from the center to render our circle:

#grid(
  columns: (auto, 1fr),
  column-gutter: 1.2em,
  align: horizon,
  [#figure(diagrams.quad-discard, caption: [Pixels outside the circle are discarded.])<fig:quad-discard>],
  [
    The GPU interpolates #text(fill: accent)[_uv_] from the corners, so each pixel gets its own
    value. For the pixel #text(fill: hyp-red, $P$) with $#text(fill: accent, $"uv"$) = (0.95, 0.15)$:
    $ #text(fill: hyp-red, $d$) &= norm(#text(fill: accent, $"uv"$) - (1/2, 1/2)) \
        &= sqrt(0.45^2 + 0.35^2) approx 0.57 > 1/2, $
    so #text(fill: hyp-red, $P$) is discarded.
  ],
)

== Rendering the Hyperboloid
#todo[I think reframe this as we always shoot out a ray and support each model]

Some models for the hyperbolic plane are not projections on flat planes.
For instance the hyperboloid or hemisphere models embed the hyperbolic plane in 3D euclidean space.
To render these we need a bit more information between our euclidean camera and where a given pixel intersects with a 3D object.

Previously, we could just map coordinates in NDC space to hyperbolic points directly.
We can instead extend this to one more step: Given a Hyperbolic point, what is its 3D world coordinate, and given a ray extending from the camera, where does that ray intersect with our 3D embedding.

It's fairly simple to calculate such a ray extending from an arbitrary pixel on screen using our 4x4 camera matrix. Write it as $r(t) = p + t d$ for a position vector $p$ and direction vector $d$.

Then we are looking for $t$ such that $r(t)$ lands on our 3D surface. Note that sometimes this may have multiple solutions or none if our ray never intersects our surface.


#example(name: [Intersection with the hyperboloid])[
  We just want $lorentz(p + t d, p + t d) = -1$, by definition of the hyperboloid.

  Expand to $lorentz(d, d)t^2+2 lorentz(p, d)t + lorentz(p, p) + 1 = 0$

  Solve for $t$. We also do additional checks to make sure $r(t)$'s $z$ component is indeed above 0 and that only the closer solution $t$ is returned.
]

Then mapping a pixel to hyperbolic coordinate looks like: $ "pixel" -> "NDC" stretch(->)^"camera raycast" "world space ray" stretch(->)^"intersection" "hyperboloid coordinate" $

== Bounding quads for lines and triangles

For a point it's fairly obvious which quad to pass to the GPU for rendering, we take the center of our projected point and extend the four corners outwards by its radius.
For hyperbolic line segments and triangles, this is not as obvious, since these can follow circular curves in some projections.
We could simply pass the entire screen space as a quad, but this is inefficient since it causes us to evaluate our fragment shader at mostly blank pixels on the entire screen.

In other words, for efficiency we want to find the smallest quad which covers all pixels in our hyperbolic triangle or line segment.

#remark[For triangles, it suffices to bound each individual line segment with a quad; then it is trivial to bound each quad with one larger quad. Thus, we focus only on line segments.]

#example[
  #grid(
    columns: (auto, 1fr),
    column-gutter: 1.2em,
    align: top,
    [#figure(diagrams.bulge-small)<fig:bulge-small>],
    [In the Poincaré disk model, a side facing away from the origin may extend beyond its three corners.],
  )
]

=== Optimal quads in the upper half-plane model

#grid(
  columns: (auto, 1fr),
  column-gutter: 1.5em,
  align: horizon,
  [#figure(diagrams.uhp-segment)<fig:uhp-segment>],
  [
    - $A, B$ always bound the $x$-axis.
    - $A, B$ bounds the $y$-axis from below.
    - $M$, the midpoint of the semicircle, bounds from above when it is between $A, B$.
    - Otherwise $A, B$ bound from above.
  ],
)

So we just need to find $M$ and check which case we're in.

=== Finding $M$ given $A, B in CC^+$

#grid(
  columns: (auto, 1fr),
  column-gutter: 1.5em,
  align: horizon,
  [#figure(diagrams.circle-centre)<fig:circle-centre>],
  [
    Let $C in RR$ be our circle centre. Then $|C - A| = |C - B|$ by circle definition.
  ],
)

$
  &arrow.r.double.long quad |C - A|^2 = |C - B|^2 \
  &arrow.r.double.long quad (C - A)(overline(C - A)) = (C - B)(overline(C - B)) \
  &arrow.r.double.long quad (C - A)(C - overline(A)) = (C - B)(C - overline(B))
    quad because C in RR \
  &arrow.r.double.long quad C^2 - C overline(A) - C A + A overline(A)
    = C^2 - C overline(B) - C B + B overline(B) \
  &arrow.r.double.long quad A overline(A) - C (overline(A) + A)
    = B overline(B) - C (overline(B) + B) \
  &arrow.r.double.long quad C = (|A|^2 - |B|^2) / (overline(A) + A - overline(B) - B)
    quad because A overline(A) = |A|^2 \
  &quad #h(0.65em) = 1/2 (|A|^2 - |B|^2) / (x_A - x_B)
    quad "writing" A = x_A + i y_A arrow.r.double A + overline(A) = 2 x_A
$

Our radius is $r = |C - A|$ and $M = C + i r$ as wanted.

Note the singularity at $x_A = x_B$, where we must draw a vertical line instead.

=== Optimal quads in the Poincaré disk model

Notice our approach for finding the point $E$ in the upper half plane generalizes to _extrema_ of a circle (i.e. the points where the tangent line is horizontal or vertical).
We consider them only when our line segment passes through an extremum point, which by construction can only be the top extremum.

Recall that in the Poincare disk, our line segment from $A$ to $B$ is an arc of a circle with center
$P$ and radius $r$, which meets the unit circle at right angles:

#figure(diagrams.arc-extremes)<fig:arc-extremes-draft>

Now we have four possible extrema $E_1 dots E_4$ which can help us bound our quad.

// Extending the two tangent lines at each of the segment's endpoints, we see that
// necessarily their intersection point #text(fill: accent, $T$) must include the whole
// bulge.
//
// We can find $P$ from our plane normals on the hyperboloid.
//
// #figure(
//   diagrams-3d.ideal-plane(),
//   caption: [The plane through $O$, $A$ and $B$ cuts the hyperboloid in the geodesic
//     through $A$ and $B$, which projects to an arc in the Poincaré disk.],
// )<fig:plane-cut>
//
// #par(justify: false)[#todo[Write out how to find $P$]]
//
// Then, knowing $P$, the tangent lines are at a right angle to $P A$ and
// $P B$.
//
// #figure(diagrams.disk-tangent-lines)<fig:disk-tangent-lines>
//
// We get parameterisations:
//
// #align(center, $
//   #text(fill: accent, $ell_1$) (t) = arrow(m)_1 t + A, quad
//   #text(fill: accent, $ell_2$) (t) = arrow(m)_2 t + B
// $)
//
// and for the lines through the centre,
//
// #align(center, $
//   A P: quad arrow(n)_1 t + A, quad
//   B P: quad arrow(n)_2 t + B
// $)
//
// with $arrow(m)_i, arrow(n)_i, A, B in RR^2$, and $t$ some parameter over $RR$.
//
// We can directly calculate $arrow(n)_1 = A - P$, $arrow(n)_2 = B - P$.
//
// Then from construction, $arrow(m)_1 dot arrow(n)_1 = 0$ and $arrow(m)_2 dot arrow(n)_2 = 0$.
// We find $arrow(m)_1, arrow(m)_2$ satisfying these using
// $(m_x, m_y) = (-n_y, n_x)$, since then
// $m_x n_x + m_y n_y = -n_y n_x + n_x n_y = 0$.
//
//
// Finally, we want the point where $ell_1 = ell_2$, so:
//
// #align(center, $
//   arrow(m)_1 t + A = arrow(m)_2 s + B; quad t, s in RR
// $)
//
// #remark[Here $times$ of two vectors in $RR^2$ is the scalar $arrow(u) times arrow(v) = u_x v_y - u_y v_x$.]
//
// #align(center, $
//   &arrow.r.double.long quad (arrow(m)_1 t + A) times arrow(m)_2
//     = (arrow(m)_2 s + B) times arrow(m)_2 \
//   &arrow.r.double.long quad t (arrow(m)_1 times arrow(m)_2) + A times arrow(m)_2
//     = B times arrow(m)_2
//     quad because arrow(m)_2 times arrow(m)_2 = 0 \
//   &arrow.r.double.long quad t (arrow(m)_1 times arrow(m)_2)
//     = (B - A) times arrow(m)_2
//     quad "by cross-product properties" \
//   &arrow.r.double.long quad t = ((B - A) times arrow(m)_2) / (arrow(m)_1 times arrow(m)_2)
// $)
//
// Subbing into $arrow(m)_1 t + A$, we get our desired point #text(fill: accent, $T$).

== Hyperbolic triangles

#figure(
  diagrams-3d.sphere-normal(),
  caption: [On the sphere: $arrow(n) = A times B$ is normal to the plane through $O$, $A$
    and $B$, and that plane cuts the sphere in the great circle through $A$ and $B$.],
)<fig:sphere-normal>

We calculate normals for each plane defining a line of the triangle:

#grid(
  columns: (auto, 1fr),
  column-gutter: 1.5em,
  align: horizon,
  [#figure(diagrams.triangle-normals)<fig:triangle-normals>],
  [
    $ arrow(n)_1 = A times B, quad arrow(n)_2 = B times C, quad arrow(n)_3 = C times A. $

    Then for a point $Q$, the sign of the dot product $Q dot arrow(n)_1$ tells us which side of
    the plane $Q$ lies on.
  ],
)

Then $Q$ is inside the triangle if the signs for all 3 normals are equal.

#grid(
  columns: (auto, 1fr),
  column-gutter: 2em,
  align: horizon,
  [#figure(diagrams.sign-test)<fig:sign-test>],
  $
    Q dot #text(fill: hyp-green, $arrow(n)_1$) < 0, quad
    Q dot #text(fill: hyp-green, $arrow(n)_2$) < 0, quad
    Q dot #text(fill: hyp-red, $arrow(n)_3$) > 0
  $,
)

We calculate this sign for each pixel in the fragment shader and discard the pixel if it
is not inside.
