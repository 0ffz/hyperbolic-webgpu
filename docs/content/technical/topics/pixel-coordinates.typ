#import "/lib/template.typ": *
#import "/figures/diagrams.typ"
#import "/figures/diagrams-3d.typ"

= From pixels to hyperbolic points <topic:mapping-pixels>

In @topics:hyperboloid, I argued that Lorentz-$n$ space gives us a good language for working with shapes and transformations in $H^2$. We can project these coordinates to other models as described in @reference:plane-models, which gives us two different approaches for rendering a model.

- We could generate a @def:triangulation[mesh] for our shapes on the CPU, then upload an approximation of our hyperbolic shapes as a large list of triangles.
//TODO tesselation of a hyperbolic triangle as example
- We could test per pixel whether it is contained inside our outside our shape like the circle in @topic:gpu-rendering.

This project uses the second approach mostly for technical reasons, though as an added benefit it generalizes to any hyperbolic plane model, and any shape for which we can calculate a signed distance field (which we'll introduce in @topic:sdfs). The main requirement we have here is to be able to correctly map any pixel position to a point in $H^2$.

We'll be working in a lot of different spaces and projecting between them throughout this page. The next section gives a quick introduction, with more visuals in @ref:coord-spaces for reference.

== Types of models

Similar to the problem of representing a sphere on a two-dimensional plane, a #link("https://en.wikipedia.org/wiki/Hilbert's_theorem_(differential_geometry)")[theorem] from Hilbert tells us it's impossible to represent distances faithfully for the full hyperbolic plane even in $RR^3$.
Differential geometry gives us a language to talk about the different ways we can represent the $H^2$ and their tradeoffs. For the models we want to support, the main issue is that some are 2-dimensional charts while others are 3-dimensional embeddings.

By 2-dimensional charts we mean a bijection $phi: H^2 -> U$, where $U subset.eq RR^2$ is open. These include the Poincaré disk and upper half plane models.
Here, it's fairly intuitive to use the bijection directly on pixels with $phi^(-1)$ giving points in $H^2$.

To generalize these to our 3-dimensional embeddings like the hyperboloid or hemisphere models, we notice that we have a similar bijection, just with $RR^3$ space. Thus, we only have one added step: that for each pixel we must first find its _world position_ in $RR^3$ where it intersects with the surface, then map it to $H^2$. This also generalizes to charts if we just consider their world position as having $z=0$

== Pixels as camera rays

To find world coordinates for pixels, we cast a ray $r: RR -> RR^3$ out from the camera, then find intersections with our surface for this ray.
It's fairly simple to calculate such a ray extending from an arbitrary pixel on screen using our 4x4 camera matrix. Write it as $ r(t) = p + t d $ for a position vector $p in RR^3$ and direction vector $d in RR^3$.

#figure(
  diagrams.ndc-frustum,
  caption: [A ray being defined in NDC from 0 to 1, then projected back into world space with a matrix inverse],
)<fig:ndc-frustum>

Then we are looking for $t$ such that $r(t)$ lands on our 3D surface. Note that sometimes this may have multiple solutions or none if our ray never intersects our surface.

#figure(
  diagrams.camera-ray,
  caption: [A ray emitted from the camera intersects the hyperboloid at two points],
)<fig:camera-ray>

=== Finding ray intersections

#example(name: [Intersection with the hyperboloid])[
  We just want $lorentz(p + t d, p + t d) = -1$, by definition of the hyperboloid. Expand to:
  $ lorentz(d, d)t^2+2 lorentz(p, d)t + lorentz(p, p) + 1 = 0 $

  Solve for $t$ as a quadratic. We also do additional checks to make sure $r(t)$ has $z$ component above 0 and that only the closer solution $t$ is returned.
]

== Putting it together

Then mapping a pixel to hyperbolic coordinate looks like: $ "pixel" -> "NDC" stretch(->)^"camera ray-cast" "world space ray" stretch(->)^"intersection" "hyperboloid coordinate" $
