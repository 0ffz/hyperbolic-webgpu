#!/usr/bin/env -S sh -c 'typst watch --features bundle,html site.typ site/ --format bundle'

// Build:   typst compile --features html,bundle site.typ site/ --format bundle
// Watch:   typst watch --features html,bundle site.typ site/ --format bundle

#import "lib/web.typ": *
#import "figures/render.typ": figures as prerendered-figures

#show: base

// === Pages ===
// Note: must be declared in order for correct footer navigation

#web-page("index.html", none, html.div(
  class: "title-page",
  {
    html.h1(site-title)
    include "content/index.typ"
  },
))

// Each tab opens on its overview (users/index.html, …), followed by its parts' pages.
#for (tab, t) in tabs {
  web-page(overview-path(tab), none, tab: tab, include t.overview)
  for (id, part) in parts {
    if part.tab != tab { continue }
    for file in part.files { web-page(page-path(file), id, include file) }
  }
}

#web-page("notes/open-questions.html", "appendix")[
  #heading(numbering: none)[Future plans]
  #open-questions()
]

#web-page("notes/references.html", "appendix")[
  #bibliography(("references.bib"), title: "References", style: "ieee")
]

// === Assets ===

// The sidebar logo's mask is inlined into the stylesheet as a data URI: a separate url(logo.svg)
// loads after first paint, so the logo flickered in on every page (notably in Firefox).
// Percent-encode the characters that would break a url("...") string ("%" first).
#let svg-data-uri(svg) = {
  let encoded = svg
    .replace("%", "%25")
    .replace("#", "%23")
    .replace("<", "%3C")
    .replace(">", "%3E")
    .replace("\"", "'")
    .replace(regex("\\s+"), " ")
  "url(\"data:image/svg+xml," + encoded + "\")"
}
#let logo = read("assets/logo.svg")
#asset("style.css", read("lib/web.css").replace("url(logo.svg)", svg-data-uri(logo)))
// Still served on its own for the favicon.
#asset("logo.svg", logo)
#for font in (
  "STIXTwoText-VariableFont_wght.woff2",
  "STIXTwoText-Italic-VariableFont_wght.woff2",
  "NewCMMath-Regular.woff2",
  "SourceSans3-VariableFont_wght.woff2",
  "JetBrainsMono-VariableFont_wght.woff2",
  "JetBrainsMono-Italic-VariableFont_wght.woff2",
  "tabler-icons.woff2",
) {
  asset("fonts/" + font, read("assets/fonts/" + font, encoding: none))
}

// Pre-rendered figures (figures/render.typ), linked from the pages rather than inlined.
#for name in prerendered-figures.keys() {
  let path = "figures/svg/" + name + ".svg"
  asset(path, read(path, encoding: none))
}
