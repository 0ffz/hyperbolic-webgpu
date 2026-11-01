#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Shapes
#table(
  columns: (1fr, 1fr, 1fr, 1fr),
  stroke: 0.5pt + rgb("666675"),
  table.header[*Shape*][*Implicit form*][*Parameterization*][*SDF*],
  // POINT
  [*Point*],
  [$lorentz(p, p) = -1$],
  [$(x, y, sqrt(x^2 + y^2+1))$],
  [],
  // GEODESIC
  [*Geodesic*\ with plane normal $n$],
  [${ p in HH | lorentz(p, n) = 0}$],
  [$lambda(t) = cosh(t)x + sinh(t)y$; $x$ is on the geodesic and $y = x times_cal(L) n$],
  [],
  // CIRCLE
  [*Circle*\ with center $c$, radius $r$],
  [${ p in HH | lorentz(-p, c) = cosh(r)}$]
)

== Point

- *Parameterization*: $(sinh)$

== Line

Defined by a normal $n$.

#definition(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[Two vectors $x, y$ in $RR^(n+1)$ are Lorentz orthonormal iff $||x||^2 = −1$ and $lorentz(x, y) = 0$ and $||y||^2 = 1$.]

#theorem(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[A function $lambda: RR -> H^n$ is a geodesic iff there are Lorentz orthonormal vectors $x, y$ st. $lambda(t) = cosh(t)x + sinh(t)y$.
]

Notably this means any geodesic can be parameterized with a vector on the hyperboloid (namely on the geodesic itself), and a spacelike vector representing the tangent at that point. Knowing the plane normal $n$ for our geodesic, we can choose any point $x$ on the geodesic and $y = x times_cal(L) n$ where $times_cal(L)$ is the Lorentz cross product to get such a parameterization.
