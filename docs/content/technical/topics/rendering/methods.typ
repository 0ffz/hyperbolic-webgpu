#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

= Methods of rendering hyperbolic space <topics:hyperbolic-rendering-methods>

Computers have dedicated hardware, the graphics processing unit (GPU), for efficiently rendering 3D scenes.
The main difficulty in rendering hyperbolic space on the GPU is that this hardware is built around triangles and most models of hyperbolic space don't preserve straight lines.
This page gives a high level overview of existing methods for rendering hyperbolic space on the GPU. We'll explore some prior work here and establish why we chose signed distance fields as the approach for this app.

== Homogeneous coordinates and the Klein model

It turns out we can retrofit another idea GPU hardware makes extensive use of: homogeneous coordinates.
Despite rendering 3D space, the GPU works with vertices of triangles using _four_ coordinates, with $4 times 4$ matrices acting on them.
It then normalizes using the last coordinate before drawing pixels, such that a point $(x,y,z) in RR^3$ is represented by $(w x,w y,w z,w) in RR^4$.
The reason for this is allowing translations and perspective changes to be represented using matrix multiplication (in $RR^3$ linear transformations could not represent a translation.)

#example[
  To render a 2D image, coordinates can be projected back to $(x, y, 1)$ by dividing each by $w$.
  #figure(
    image("/assets/images/applications/RationalBezier2D.svg"),
    caption: [A Bézier curve represented in $RR^3$ normalized onto the plane $w=1$. Diagram by Wojciech Muła. CC BY-SA 3.0],
  )
]

As far back as 1992 @phillipsVisualizingHyperbolicSpace1992 we see the idea to apply a suspiciously similar model of hyperbolic space (the hyperboloid as we'll call it in later chapters) which for hyperbolic $3$-space also uses coordinates in $RR^4$ and also represents isometries of the space with $4 times 4$ matrices. In this model, the last coordinate normalization step is equivalent to projecting to the Klein model (in 3D space this projects hyperbolic points onto the interior of the unit ball). Miraculously, this is the _only_ model where hyperbolic lines _are_ represented by straight lines (see #link("https://en.wikipedia.org/wiki/Beltrami's_theorem")[Beltrami's theorem].) // TODO only model up to some basic transformations, worth mentioning?

//TODO diagram of hyperbolic space projected in the unit ball

We'll see later that indeed there's a connection between this representation of hyperbolic space and homogeneous coordinates which makes these coincidences less surprising. For now, since matrix multiplication and the division by $w$ are (physically) built into the GPU hardware, the Klein model is the best choice for high performance rendering. This makes it perfect for first-person 3D applications like games, which might have hundreds of thousands of triangles on screen at once.

#example[
  #link("https://codeparade.net/hyperbolica/")[Hyperbolica] is a 3D game which features exactly this projection for its first person view @codeparadeProjectingSpaceHyperbolica2020 (though it internally does its maths in a different space using gyrovectors, only the final result is as described above.)

  #keep-colors[#figure(
    image("/assets/images/applications/hyperbolica.webp"),
    caption: [Thumbnail for #link("https://www.youtube.com/watch?v=VYfWfrk5P7w")[Hyperbolica -- official trailer]],
  )<fig:hyperbolica>]
]

== Triangle subdivision

For models that don't preserve straight lines, we can approximate the result by dividing a shape into many triangles and projecting the vertices into the desired model.

#example[
  #link("https://roguetemple.com/z/")[HyperRogue] is a 2D game that stores its points in the hyperboloid model and supports many projections, some of which approximate shapes using this subdivision approach @HyperRogueProgramming.
  #keep-colors[#figure(
    image("/assets/images/applications/hyperrogue.webp"),
    caption: [Screenshot from the beginning of HyperRogue],
  )<fig:hyperrogue>]
]


== Per-pixel methods

If we wish to display other models, (or other geometries) where lines don't appear straight, there is another class of methods which evaluates shapes per pixel in the _fragment shader_ rather than describing it with triangles. This means doing math per pixel, which is considerably slower.
An extensive explanation can be found in @coulonRaymarchingThurstonGeometries2022. In short, if we can choose coordinates for a space and define a distance function to a shape, there are computer graphics methods for determining whether each pixel intersects with that shape or not.

As far as I can tell, there aren't any papers documenting this method for 2D space, but @UnitingSphericalHyperbolic provides an explanation of a really similar approach for rendering hyperbolic tilings on the Poincaré disk model. The main downside to this method is calculating intersections or distances per pixel is much more performance intensive.
#example[
  #link("https://www.3-dimensional.space")[3-dimensional.space] shows various Thurston geometries with methods explained in @coulonRaymarchingThurstonGeometries2022.
  #keep-colors[#figure(
      image("/assets/images/applications/3dimensional-space-h3.webp"),
      caption: [A ray-marched cube tiling in $H^3$],
    )<fig:3dimensional-space>
  ]
]

== Euclidean primitives

For certain models in 2D specifically, there is one more trick we can apply. In the Poincaré disk and upper-half plane models, geodesics and circles look like regular Euclidean circles or lines. Thus, it's possible to sidestep hyperbolic shapes entirely and just calculate the Euclidean shapes needed to render a construction.

#example[
  #link("https://www.cs.unm.edu/~joel/NonEuclid/")[NonEuclid] is a hyperbolic construction app supporting the disk and upper half-plane models.
  #keep-colors[#figure(
    image("/assets/images/applications/noneuclid.webp"),
    caption: [A construction in the upper half-plane model in NonEuclid],
  )<fig:noneuclid>]
]

== Overview of our rendering method

Our main goals with this software were to:
- Support various models of the plane
- Implement isometries interactively
- Render relatively small constructions (\~100 shapes maximum)

Our small number of shapes make per-pixel methods viable, and  the hyperboloid model gives clean definitions for shapes.
Thus, for each shape, we define a hyperbolic signed distance function (SDF). For any hyperbolic point $P in H^2$, this gives the hyperbolic distance to the boundary of the shape, being negative when outside, positive when inside.

Using a _fragment shader_, we map each pixel to a point in $H^2$ by casting a ray from the camera and finding its intersection with a given model of the plane, then given this distance we evaluate if we're inside or outside a shape.
Lastly, for performance reasons, we find a polygon which visually contains all pixels inside our shape, and as few transparent pixels outside of it as possible.

The rest of this section covers each step in more detail and gives background to better understand the implementation.
