#import "../../../lib/template.typ": *
#import "../../../figures/diagrams.typ"
#import "../../../figures/diagrams-3d.typ"

// Reference

= Models of the hyperbolic plane <reference:plane-models>

We refer to projections of the hyperbolic plane as "models" throughout the application, with three currently implemented: the Poincare disk, upper-half plane, and hyperboloid models. The application stores all points in the hyperboloid model embedded in $RR^3$. To get other models, we use various projections described below.

== The hyperboloid

Our underlying coordinate space described in @topics:hyperboloid. Points live on the plane $H^2$. @reference:hyperbolic-shapes describes how various shapes can be seen as planes intersecting with this surface. Their normals can also be embedded in $RR^3$, to classify them we use terms from Ratcliffe like space-like and time-like which indicate whether they land inside or outside the light cone shown below:

// TODO should we refer to the R^3 as R^(2,1) consistently here? Check how terms like "embedding" are used here to be more accurate to Ratcliffe.

#figure(
  diagrams-3d.light-cone(),
  caption: [The upper half of the light cone $lorentz(X, X) = 0$ in $RR^(2,1)$, with the hyperboloid $H^2$ ($lorentz(X, X) = -1$, $t > 0$) inside it. Vectors inside the cone are time-like, vectors outside it are space-like, and vectors on it are light-like.],
)<fig:light-cone>


// The same plane drawn in different ways: switch the projection in the View panel and
// watch one construction change shape. What is preserved (angles in the disk and
// half-plane, straight lines in Klein) and what is not (distances).
== Poincaré disk
#keep-colors[#figure(
  diagrams.rectified-poincare,
  caption: [Poincaré disk. Geodesics are circular arcs.],
)<fig:rectified-poincare>]
== Upper half-plane

== Klein

#keep-colors[#figure(
  diagrams.rectified-klein,
  caption: [Klein model. Geodesics are straight lines.],
)<fig:rectified-klein>]

== Hemisphere

== Further reading

#todo[Add component that embeds video on bundle target, just adds a link in PDF]

- An excellent demonstration of each projection can be found on Henry Segerman's YouTube channel, where a light source casts shadows on the Hemisphere model to get other popular models. In a sense, the hemisphere model is the "underlying" model throughout the video, whereas for us it's the hyperboloid.
  https://www.youtube.com/watch?v=eGEQ_UuQtYs


