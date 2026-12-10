#import "/lib/template.typ": *
#import "/figures/diagrams.typ"
#import "/figures/diagrams-3d.typ"

= The hyperboloid model <topics:hyperboloid>

To support multiple models in our application without needing to reimplement each one separately, we'd like to choose an _underlying model_ to store point coordinates in, then project to other models as needed.

In @topics:hyperbolic-rendering-methods we briefly mentioned the hyperboloid model as being a good choice for efficiently projecting to the Klein model on the GPU.
Since performance isn't nearly as much of a concern for us as in 3D applications, we could realistically use other common hyperbolic plane models (which we cover in @ref:plane-models), so ultimately the choice comes down to which one gives us the best language for working with shapes and isometries.

The upper half-plane model with Möbius transformations lets us reframe these problems from the perspective of complex analysis. Needham's _Visual Complex Analysis_ @tristanneedhamVisualComplexAnalysis2023 shows how these elegantly connect to the isometries of the hyperbolic plane.

Ultimately I avoided this model because much more existing work had been done with the hyperboloid.
After implementing this model, I've come to appreciate it for how closely it maps to existing concepts in computer graphics and linear algebra.

== The hyperboloid

Let's get a visual feel for this space: we can think of the hyperbolic plane as a surface in $RR^3$ satisfying, $ {(x, y, w) : w^2 - x^2 - y^2 = 1, quad w > 0}. $
Lines can be thought of as planes intersecting with this surface, and other models can be defined as projections onto planes as shown below.
This definition, however, doesn't give much insight into _why_ these projections work or why lines should be defined in this way at all.
For the things we'll be implementing, we need a little more machinery!


#figure(
  diagrams.hyperboloid,
  caption: [The hyperboloid with a line segment projected onto the Poincaré disk from $(0,0,-1)$ onto the plane $w=0$.],
)<fig:hyperboloid>

== Lorentz $n$-space

Instead, we start by describing a vector space and equipping it with an inner product:
#theorion-restate(filter: <def:lorentzian-inner-product>)

#theorion-restate(filter: <def:hyperboloid-model>)

For brevity we use the terms time-like, space-like, and light-like to describe the sign of a vector's inner product with itself. This splits them as inside, outside, or on the surface of a "light cone".

#figure(
  diagrams-3d.light-cone(),
  caption: [The upper half of the light cone $lorentz(X, X) = 0$ in $RR^(2,1)$, with the hyperboloid $H^2$ ($lorentz(X, X) = -1$, $w > 0$) inside it. Vectors inside the cone are time-like, vectors outside it are space-like, and vectors on it are light-like.],
)<fig:light-cone>

== Isometries as Lorentz transformations

Lorentz transformations are functions that preserve the inner product above. Ratcliffe shows that these are always linear and introduces a way to write them as matrices:

#definition(source: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.1]])[Lorentzian matrix][
  Let $matrix(J) = op("diag")(1, 1, -1)$, so that $lorentz(x, y) = x^T matrix(J) y$.
  A real $3 times 3$ matrix $matrix(A)$ is _Lorentzian_ (i.e. $A(x) = matrix(A) x$ preserves the inner product) iff $ matrix(A)^T matrix(J) matrix(A) = matrix(J). $
]<def:lorentzian-matrix>

We say Lorentz transformation is _positive_ if it maps positive time-like vectors to positive time-like vectors.
Ratcliffe does work to show every positive Lorentz transformation gives an isometry of $H^n$ and every isometry gives a unique positive Lorentz transformation.
Thus, we can describe all the isometries of hyperbolic space using these matrices.

We write out specific matrices in @ref:lorentz-matrices, for the rest of the rendering section we'll only concern ourselves with the _Lorentz boost_, which lets us apply a hyperbolic translation by distance $d$ along an oriented geodesic. These show up again when we build constructions (e.g. in @topics:dragging-shapes we describe dragging shapes in terms of such Lorentz boosts.)

== Hyperbolic shapes in Lorentz $n$-space

With these definitions laid out, we get some nice definitions for different shapes in our space which we reference in @ref:hyperbolic-shapes.

=== Lines

For the Euclidean plane, we can think of lines as a 2-dimensional vector subspace of $RR^3$ intersecting with the plane at $w=1$.
This is exactly the idea behind _homogeneous coordinates_ we mentioned in @topics:hyperbolic-rendering-methods.
Likewise, it can be shown that indeed the geodesics of $H^n$ are $2$-dimensional time-like vector subspaces of $RR^(n+1)$ intersected with $H^n$. @ratcliffeFoundationsHyperbolicManifolds2006[§3.2]

A good intuition is that a geodesic can be parameterized in terms of (Lorentz) orthonormal vectors (namely a point on the geodesic, and the vector tangent to that point), like we can parameterize a line in terms of a point and direction vector. Then, these vectors define exactly the plane we want for our 2-dimensional subspace. This also means we can represent lines with just one vector, the plane normal given by the Lorentzian cross product $arrow(n) = P crossL arrow(v)$.

#figure(
  diagrams-3d.line-span,
  caption: [(Left) Example in homogeneous coordinates (Right) on the hyperbolic plane],
)<fig:line-span>

#remark[
  This also explains why the Klein model was a projection through the origin: since lines are planes slicing through the hyperboloid, projecting onto $w=1$ through the origin stays on this plane, which gives a straight line in the image.
]

=== Circles and horocycles

Circles can also be thought of as intersections of (this time affine) planes with $H^n$. @gillespieHyperbolicGeometryConformalMaps[§The Hyperboloid Model] gives a simple intuition in $H^2$ and $RR^3$ for this by noting that:
1. Lorentz transformations map affine planes to affine planes
2. The horizontal plane intersected with $H^2$ gives a circle centered at the origin $(0,0,1)$ since the Lorentz inner product is rotationally symmetric. Its radius is defined by the height of the plane.
3. A Lorentz boost preserves distances and can move the center point to any other point on $H^2$, so any circle can be defined with an affine plane.
4. Taking the limit of such a boost to infinity, we get a plane with a light-like normal (visually at a $45^degree$ angle), which is the usual intuition for horocycles as circles with a point at infinity. //TODO be a little bit more precise here

#figure(
  diagrams-3d.circles,
  caption: [A boost being progressively applied to the plane representing a circle],
)<fig:circles>
