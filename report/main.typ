// Hyperbolic rendering — project notes.
//
// Build:   typst compile main.typ      (or `typst watch main.typ` while writing)
// The website is built from site.typ instead, see there.
//
// Layout:
//   lib/template.typ     page style + environments (definition, example, point, todo, scan)
//   chapters/NN-*.typ    one file per topic; add a new one and include it below
//   figures/diagrams.typ CeTZ figures, referenced as `diagrams.<name>`
//   figures/scans/       crops from the original handwritten notes (../Hyperbolic rendering.svgz)

#import "lib/template.typ": *

#show: project.with(
  title: "Hyperbolic Rendering",
  author: "Danielle Voznyy",
)

#pagebreak()

#include "chapters/00-notation.typ"
#include "chapters/01-gpu-rendering.typ"
#include "chapters/02-hyperboloid-model.typ"
#include "chapters/03-points.typ"
#include "chapters/04-triangles.typ"
#include "chapters/05-bounding-quads.typ"
#include "chapters/06-signed-distance.typ"
#include "chapters/07-lorentz-transformations.typ"
#include "chapters/08-rendering-hyperboloid.typ"
#include "chapters/09-antialiasing.typ"

= Open questions
#open-questions()

#bibliography(("references.bib", "references-extra.bib"), title: "References")
