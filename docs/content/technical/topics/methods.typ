#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

= Methods of rendering hyperbolic space <topics:hyperbolic-rendering-methods>//TODO of or for? Shorter title?

Computers have dedicated hardware, the graphics processing unit (GPU), for efficiently rendering 3D scenes.
The main difficulty in rendering hyperbolic space on the GPU is that this hardware is built around triangles and most models of hyperbolic space don't preserve straight lines.
We'll explain the rendering pipeline in more detail in @topic:gpu-rendering, for now we give a high level overview of existing methods for rendering hyperbolic space on the GPU. We'll explore some prior work here and establish why we chose signed distance fields as the approach for this app.

== Homogeneous coordinates and the Klein model

It turns out we can retrofit another idea GPU hardware makes extensive use of: homogeneous coordinates.
Despite rendering 3D space, the GPU stores vertices of triangles using _four_ coordinates, with $4 times 4$ matrices acting on them.
The last coordinate is used to normalize the rest, such that a point $(x,y,z) in RR^3$ is represented by $(w x,w y,w z,w) in RR^4$.
The reason for this is allowing rotations, translations, and perspective changes to be represented using only matrix multiplication.

As far back as 1992 @phillipsVisualizingHyperbolicSpace1992 we see the idea to apply a suspiciously similar model of hyperbolic space (the hyperboloid as we'll call it in later chapters) which for hyperbolic $3$-space also uses coordinates in $RR^4$ and also represents isometries of the space with $4 times 4$ matrices. In this model, the last coordinate normalization step is equivalent to projecting to the Klein model (in 3D space this projects hyperbolic points onto the interior of the unit ball). Miraculously, this is the _only_ model where hyperbolic lines _are_ represented by straight lines. // TODO only model up to some basic transformations, worth mentioning?

//TODO diagram of hyperbolic space projected in the unit ball

We'll see later that indeed there's a connection between this representation of hyperbolic space and homogeneous coordinates which makes these coincidences less surprising. For now, the Klein model is the best choice if we wish to make the most out of our GPU when rendering hyperbolic space. This makes it perfect for first-person 3D applications like games, which might have hundreds of thousands of triangles on screen at once.

#link("https://codeparade.net/hyperbolica/")[Hyperbolica] is an example of a 3D game which features exactly this projection for its first person view @codeparadeProjectingSpaceHyperbolica2020 (though it internally does its maths in a different space using Gyrovectors, only the final result is as described above.) #link("https://roguetemple.com/z/")[Hyperrogue] is a 2D game that stores its points in the Lorentz space mentioned above, but supports many projections by approximating shapes with multiple triangles and only mapping their vertices @HyperRogueProgramming.

#keep-colors[#figure(
  image("/assets/images/applications/hyperbolica.webp"),
  caption: [Thumbnail for #link("https://www.youtube.com/watch?v=VYfWfrk5P7w")[Hyperbolica -- official trailer]],
)<fig:hyperbolica>]


== Per-pixel methods

//TODO ask if I can use screenshots from some of these
// #keep-colors[#figure(image(""), caption: [Hyperrogue promotional screenshot])<fig:hyperrogue>]

If we wish to display other models, (or in the case of 3-dimensional space, other Thurston geometries) where lines don't appear straight, there is another class of methods which evaluates shapes per pixel in the fragment shader rather than approximating with triangles.
@coulonRaymarchingThurstonGeometries2022 details these ideas quite extensively, but in short, if we can choose coordinates for a space and define a distance function to a shape, there are computer graphics methods for determining whether each pixel intersects with that shape or not. In 3D graphics, this technique is known as ray-marching, while in 2D models the signed distance function is used directly.

#keep-colors[#figure(
  image("/assets/images/applications/3dimensional-space-h3.webp"),
  caption: [A ray-marched cube tiling in $H^3$ from @coulonRaymarchingThurstonGeometries2022 (#link("https://www.3-dimensional.space/geometries/hyp/")[3-dimensional.space])],
)<fig:3dimensional-space>]

As far as I can tell, there aren't any papers documenting this method for 2D space, but @UnitingSphericalHyperbolic provides an explanation of a really similar approach for rendering hyperbolic tilings on the Poincaré disk model. The main downside to this method is calculating intersections or distances per pixel is much more performance intensive.

== Euclidean primitives

For certain models in 2D specifically, there is one more trick we can apply used by the hyperbolic construction software #link("https://www.cs.unm.edu/~joel/NonEuclid/")[NonEuclid] and some #link("https://www.malinc.se/noneuclidean/en/poincaredisc.php")[GeoGebra worksheets]. In the Poincaré disk and upper-half plane models, geodesics and circles look like regular Euclidean circles. Thus, it's possible to sidestep the question of rendering entirely and just calculate the Euclidean shapes needed to render a construction.

#keep-colors[#figure(
  image("/assets/images/applications/noneuclid.webp"),
  caption: [A construction in the Upper half-plane model in NonEuclid],
)<fig:3dimensional-space>]

== Overview of our rendering method

Our main goals with this software were to:
- Support various models of the plane
- Implement isometries interactively
- Render relatively small constructions (\~100 shapes maximum)

Our small number of shapes make per-pixel methods viable, and Lorentz $2$-space gives clean definitions for shapes.
Thus, for each shape, we define a hyperbolic signed distance function (SDF). For any hyperbolic point $P in H^2$, this gives the hyperbolic distance to the surface of the shape, being negative when outside, positive when inside.

Using a _fragment shader_, we map each pixel to a point in $H^2$ by casting a ray from the camera and finding its intersection with a given model of the plane, then given this distance we evaluate if we're inside or outside a shape.
Lastly, for performance reasons, we find a polygon which visually contains all pixels inside our shape, and as few transparent pixels outside of it as possible.

The rest of this section covers each step in more detail and gives background to better understand the implementation.