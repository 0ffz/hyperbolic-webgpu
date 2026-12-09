#import "/lib/template.typ": *
#import "/figures/diagrams.typ"
#import "/figures/diagrams-3d.typ"

= From pixels to hyperbolic points <topic:mapping-pixels>

In @topics:hyperboloid, I argued that Lorentz-$n$ space gives us a good language for working with shapes and transformations in $H^2$. We can project these coordinates to other models as described in @reference:plane-models.
The main step left for rendering is converting _pixel positions_ to a points in $H^2$.

// We'll be working in a lot of different spaces and projecting between them throughout this page. The next section gives a quick introduction, with more visuals in @ref:coord-spaces for reference.

== Types of models

Similar to the problem of representing a sphere on a two-dimensional plane, a #link("https://en.wikipedia.org/wiki/Hilbert's_theorem_(differential_geometry)")[theorem] from Hilbert tells us it's impossible to represent distances faithfully for the full hyperbolic plane even in $RR^3$.
// Differential geometry gives us a language to talk about the different ways we can represent the $H^2$ and their tradeoffs.
Thus, we get a variety of models with different tradeoffs, the main issue for rendering is that some are 3-dimensional embeddings like the hyperboloid or hemisphere models

Let's start simple. Consider 2-dimensional charts defined by a bijection: $ phi: H^2 -> U "where" U subset.eq RR^2 " is open" $ These include the Poincaré disk and upper half plane models.
Here, it's fairly intuitive to treat pixels as points in $RR^2$ and use the inverse $phi^(-1)$ to get points in $H^2$.

To generalize these to our 3-dimensional embeddings, notice we actually have a similar map $phi: H^2 -> RR^3$ where the image represents points in "world space". Thus, we only have one added step: that for each pixel we must first find its _world position_ in $RR^3$ where it intersects with the surface, then map it to $H^2$. As a bonus, this generalizes to charts if we just consider their world position as having $z=0$

== Pixels as camera rays

To find world coordinates for pixels, we cast a ray $r: RR -> RR^3$ out from the camera, then find intersections with our surface for this ray.
There are standard computer graphics methods to calculate such a ray extending from an arbitrary pixel on screen using our 4x4 camera matrix. Write it as $ r(t) = p + t d $ for a position vector $p in RR^3$, direction vector $d in RR^3$, and $t > 0$ (so we don't draw points behind the camera).

Then we are looking for $t$ such that $r(t)$ lands on our 3D surface. Note that sometimes this may have multiple solutions or none if our ray never intersects our surface. For the surfaces we use, these have nice closed forms we can find.

#figure(
  diagrams.camera-ray,
  caption: [A ray emitted from the camera intersects the hyperboloid at two points],
)<fig:camera-ray>

#example(name: [Intersection with the hyperboloid])[
  We just want $lorentz(p + t d, p + t d) = -1$, by definition of the hyperboloid. Expand using inner product properties to:
  $ lorentz(d, d)t^2+2 lorentz(p, d)t + lorentz(p, p) + 1 = 0 $

  Solve for $t$ as a quadratic. We also do additional checks to make sure $r(t)$ has $z$ component above 0 and that only the closer solution $t$ is returned.
]

== Putting it together

Then mapping a pixel to hyperbolic coordinate looks like: $ "pixel" stretch(->)^"camera ray-cast" "world space ray" stretch(->)^"intersection" "hyperboloid coordinate" $
