#import "/lib/template.typ": *
#import "/figures/diagrams.typ"
#import "/figures/diagrams-3d.typ"

= From pixels to hyperbolic points <topic:mapping-pixels>

In @topics:hyperboloid, I argued that Lorentz-$n$ space gives us a good language for working with shapes and transformations in $H^2$. We can project these coordinates to other models as described in @reference:plane-models, which gives us two different approaches for rendering a model.

- We could @def:tessellation[tessellate] our shapes on the CPU, then upload an approximation of our hyperbolic shapes as a large list of triangles.
//TODO tesselation of a hyperbolic triangle as example
- We could test per pixel whether it is contained inside our outside our shape like the circle in @topic:gpu-rendering.

This project uses the second approach mostly for technical reasons, though as an added benefit it generalizes to any hyperbolic plane model, and any shape for which we can calculate a signed distance field (which we'll introduce in @topic:sdfs). The main requirement we have here is to be able to correctly map any pixel position to a point in $H^2$.

// We can consider the hyperboloid as an object in $RR^3$, i.e. we map $(x,y,t)$ coordinates directly to points in $RR^3$, this gives a sort of "canonical" embedding of the plane in Euclidean space. A #link("https://en.wikipedia.org/wiki/Hilbert's_theorem_(differential_geometry)")[theorem] from Hilbert tells us it's impossible to represent distances faithfully for the full hyperbolic plane, so indeed the surface distorts shapes as they move away from the origin.
// #todo[I think reframe this as we always shoot out a ray and support each model]

We'll be working in a lot of different spaces and projecting between them throughout this page. The next section gives a quick introduction, with more visuals in @ref:coord-spaces for reference.

== Flat models

Models like the Poincare disk or upper-half plane are flat //TODO saying they're conformal more correct? Some special type of projection? Look up terms for this

== Pixels as camera rays

Complicating matters further, the hyperboloid model used by this application allows users to move the camera in 3D Euclidean space, while other projections are 2D.

Given a Hyperbolic point, what is its 3D world coordinate, and given a ray extending from the camera, where does that ray intersect with our 3D embedding.

It's fairly simple to calculate such a ray extending from an arbitrary pixel on screen using our 4x4 camera matrix. Write it as $r(t) = p + t d$ for a position vector $p$ and direction vector $d$.

Then we are looking for $t$ such that $r(t)$ lands on our 3D surface. Note that sometimes this may have multiple solutions or none if our ray never intersects our surface.

== Finding ray intersections

#example(name: [Intersection with the hyperboloid])[
  We just want $lorentz(p + t d, p + t d) = -1$, by definition of the hyperboloid.

  Expand to $lorentz(d, d)t^2+2 lorentz(p, d)t + lorentz(p, p) + 1 = 0$

  Solve for $t$. We also do additional checks to make sure $r(t)$'s $z$ component is indeed above 0 and that only the closer solution $t$ is returned.
]

== Putting it together

Then mapping a pixel to hyperbolic coordinate looks like: $ "pixel" -> "NDC" stretch(->)^"camera ray-cast" "world space ray" stretch(->)^"intersection" "hyperboloid coordinate" $
