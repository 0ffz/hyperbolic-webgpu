#import "../../../lib/template.typ": *
#import "../../../figures/diagrams.typ"

= Optimally bounding shapes

We cover how to go from NDC to hyperbolic coordinates in @topic:mapping-pixels, however to actually render on screen we need to output triangles.
Naively, we could simply pass all of NDC as a quad, this is referred to as a _fullscreen quad_ and would work with our SDF method.
However, most shapes do not take up the entire screen, and so we would waste time computing distances for mostly blank pixels.

Instead, we would like to find the _smallest quad_ which fully covers a hyperbolic shape in a given projection.

== Example bounding quads

#example[
  #grid(
    columns: (auto, 1fr),
    column-gutter: 1.2em,
    align: top,
    [#figure(diagrams.bulge-small)<fig:bulge-small>],
    [In the Poincaré disk model, a side facing away from the origin may extend beyond its three corners.],
  )
]
// TODO diagrams showing theoretically optimal bounding quads for a geodesic in poincare disk, upper half plane, and hyperboloid

== Bounding quads for circular shapes

Notice that in both the Poincaré disk and upper-half plane models, line segments and circles look like parts of a euclidean circle.
#todo[Cite, @needhamVisualDifferentialGeometry2021 might have decent reference for this in at least upper-half plane]
Thus, finding a bounding quad for these shapes just requires bounding arcs of a circle.

#theorem[Given an arbitrary arc with endpoints $A, B$ on a circle with centre $C$, the minimal bounding quad is the minimal quad bounding $A, B$ and any extrema that lay on the arc:
  #figure(diagrams.arc-setup)<fig:arc-setup>
]

#proof[
  Let $ell$ be the arc and $(x,y) in ell$ be a point on it.
  We want to show such point is always contained in the bounding quad, and that any smaller quad would necessarily exclude some point on $ell$.

  #todo[Write out, first half is fairly trivial, the latter seems less obvious, perhaps an easier way to reframe what we want?]
]

=== Finding circle centers for lines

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
  & arrow.r.double.long quad |C - A|^2 = |C - B|^2 \
  & arrow.r.double.long quad (C - A)(overline(C - A)) = (C - B)(overline(C - B)) \
  & arrow.r.double.long quad (C - A)(C - overline(A)) = (C - B)(C - overline(B))
    quad because C in RR \
  & arrow.r.double.long quad C^2 - C overline(A) - C A + A overline(A)
    = C^2 - C overline(B) - C B + B overline(B) \
  & arrow.r.double.long quad A overline(A) - C (overline(A) + A)
    = B overline(B) - C (overline(B) + B) \
  & arrow.r.double.long quad C = (|A|^2 - |B|^2) / (overline(A) + A - overline(B) - B)
    quad because A overline(A) = |A|^2 \
  & quad #h(0.65em) = 1/2 (|A|^2 - |B|^2) / (x_A - x_B)
    quad "writing" A = x_A + i y_A arrow.r.double A + overline(A) = 2 x_A
$

Our radius is $r = |C - A|$ and $M = C + i r$ as wanted.

Note the singularity at $x_A = x_B$, where we must draw a vertical line instead.

=== Finding arc endpoints for geodesics

=== Optimal quads in the Poincaré disk model

Notice our approach for finding the point $E$ in the upper half plane generalizes to _extrema_ of a circle (i.e. the points where the tangent line is horizontal or vertical).
We consider them only when our line segment passes through an extremum point, which by construction can only be the top extremum.

Recall that in the Poincare disk, our line segment from $A$ to $B$ is an arc of a circle with center
$P$ and radius $r$, which meets the unit circle at right angles:

#figure(diagrams.arc-extremes)<fig:arc-extremes-draft>

Now we have four possible extrema $E_1 dots E_4$ which can help us bound our quad.
