#import "/lib/template.typ": *
#import "/figures/diagrams.typ"
#import "/figures/diagrams-3d.typ"

= The hyperboloid model <topics:hyperboloid>

To support multiple models in our application without needing to reimplement each one separately, we'd like to choose an _underlying model_ to store point coordinates in, then project to other models as needed.

In @topics:hyperbolic-rendering-methods we briefly mentioned the hyperboloid model as being a good choice for efficiently projecting to the Klein model on the GPU.
Since performance isn't nearly as much of a concern for us as in 3D applications, we could realistically use other common hyperbolic plane models (which we cover in @reference:plane-models), so ultimately the choice comes down to which one gives us the best language for working with shapes and isometries.

The upper half-plane model with Möbius transformations lets us reframe these problems from the perspective of complex analysis. Needham's _Visual Complex Analysis_ @tristanneedhamVisualComplexAnalysis2023 shows how these elegantly connect to the isometries of the hyperbolic plane.

Ultimately I avoided this model out of fear of floating point precision issues, as points near the $x$-axis approach infinity, and because much more existing work had been done with the hyperboloid.
After implementing this model, I've come to appreciate it for how closely it maps to existing concepts in computer graphics and linear algebra.

== The hyperboloid

Let's get a visual feel for this space: we can think of the hyperbolic plane as a surface in $RR^3$ satisfying, $ {(x, y, t) : t^2 - x^2 - y^2 = 1, quad t > 0}. $
Lines can be thought of a planes intersecting with this surface, and other models can be defined as projections onto planes as shown below.
This definition, however, doesn't give much insight into _why_ these projections work or why lines should be defined in this way at all.
For the things we'll be implementing, we need a little more machinery!


#figure(
  diagrams.hyperboloid,
  caption: [The hyperboloid with a line segment projected onto the Poincaré disk using the plane $t=0$ through $(0,0,-1)$],
)<fig:hyperboloid>

== Lorentz $n$-space

Instead, we start by describing a vector space and equipping it with an inner product:
#theorion-restate(filter: <def:lorentzian-inner-product>)

This gives us the Lorentzian norm (length) of _x_: $ norm(x) = lorentz(x, x)^(1/2) $

#theorion-restate(filter: <def:hyperboloid-model>)

// With these definitions we get pretty familiar vector operations for hyperbolic space that let us cleanly define hyperbolic shapes, transformations, and distances calculations.

== Isometries as Lorentz transformations

We can construct a diagonal matrix $J = op("diag")(1, 1, -1)$ such that multiplying it by our points in $RR^3$ gives the Lorentz inner product.

//TODO fill out this section, mostly Ratcliffe's theorem that isometries <=> Lorentz transformations.
// Also explain a Lorentz boost briefly, perhaps J=diag(-1,1,1) and determinant definition?

#definition(source: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.1]])[Lorentzian matrix][
  Let $upright(bold(J)) = op("diag")(1, 1, -1)$, so that $lorentz(x, y) = x^T upright(bold(J)) y$.
  A real $3 times 3$ matrix $upright(bold(A))$ is _Lorentzian_ iff $ upright(bold(A))^T upright(bold(J)) upright(bold(A)) = upright(bold(J)). $
]<def:lorentzian-matrix>

== Hyperbolic shapes in Lorentz $n$-space

With this inner product, we get some nice definitions for different shapes in our space which we reference in @reference:hyperbolic-shapes.

=== Lines

For the Euclidean plane, we can think of lines as a 2-dimensional vector subspace of $RR^3$ intersecting with the plane at $z=1$.
This is exactly the idea behind _homogeneous coordinates_ we mentioned in @topics:hyperbolic-rendering-methods.
Likewise, it can be shown that indeed the geodesics of $H^n$ are $2$-dimensional vector subspaces of $RR^(n+1)$ intersected with $H^n$. @ratcliffeFoundationsHyperbolicManifolds2006[§3.2]

//TODO double check if this actually matches Ratcliffe's proof or is separate intuition
A good intuition is that a geodesic can be parameterized in terms of (Lorentz) orthonormal vectors (namely a point on the geodesic, and the vector tangent to that point), like we can parameterize a line in terms of a point and direction vector. Then, these vectors define exactly the plane we want for our 2-dimensional subspace. This also means we can represent lines with just one vector, the plane normal.

#figure(
  diagrams-3d.line-span,
  caption: [(Left) Example in homogeneous coordinates (Right) on the hyperbolic plane],
)<fig:line-span>

//
// #definition(
//   name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
// )[Two vectors $x, y$ in $RR^(n+1)$ are Lorentz orthonormal iff $norm(x)^2 = −1$ and $lorentz(x, y) = 0$ and $norm(y)^2 = 1$.]
//
// #theorem(
//   name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
// )[A function $lambda: RR -> H^n$ is a geodesic iff there are Lorentz orthonormal vectors $x, y$ st. $lambda(t) = cosh(t)x + sinh(t)y$.
// ]
//
// Notably this means any geodesic can be parameterized with a vector on the hyperboloid (namely on the geodesic itself), and a spacelike vector representing the tangent at that point. Knowing the plane normal $n$ for our geodesic, we can choose any point $x$ on the geodesic and $y = x crossL n$ where $crossL$ is the Lorentz cross product to get such a parameterization.

=== Circles and horocycles

Circles can also be thought of as intersections of (this time affine) planes with $H^n$. @gillespieHyperbolicGeometryConformalMaps[§The Hyperboloid Model] gives a simple intuition in $H^2$ and $RR^3$ for this by nothing that:
1. Lorentz transformations map affine planes to affine planes
2. The horizontal plane intersected with $H^2$ gives a circle centered at the origin $(0,0,1)$ since the Lorentz inner product is rotationally symmetric. Its radius is defined by the height of the plane.
3. A Lorentz boost preserves distances and can move the center point to any other point on $H^2$, so any circle can be defined with an affine plane.
4. Taking the limit of such a boost to infinity, we get a plane with a time-like normal (visually at a $45^degree$ angle), which is the usual intuition for horocycles as circles with a point at infinity. //TODO be a little bit more precise here

#figure(
  diagrams-3d.circles,
  caption: [A boost being progressively applied to the plane representing a circle],
)<fig:circles>
