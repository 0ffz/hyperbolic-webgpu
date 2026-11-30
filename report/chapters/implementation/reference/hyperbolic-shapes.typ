#import "../../../lib/template.typ": *
#import "../../../figures/diagrams-3d.typ"

// Reference, expect someone to read this when they want to look up info about shapes for proofs and the like
= Hyperbolic shapes <reference:hyperbolic-shapes>

// Lays the implicit form and parameterization of a shape side by side instead of as separate paragraphs.
#let forms(implicit, parameterization) = table(
  columns: (1fr, 1fr),
  stroke: 0.5pt + luma(180),
  inset: 8pt,
  align: left + horizon,
  [*Implicit form*], [*Parameterization*],
  implicit, parameterization,
)

With some background defined in @topics:hyperboloid, the following is a reference of various definitions for all supported shapes in the application. Depending on the problem beign solved, the implicit or parameterized form can be more useful.

== Point

*Representaton:*
A point on the hyperboloid, always time-like by definition.

#forms(
  $lorentz(P, P) = -1$,
  $(x, y, sqrt(x^2 + y^2 + 1))$,
)

== Line

*Representaton:*
The intersection of a plane passing through origin with the hyperboloid, with a plane normal $arrow(n)$ given by $A crossL B$ for any two points $A, B$ on the line.

#forms(
  ${ P in H^2 | lorentz(P, arrow(n)) = 0 }$,
  [$ell(t) = cosh(t) A + sinh(t) arrow(m)$\
    Where $A$ is on the geodesic and $arrow(m) = A times_cal(L) arrow(n)$.],
)

== Circle

*Representaton:* #todo[Pretty sure this is intersection of a plane with timelike normal and some offset, verify and find some place to cite for this]

Represented as center $C in H^2$ and radius $r in RR$.

#forms(
  ${ P in H^2 | lorentz(-P, C) = cosh(r) }$,
  [],
)

