#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

= Bounding shapes <topics:bounding-quads>

We cover how to go from pixels to hyperbolic coordinates in @topic:mapping-pixels, however to actually render on screen we need to output triangles.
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
// TODO Cite, @needhamVisualDifferentialGeometry2021 might have decent reference for this in at least upper-half plane
Thus, finding a bounding quad for these shapes just requires bounding arcs of a circle.

These can always be found knowing the arc endpoints and circle extrema (see @proof:extrema-give-optimal-quads):

#figure(diagrams.arc-setup)<fig:arc-setup>

What's left is finding the (visual) center of circles in each model. In the upper-half plane this is fairly straightforward as lines are semicircles centered on the x-axis. We use the fact that this point is equidistant from the arc endpoints $A, B$ and solve a system of equations:

#figure(diagrams.circle-centre)<fig:circle-centre>

On the Poincaré disk we have a bit of added complexity in also needing to find points at infinity (to render full geodesics), but this also turns out to be useful for finding the visual circle center.

#figure(diagrams.arc-extremes)<fig:arc-extremes-draft>

If we draw a plane passing through the line and the point $(0,0,-1)$, its normal $arrow(n)$ is the same as the normal plane that gives our original line segment (except that this one passes through the origin). Moreover it satisfies a dot product in terms of the circle center $P$. The equation of this plane also gives a dot product, which lets us rewrite $P$ in terms of our geodesic's plane normal $arrow(n)$. We expand on both of these cases in @appendix:circle-centers-for-lines.