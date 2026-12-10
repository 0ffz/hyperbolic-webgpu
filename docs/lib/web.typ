// Website shell for site.typ: one HTML document per page, laid out with PDF-like
// typography, a contents sidebar, running head and prev/next links.
//
// The site is split into the parts in ../summary.typ, grouped into the tabs listed there.
// The sidebar shows the current page's tab, listing each of its parts as a collapsible
// section.
// Every page starts with a <page-start> marker (from template.typ) holding its part and
// path. The sidebar, prev/next links and <title> come from querying those markers together
// with the first heading on each page, so pages don't need to know about the site.
//
// A page's first heading decides where it sits in the contents: a page starting with `==`
// is listed indented under the `=` page before it (e.g. each tool under "Tools").

#import "template.typ": *
// #import "@preview/typhoon:0.2.0": *
#import "@preview/use-tabler-icons:0.20.0": *

#let site-title = "Hyperbolic Rendering"
#let site-author = "Danielle Voznyy"

// The part of the previous page, to restart the heading counter when a new part begins.
#let current-part = state("web-part", none)

// A Tabler icon by name (https://tabler.io/icons). On the site it's a <span class="ti"> with
// the icon's codepoint, styled by the webfont in lib/web.css, so Typst never looks up the
// "tabler-icons" font (no "unknown font family" warning). The PDF needs the font installed.
#let icon(name, ..args) = context if target() == "html" {
  html.span(class: "ti", aria-hidden: true, tabler-icon-map.at(name))
} else {
  tabler-icon(name, tabler-icon-map: tabler-icon-map, ..args)
}

// HTML path of a source file, mirroring its path under content/:
// "content/technical/topics/hyperboloid-model.typ" becomes "technical/topics/hyperboloid-model.html".
#let page-path(file) = (
  file.replace(regex("^content/"), "").replace(regex("(^|/)\d+-"), "$1").replace(regex("\.typ$"), ".html")
)

// Typst rewrites label links relative to the current page, but plain string hrefs are
// emitted as-is, so make those relative to `from` by hand.
#let href(target, from) = "../" * (from.split("/").len() - 1) + target

// Every page as (part, path, heading, sections). heading is the page's first
// heading (none for the title page), sections are the headings one level below it.
// Typst orders locations across a bundle's documents in source order, so "headings after
// this marker, before the next one" works.
#let pages() = {
  let markers = query(<page-start>)
  markers
    .enumerate()
    .map(((i, m)) => {
      let sel = selector(heading).after(m.location())
      if i + 1 < markers.len() { sel = sel.before(markers.at(i + 1).location()) }
      let hs = query(sel)
      // The home page's headings are its own sections, not a title for the contents.
      let first = if m.value.path == "index.html" { none } else { hs.at(0, default: none) }
      (..m.value, heading: first, sections: if first == none { () } else { hs.filter(h => h.level == first.level + 1) })
    })
}

// Headings' content as a plain string, for <title>.
#let plain(it) = if type(it) == str { it } else if it.has("text") { it.text } else if it.has("children") {
  it.children.map(plain).join()
} else if it.has("body") { plain(it.body) } else if it == [ ] { " " } else { "" }

#let heading-number(h) = if h.numbering != none {
  numbering(h.numbering, ..counter(heading).at(h.location()))
}

// A contents line like the PDF outline: title, dot leader, number on the right where a
// page number would be. Unnumbered pages (Notation, References) are just the title, like
// a book's preface.
#let toc-entry(h, class: none) = html.elem(
  "li",
  attrs: if class != none { (class: class) } else { (:) },
  link(h.location(), {
    html.span(class: "title", h.body)
    let num = heading-number(h)
    // The dot leader between them is drawn by lib/web.css.
    if num != none { html.span(class: "num") }
  }),
)

// One part's pages, indented by their first heading's level. The current page's sections
// (or every page's, with `expand: true`) are listed underneath it.
#let part-contents(all, part, current: none, expand: false) = html.ol(class: "toc", for p in all.filter(p => (
  p.part == part
)) {
  if p.heading == none { continue }
  let here = current != none and p.path == current.path
  let classes = ("level-" + str(p.heading.level), if here { "current" }).filter(c => c != none)
  toc-entry(p.heading, class: classes.join(" "))
  if (here or expand) and p.sections.len() > 0 {
    html.li(html.ol(p.sections.map(s => toc-entry(s)).join()))
  }
})

