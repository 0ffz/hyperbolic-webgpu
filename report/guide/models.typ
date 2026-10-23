#import "../lib/template.typ": *
#import "../figures/diagrams.typ"

= Models of the plane <guide-models>

#grid(
  columns: (1fr, 1fr),
  column-gutter: 1.2em,
  align: horizon,
  keep-colors[#figure(
    diagrams.rectified-klein,
    caption: [Klein model. Geodesics are straight lines.],
  )<fig:rectified-klein>],
  keep-colors[#figure(
    diagrams.rectified-poincare,
    caption: [Poincaré disk. Geodesics are circular arcs.],
  )<fig:rectified-poincare>],
)



// The same plane drawn in different ways: switch the projection in the View panel and
// watch one construction change shape. What is preserved (angles in the disk and
// half-plane, straight lines in Klein) and what is not (distances).
== Poincaré disk

== Upper half-plane

== Klein model

== The hyperboloid
