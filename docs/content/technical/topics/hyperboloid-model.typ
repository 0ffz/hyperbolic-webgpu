#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

= The hyperboloid model <topics:hyperboloid>

In @topic:gpu-rendering we set the stage for the gpu shader pipeline. Notably, we get quite a lot of freedom for what data to output in a vertex shader, and so arises the question of which model to use as our underlying coordinate system. In fact, before we go any further we should acknowledge two _completely different_ approaches we could take here:

//TODO should this be a separate section instead?
- We @def:tessellation[tessellate] our shapes on the CPU, then upload an approximation of our hyperbolic shapes as a large list of triangles.
- We could test per pixel whether it is contained inside our outside our shape.

This project uses the second approach because it avoids a lot of added complexity on the CPU side, and lets us generalize shape definitions using @topic:sdfs. The main requirement we have here is to be able to correctly map any pixel position to a hyperbolic point in our coordinate system.
Indeed,

Thus, we can store vertices in some preferred model, and map to other models via projection in a vertex shader.
We cover some common hyperbolic plane models in @guide-models, though one in particular turns out to be useful for rendering: the hyperboloid, or a little more broadly, Lorentzian $n$-space as Ratcliffe calls it in @ratcliffeFoundationsHyperbolicManifolds2006[§3].
For the rest of this chapter we'll explore why this model is useful and use some definitions from Ratcliffe's textbook.
== Introduction

#definition(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§1]],
)[
  The hyperboloid model for the hyperbolic plane is a surface in $RR^3$ satisfying $ {(x, y, t) | t^2 - x^2 - y^2 = 1, quad t > 0}. $
  A line on the hyperboloid is a branch of a hyperbola obtained by intersecting the model with a Euclidean plane passing through the origin.
]

#figure(
  diagrams.hyperboloid,
  caption: [The hyperboloid with a line segment projected onto the Poincaré disk using the plane $t=0$ through $(0,0,-1)$],
)<fig:hyperboloid>


This model is useful for a few reasons:

- There are existing software implementations like @alessioRendering3DHyperbolic describing it.
- The math we do in this space easily extends to higher dimensions, in particular to 3-dimensional space where our transformations become 4x4 matrices, which the GPU can process extremely efficiently.
- Lorentz matrices let us decompose transformations in this space into a form of translation and rotation, which is both easy to intuit as a user and implement.
- Hyperbolic shapes like geodesics or circles have nice definitions once we write this space in terms of a special inner product.

== Lorentz $n$-space

Actually, the hyperboloid can be seen as a subset of a larger space with its own inner product. The language for this larger space turns out to be useful for us, as many hyperbolic shapes have nice definitions in terms of this inner product.

#definition(name: [@ratcliffeFoundationsHyperbolicManifolds2006[3.1]])[
  We define the Lorentzian inner product $ lorentz(x, y) = x_1y_1 + x_2y_2 + ... - x_n y_n $
  Then Lorentzian $n$-space is the inner product space consisting of the vector space $RR^n$ with this inner product.
]
#remark[Ratcliffe defines this instead with $x_1 y_1$ being negative, however it turns out for us the form above makes it line up more with GPU matrix conventions.]

Notice, we can now redefine our hyperboloid model as points satisfying $||x||^2 = -1$ on this inner product. This generalizes our definitions to higher dimensions but for simplicity we will stick to explicit $(x,y,t)$ coordinates. What Ratcliffe would label $H^2$ we'll call $H^2$.

== Hyperbolic shapes in Lorentz $n$-space

With this inner product, we get some nice definitions for different shapes in our space, as well as parameterizations we discuss below.


#todo[Complete section, the main ideas here are that both geodesics and circles are defined in terms of planes intersecting with the hyperboloid, and these planes have nice definitions as inner products with plane normals. This also enables some tricks with cross products in Euclidean space that generalize to hyperbolic space using a Lorentzian cross product definition.]

#definition(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[Two vectors $x, y$ in $RR^(n+1)$ are Lorentz orthonormal iff $||x||^2 = −1$ and $lorentz(x, y) = 0$ and $||y||^2 = 1$.]

#theorem(
  name: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]],
)[A function $lambda: RR -> H^n$ is a geodesic iff there are Lorentz orthonormal vectors $x, y$ st. $lambda(t) = cosh(t)x + sinh(t)y$.
]

Notably this means any geodesic can be parameterized with a vector on the hyperboloid (namely on the geodesic itself), and a spacelike vector representing the tangent at that point. Knowing the plane normal $n$ for our geodesic, we can choose any point $x$ on the geodesic and $y = x crossL n$ where $crossL$ is the Lorentz cross product to get such a parameterization.


== Lorentz transformations

=== Projecting points

To render a point, we map $f: V_"hyperboloid" -> V_"proj"$ in the vertex shader.

So long as our projection is a plane, the fragment will correctly interpolate, such that $f^(-1)$
gives us a hyperbolic coordinate for a pixel.
An example where this isn't the case is the *Hemisphere model*, which projects on the top half of a sphere.
