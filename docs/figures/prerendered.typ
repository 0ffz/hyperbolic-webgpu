// Figures too expensive to draw on every compile are rendered once to figures/svg/ by
// `python3 tools/render-figures.py` (see figures/render.typ for the list) and embedded here.
//
// While a figure is being rendered (`--input fig=...`), these placeholders are `none`, so the
// diagram modules can be imported without the SVGs existing yet.
#let rendering = "fig" in sys.inputs

#let prerendered(name) = if rendering { none } else { image("/figures/svg/" + name + ".svg") }
