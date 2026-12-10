#import "/lib/template.typ": *
#import "/figures/diagrams.typ"
#import "/figures/diagrams-3d.typ"

// Summary of a model's properties, shown under its heading.
#let yes-no(b) = if b [#sym.checkmark] else [#sym.crossmark]

#let model-properties(conformal: none, chart: none, bounded: none, geodesics: none) = plain-note({
  // set par(justify: false)
  let tags = (
    (conformal, [Conformal]),
    (chart, [2D Chart]),
    (bounded, [Bounded]),
  )
    .filter(((on, _)) => on)
    .map(((_, title)) => tag(title))
  if tags.len() > 0 {
    [*Properties:* ]
    tags.join(context if target() == "html" { [ ] } else { h(0.4em) })
    linebreak()
  }
  [*Geodesics are:* #geodesics]
})

// Reference

= 🚧 Overview of hyperbolic plane models <ref:plane-models>

We refer to embeddings of the hyperbolic plane as "models" throughout the application, with three currently implemented: the Poincaré disk, upper-half plane, and hyperboloid models. The application stores all points in the hyperboloid model embedded in $RR^3$. To get other models, we use various projections described below.

== The hyperboloid

A vector space with Lorentz inner product, and hyperbolic distance metric definitions. @topics:hyperboloid provides background. Points live on the plane $H^2$. @ref:hyperbolic-shapes describes how various shapes can be seen as planes intersecting with this surface. Below are definitions mainly from Ratcliffe's textbook @ratcliffeFoundationsHyperbolicManifolds2006 for this model.


#model-properties(
  conformal: false,
  chart: false,
  bounded: false,
  geodesics: [Planes with space-like normals through the origin intersected with $H^2$],
)

#figure(
  diagrams-3d.light-cone(),
  caption: [The upper half of the light cone $lorentz(X, X) = 0$ in $RR^(2,1)$, with the hyperboloid $H^2$ ($lorentz(X, X) = -1$, $w > 0$) inside it. Vectors inside the cone are time-like, vectors outside it are space-like, and vectors on it are light-like.],
)<fig:light-cone>

#definition(source: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.1]])[Lorentzian inner product][
  We define the _Lorentzian inner product_ $ lorentz(x, y) = x_1y_1 + x_2y_2 + ... - x_n y_n $
  Then Lorentzian $n$-space is the inner product space consisting of the vector space $RR^n$ with this inner product.
]<def:lorentzian-inner-product>

#remark[Ratcliffe defines this instead with $x_1 y_1$ being negative, however it turns out for us the form above makes it line up more with GPU matrix conventions.]

//TODO is it worth defining in terms of norm, maybe just saying lorentz(x, x) = -1 is fine, is the length intuition worth it?
#definition(source: [@ratcliffeFoundationsHyperbolicManifolds2006[§3.2]])[Hyperboloid model $H^n$][
  Let $ F^n = {x ∈ RR^(n+1) : lorentz(x, x) = -1} $

  Then the _hyperboloid model_ $H^n$ is defined as the positive sheet of $F^n$.
]<def:hyperboloid-model>

// TODO should we refer to the R^3 as R^(2,1) consistently here? Check how terms like "embedding" are used here to be more accurate to Ratcliffe.

//TODO definition of space-like, time-like
// Shape normals can also be embedded in $RR^3$, to classify them we use terms from Ratcliffe like space-like and time-like which indicate whether they land inside or outside the light cone shown below:

=== Gans

#model-properties(
  conformal: false,
  chart: true,
  bounded: false,
  geodesics: [Branches of hyperbolas, or lines through the origin],
)

Projection of the hyperboloid model down to the plane at $w=0$

// The same plane drawn in different ways: switch the projection in the View panel and
// watch one construction change shape. What is preserved (angles in the disk and
// half-plane, straight lines in Klein) and what is not (distances).
== Poincaré disk

#model-properties(
  conformal: true,
  chart: true,
  bounded: true,
  geodesics: [Circular arcs orthogonal to the boundary circle, or diameters],
)
#keep-colors[#figure(
  diagrams.rectified-poincare,
  caption: [#link("https://en.wikipedia.org/wiki/Triheptagonal_tiling")[Triheptagonal tiling] in the Poincaré disk. Original by #link("https://commons.wikimedia.org/wiki/User:Parcly_Taxel")[Parcly Taxel]], //TODO specify what tiling this is
)<fig:rectified-poincare>]
== Upper half-plane

#model-properties(
  conformal: true,
  chart: true,
  bounded: false,
  geodesics: [Semicircles orthogonal to the real axis, or vertical lines],
)

=== Band

#model-properties(
  conformal: true,
  chart: true,
  bounded: false,
  geodesics: [S-shaped curves, or vertical lines],
)

== Beltrami–Klein

#model-properties(conformal: false, chart: true, bounded: true, geodesics: [Straight chords of the boundary circle])

#keep-colors[#figure(
  diagrams.rectified-klein,
  caption: [The same tiling in the Klein model.],
)<fig:rectified-klein>]

- #link("https://en.wikipedia.org/wiki/Beltrami%E2%80%93Klein_model")[Wikipedia]
== Hemisphere

#model-properties(
  conformal: true,
  chart: false,
  bounded: true,
  geodesics: [Vertical planes intersected with the hemisphere],
)

== Further reading

// TODO Add component that embeds video on bundle target, just adds a link in PDF

- An excellent demonstration of each projection can be found on Henry Segerman's YouTube channel, where a light source casts shadows on the Hemisphere model to get other popular models. In a sense, the hemisphere model is the "underlying" model throughout the video, whereas for us it's the hyperboloid.
  https://www.youtube.com/watch?v=eGEQ_UuQtYs


