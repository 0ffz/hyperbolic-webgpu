#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= The hyperboloid model

Notice that a vertex in a GPU is general enough that we are not restricted to any coordinate system (i.e. model), the only requirement is that our vertex shader map our input vertex to an output with a position in screen space for our fragment shader to process.

Thus, we can store vertices in some preferred model, and map to other models via projection in a vertex shader.
We cover some common hyperbolic plane models in @guide-models, though one in particular turns out to be useful for rendering: the hyperboloid, or a little more broadly Lorentzian $n$-space as Ratcliffe calls it in @ratcliffeFoundationsHyperbolicManifolds2006[§3].

== Why the hyperboloid

The *hyperboloid model* seems to be used most often in literature.
- It avoids singularities in a finite area.
- The math we do in this space easily extends to higher dimensions, in particular to 3-dimensional space where our transformations become 4x4 matrices which the GPU can process extremely efficiently.


Points in this model satisfy ${(x, y, t) | t^2 = x^2 + y^2 + 1, quad t > 0}.$

#todo[Talk about Lorentz inner product, and give some background on this model.]
#grid(
  columns: (45%, 1fr),
  column-gutter: 1.2em,
  align: horizon,
  [#figure(diagrams.hyperboloid)<fig:hyperboloid>],
  [
    *Lines* are the intersection of planes through two points and the origin with the
    hyperboloid.

    *Projection onto the Poincaré disk* is projection onto the plane $t = 0$ through
    $(0, 0, -1)$.
  ],
)

== Lorentz $n$-space
#todo[Definitions from Ratcliffe]

== Hyperbolic shapes in Lorentz $n$-space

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

#definition(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[Two vectors $x, y$ in $RR^(n+1)$ are Lorentz orthonormal iff $||x||^2 = −1$ and $lorentz(x, y) = 0$ and $||y||^2 = 1$.]

#theorem(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[A function $lambda: RR -> H^n$ is a geodesic iff there are Lorentz orthonormal vectors $x, y$ st. $lambda(t) = cosh(t)x + sinh(t)y$.
]

Notably this means any geodesic can be parameterized with a vector on the hyperboloid (namely on the geodesic itself), and a spacelike vector representing the tangent at that point. Knowing the plane normal $n$ for our geodesic, we can choose any point $x$ on the geodesic and $y = x times_cal(L) n$ where $times_cal(L)$ is the Lorentz cross product to get such a parameterization.


== Lorentz transformations

=== Projecting points

To render a point, we map $f: V_"hyperboloid" -> V_"proj"$ in the vertex shader.

So long as our projection is a plane, the fragment will correctly interpolate, such that $f^(-1)$
gives us a hyperbolic coordinate for a pixel.
An example where this isn't the case is the *Klein model*, which projects on the top half of a sphere.
