// The pre-rendered figures: diagrams too slow to redraw on every compile (and on every
// keystroke in the editor). Each is drawn here once, to figures/svg/<name>.svg, and the
// documents embed the SVG through `prerendered(name)` (figures/prerendered.typ).
//
// Render the stale ones with:   python3 tools/render-figures.py
// One by hand (from docs/):     typst compile --input fig=light-cone figures/render.typ figures/svg/light-cone.svg
//
// To pre-render another figure: turn its `#let name = canvas(...)` into a function
// (`#let name-src() = canvas(...)`) so importing the module doesn't draw it, list it below,
// and set `#let name = prerendered("name")` next to it.
#import "/figures/diagrams.typ"
#import "/figures/diagrams-3d.typ"

#let figures = (
  "rectified-klein": diagrams.rectified-klein-src,
  "rectified-poincare": diagrams.rectified-poincare-src,
  "light-cone": diagrams-3d.light-cone-src,
  "bent-circle": diagrams.bent-circle-src,
  "line-span-euclidean": diagrams-3d.line-span-euclidean,
  "line-span-hyperboloid": diagrams-3d.line-span-hyperboloid,
  ..diagrams-3d.circles-panels.enumerate().map(((i, f)) => ("circles-" + str(i + 1), f)).to-dict(),
)

// Read by tools/render-figures.py (`typst eval`).
#metadata(figures.keys())<figure-names>

// Same text as the PDF (lib/template.typ `project`), so labels match the surrounding page.
#set page(width: auto, height: auto, margin: 0pt, fill: none)
#set text(font: "New Computer Modern", size: 10.5pt)

#let name = sys.inputs.at("fig", default: none)
#if name not in (none, "") {
  assert(name in figures, message: "unknown figure " + repr(name) + "; known: " + figures.keys().join(", "))
  figures.at(name)()
}