// HTML path of a tab's overview page, where clicking the tab leads.
#let overview-path(tab) = tab + "/index.html"

// The tab a page belongs to: its part's tab, or the tab it is the overview of. The title
// page belongs to neither, so it shows the first tab.
#let page-tab(p) = if p == none { tabs.keys().first() } else if p.part != none { parts.at(p.part).tab } else if (
  p.at("tab", default: none) != none
) { p.tab } else { tabs.keys().first() }

// The tabs under the site title (from summary.typ): one link per tab, pointing at its
// overview page, with the current page's tab marked. Purely links, no JS: a tab is
// "selected" because you are on one of its pages.
#let tab-bar(path, current-tab) = html.div(class: "tabs", for (tab, t) in tabs {
  let class = ("tab", if tab == current-tab { "current" }).filter(c => c != none).join(" ")
  html.a(href: href(overview-path(tab), path), class: class, t.title)
})

// Sidebar: the site title and the tabs in one raised section, then the current tab's parts
// as <details> sections. No JS: the browser handles the toggling.
#let sidebar(path) = context {
  let all = pages()
  let current = all.find(p => p.path == path)
  let current-tab = page-tab(current)
  html.div(class: "sidebar-head", {
    // On small screens the rest of the sidebar is hidden until this checkbox is ticked (see web.css).
    html.div(class: "site-title-row", {
      // Content block in code form: a space between the two would become its own flex item.
      html.a(href: href("index.html", path), class: "site-title", {
        html.span(class: "site-logo", aria-hidden: true)
        site-title
      })
      html.label(class: "nav-toggle", {
        html.elem("input", attrs: (type: "checkbox", aria-label: "Menu"))
        icon("menu-2")
      })
    })

    html.div(class: "sidebar-links", {
      html.a(href: "/app", [#icon("external-link") Run app])
      html.a(href: "https://github.com/0ffz/hyperbolic-webgpu", [#icon("brand-github") Source])
    })
    tab-bar(path, current-tab)
  })
  for (id, part) in parts {
    if part.tab != current-tab { continue }
    if all.find(p => p.part == id) == none { continue }
    html.details(class: "part", open: true, {
      html.summary(part.title)
      part-contents(all, id, current: current)
    })
  }
}

#let page-link(p, rel, from) = html.a(href: href(p.path, from), rel: rel, class: rel, {
  html.span(class: "dir", if rel == "prev" [← Previous] else [Next →])
  html.span(if p.heading == none [Contents] else { p.heading.body })
})

// One page of the site, in `part` (none for the title page and the tab overviews, which
// pass their `tab` instead).
#let web-page(path, part, body, tab: none) = document(path, html.html(lang: "en", {
  html.head({
    html.meta(charset: "utf-8")
    html.meta(name: "viewport", content: "width=device-width, initial-scale=1")
    context {
      let p = pages().find(p => p.path == path)
      html.title(if p.heading == none { site-title } else { plain(p.heading.body) + " · " + site-title })
    }
    html.link(rel: "icon", type: "image/svg+xml", href: href("logo.svg", path))
    html.link(rel: "stylesheet", href: href("style.css", path))
    // context { html.style(tailwind-css()) }
  })
  // The home page shows the first tab's sidebar (see page-tab).
  html.body({
    // show std.html.elem: update-elem
    page-start(part: part, tab: tab, path: path)
    html.nav(class: "sidebar noPrint", sidebar(path))
    html.main(class: "sheet", {
      html.header(class: "running-head", {
        html.span(site-title)
        html.span(if part != none { parts.at(part).title } else if tab != none { tabs.at(tab).title } else {
          site-author
        })
      })
      html.article({
        set heading(numbering: if part == none { none } else { parts.at(part).heading-numbering })
        context if current-part.get() != part { counter(heading).update(0) }
        current-part.update(part)
        body
      })
      html.footer(class: "running-foot", context {
        let all = pages()
        let i = all.position(p => p.path == path)
        html.div(class: "pager noPrint", {
          if i > 0 { page-link(all.at(i - 1), "prev", path) }
          if i + 1 < all.len() { page-link(all.at(i + 1), "next", path) }
        })
      })
    })
  })
}))
