#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

//TODO currently this is looking more like reference, what parts would be most interesting written out as a topic?
// Perhaps isomorphism between this and mobius transformations?
= 🚧 Isometries as Lorentz matrices <ref:lorentz-matrices>

We implement isometries throughout the project (e.g. for dragging shapes) as Lorentz transformations applied to points on the hyperboloid.
This page acts as a reference for what these look like as matrices, as well as useful properties they have.

== Direct isometries

- Boost along the x-axis:

$
  mat(
    cosh(d), 0, sinh(d);
    0, 1, 0;
    sinh(d), 0, cosh(d);
  )
$

== Reflections

Reflections correspond to Lorentz transformations with determinant $-1$. Reflection across a geodesic with spacelike unit normal $arrow(n)$ is:
$ S_(arrow(n))(x)=x-2 lorentz(x, arrow(n)) arrow(n) $

Or in matrix form: $S_(arrow(n))= I - 2arrow(n)arrow(n)^T J$

== Further reading

- _Rendering a 3D hyperbolic space_ @alessioRendering3DHyperbolic