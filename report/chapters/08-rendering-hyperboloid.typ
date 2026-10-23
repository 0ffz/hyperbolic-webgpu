#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Rendering the Hyperboloid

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
