#!/usr/bin/env -S sh -c 'typst watch --features bundle,html site.typ site/ --format bundle'

// Hyperbolic rendering — website: how to use the app, an exploratory guide to hyperbolic
// geometry, then the rendering notes. One HTML page per file, built as a typst bundle.
//
// Build:   typst compile --features html,bundle site.typ site/ --format bundle
// Watch:   typst watch --features html,bundle site.typ site/ --format bundle
//
// The PDF is built from main.typ. Both share parts.typ (which pages, in which order)
// and lib/template.typ's `base` rules;
// the web layout is in lib/web.typ and lib/web.css.

#import "lib/web.typ": *

#show: base

// Pages come from parts.typ, shared with main.typ. Files map to pages with `page-path`:
// "usage/tools/point.typ" -> usage/tools/point.html,
// "chapters/bg-gpu-rendering.typ" -> notes/gpu-rendering.html.

#title-page(author: site-author, abstract: include "abstract.typ", include "index.typ")

// Each tab opens on its overview (users/index.html, …), followed by its parts' pages.
#for (tab, t) in tabs {
  web-page(overview-path(tab), none, tab: tab, include t.overview)
  for (id, part) in parts {
    if part.tab != tab { continue }
    for file in part.files { web-page(page-path(id, file), id, include file) }
  }
}

#web-page("notes/open-questions.html", "notes")[
  #heading(numbering: none)[Open questions]
  #open-questions()
]

#web-page("notes/references.html", "notes")[
  #bibliography(("references.bib", "references-extra.bib"), title: "References", style: "ieee")
]

#asset("style.css", read("lib/web.css"))
#for font in (
  "STIXTwoText-VariableFont_wght.woff2",
  "STIXTwoText-Italic-VariableFont_wght.woff2",
  "STIXTwoMath-Regular.woff2",
  "SourceSans3-VariableFont_wght.woff2",
) {
  asset("fonts/" + font, read("assets/fonts/" + font, encoding: none))
}
