#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

= The hyperboloid model <topics:hyperboloid>

In @topic:gpu-rendering we set the stage for the GPU shader pipeline. Notably, we get quite a lot of freedom for what data to output in a vertex shader, so long as we can transform our shapes into triangles with positions in NDC.
Since we can project between models fairly easily and would like to let users see the same construction in multiple projections, we need to choose a model to use as our underlying coordinate system.

We cover some common hyperbolic plane models in @reference:plane-models. For this project we chose the hyperboloid, mostly for the nice language (linear algebra) it gives us for shapes and transformations. The broader space is Lorentzian $n$-space as Ratcliffe calls it in @ratcliffeFoundationsHyperbolicManifolds2006[§3].
For the rest of this chapter we'll explore why this particular model is useful for us.

== The hyperboloid

Let's get a visual feel for this space: we can think of the hyperbolic plane as a surface in $RR^3$ satisfying, $ {(x, y, t) : t^2 - x^2 - y^2 = 1, quad t > 0}. $
Lines can be thought of a planes intersecting with this surface, and various projections can be defined with other planes as shown below.
This definition, however, doesn't give much insight into _why_ these projections work or why lines should be defined in this way at all.
For the things we'll be implementing, we need a little more machinery!


#figure(
  diagrams.hyperboloid,
  caption: [The hyperboloid with a line segment projected onto the Poincaré disk using the plane $t=0$ through $(0,0,-1)$],
)<fig:hyperboloid>

== Lorentz $n$-space

Instead, we start by describing a vector space and equipping it with an inner product:
#definition(name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.1]])[
  We define the _Lorentzian inner product_ $ lorentz(x, y) = x_1y_1 + x_2y_2 + ... - x_n y_n $
  Then Lorentzian $n$-space is the inner product space consisting of the vector space $RR^n$ with this inner product.
]

This gives us the Lorentzian norm (length) of _x_: $ norm(x) = lorentz(x, x)^(1/2) $
// #remark[Ratcliffe defines this instead with $x_1 y_1$ being negative, however it turns out for us the form above makes it line up more with GPU matrix conventions.]

#definition(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[
  Let $ F^n = {x ∈ RR^(n+1) : norm(x)^2 = −1} $

  Then the _hyperboloid model_ $H^n$ is defined as the positive sheet of $F^n$.
]

With these definitions we get pretty familiar vector operations for hyperbolic space that let us cleanly define hyperbolic shapes, transformations, and distances calculations.
This model is also useful for its proximity to projective geometry, whose ideas are already used in GPU programming (e.g. GPUs natively store three-dimensional coordinates and transforms in four dimensions, dividing by the last $w$ component when projecting to NDC)

// - There are existing software implementations like @alessioRendering3DHyperbolic describing it.
// - The math we do in this space easily extends to higher dimensions, in particular to 3-dimensional space where our transformations become 4x4 matrices, which the GPU can process extremely efficiently.

== Isometries as Lorentz transformations

//TODO fill out this section, mostly Ratcliffe's theorem that isometries <=> Lorentz transformations.
// Also explain a Lorentz boost briefly, perhaps J=diag(-1,1,1) and determinant definition?

== Hyperbolic shapes in Lorentz $n$-space

With this inner product, we get some nice definitions for different shapes in our space which we reference in @reference:hyperbolic-shapes.
Tying them together is the idea that each shape is really just a plane intersecting with the hyperboloid.

=== Lines

For the Euclidean plane, we can think of lines as a 2-dimensional vector subspace of $RR^3$ intersecting with the plane at $z=1$.
This is exactly the idea behind _homogeneous coordinates_ from projective geometry, and computer graphics (see also @ref:coord-spaces).
Likewise, it can be shown that indeed the geodesics of $H^n$ are $2$-dimensional time-like vector subspaces of $RR^(n+1)$ intersected with $H^n$. @ratcliffeFoundationsHyperbolicManifolds2006[§3.2]

//TODO double check if this actually matches Ratcliffe's proof or is separate intuition
The idea is that a geodesic can be parameterized in terms of orthonormal vectors (namely a point on the geodesic, and the vector tangent to that point), like we can parameterize a line in terms of a point and direction vector. Then, these vectors define exactly the plane we want for our 2-dimensional subspace.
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
