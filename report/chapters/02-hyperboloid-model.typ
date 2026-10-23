#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Storing and projecting vertices

Notice that a vertex in a GPU is general enough that we are not restricted to any coordinate system (i.e. model), the only requirement is that our vertex shader map our input vertex to an output with a position in screen space for our fragment shader to process.

Thus, we can store vertices in some preferred model, and map to other models via projection in a vertex shader.
Now is a good time to go over common hyperbolic plane models and discuss which might be best for our application.

== Hyperbolic plane models

#grid(
  columns: (1fr, 1fr),
  column-gutter: 1.2em,
  align: horizon,
  keep-colors[#figure(
    diagrams.rectified-klein,
    caption: [Klein model. Geodesics are straight lines.],
  )<fig:rectified-klein>],
  keep-colors[#figure(
    diagrams.rectified-poincare,
    caption: [Poincaré disk. Geodesics are circular arcs.],
  )<fig:rectified-poincare>],
)


The *hyperboloid model* seems to be used most often in literature.
For one, it avoids singularities in a finite area.
It also lets us implement transformations efficiently as Lorentz transformations, reusing existing GPU matrix multiplication hardware.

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

== Projecting points

To render a point, we map $f: V_"hyperboloid" -> V_"proj"$ in the vertex shader.

So long as our projection is a plane, the fragment will correctly interpolate, such that $f^(-1)$
gives us a hyperbolic coordinate for a pixel.
An example where this isn't the case is the *Klein model*, which projects on the top half of a sphere.
