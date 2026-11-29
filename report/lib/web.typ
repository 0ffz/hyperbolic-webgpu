// Website shell for site.typ: one HTML document per page, laid out with PDF-like
// typography, a contents sidebar, running head and prev/next links.
//
// The site is split into the parts in ../parts.typ, grouped into the tabs listed there.
// The sidebar shows the current page's tab, listing each of its parts as a collapsible
// section.
// Every page starts with a <page-start> marker (from template.typ) holding its part and
// path. The sidebar, prev/next links and <title> come from querying those markers together
// with the first heading on each page, so pages don't need to know about the site.
//
// A page's first heading decides where it sits in the contents: a page starting with `==`
// is listed indented under the `=` page before it (e.g. each tool under "Tools").

#import "template.typ": *

#let site-title = "Hyperbolic Rendering"
#let site-author = "Danielle Voznyy"

// The part of the previous page, to restart the heading counter when a new part begins.
#let current-part = state("web-part", none)

// HTML path of a source file in `part`: "chapters/bg-gpu-rendering.typ" in notes becomes
// "notes/gpu-rendering.html". The first folder is replaced by the part, deeper folders stay.
#let page-path(part, file) = {
  let segments = file.split("/").slice(1)
  let name = segments.last().replace(regex("^\d+-"), "").replace(".typ", ".html")
  (part, ..segments.slice(0, -1), name).join("/")
}

// Typst rewrites label links relative to the current page, but plain string hrefs are
// emitted as-is, so make those relative to `from` by hand.
#let href(target, from) = "../" * (from.split("/").len() - 1) + target

// Every page as (part, path, heading, sections). heading is the page's first
// heading (none for the title page), sections are the headings one level below it.
// Typst orders locations across a bundle's documents in source order, so "headings after
// this marker, before the next one" works.
#let pages() = {
  let markers = query(<page-start>)
  markers.enumerate().map(((i, m)) => {
    let sel = selector(heading).after(m.location())
    if i + 1 < markers.len() { sel = sel.before(markers.at(i + 1).location()) }
    let hs = query(sel)
    let first = hs.at(0, default: none)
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
#let toc-entry(h, class: none) = html.elem("li", attrs: if class != none { (class: class) } else { (:) },
  link(h.location(), {
    html.span(class: "title", h.body)
    let num = heading-number(h)
    // The dot leader between them is drawn by lib/web.css.
    if num != none { html.span(class: "num") }
  }),
)

// One part's pages, indented by their first heading's level. The current page's sections
// (or every page's, with `expand: true`) are listed underneath it.
#let part-contents(all, part, current: none, expand: false) = html.ol(class: "toc", for p in all.filter(p => p.part == part) {
  if p.heading == none { continue }
  let here = current != none and p.path == current.path
  let classes = ("level-" + str(p.heading.level), if here { "current" }).filter(c => c != none)
  toc-entry(p.heading, class: classes.join(" "))
  if (here or expand) and p.sections.len() > 0 {
    html.li(html.ol(p.sections.map(s => toc-entry(s)).join()))
  }
})

// The tabs under the site title (from parts.typ): one link per tab, pointing at the first
// page of its first part, with the current page's tab marked. Purely links, no JS: a tab
// is "selected" because you are on one of its pages.
#let tab-bar(all, path, current-tab) = html.div(class: "tabs", for (tab, title) in tabs {
  let first = all.find(p => p.part != none and parts.at(p.part).tab == tab)
  let class = ("tab", if tab == current-tab { "current" }).filter(c => c != none).join(" ")
  if first == none { html.span(class: class, title) } else {
    html.a(href: href(first.path, path), class: class, title)
  }
})

// Sidebar: the site title and the tabs in one raised section, then the current tab's parts
// as <details> sections. No JS: the browser handles the toggling.
#let sidebar(path) = context {
  let all = pages()
  let current = all.find(p => p.path == path)
  // The title page belongs to no part, so it shows the first tab.
  let current-tab = if current == none or current.part == none { tabs.keys().first() } else {
    parts.at(current.part).tab
  }
  html.div(class: "sidebar-head", {
    html.a(href: href("index.html", path), class: "site-title", site-title)
    tab-bar(all, path, current-tab)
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

// One page of the site, in `part` (none for the title page).
#let web-page(path, part, body) = document(path, html.html(lang: "en", {
  html.head({
    html.meta(charset: "utf-8")
    html.meta(name: "viewport", content: "width=device-width, initial-scale=1")
    context {
      let p = pages().find(p => p.path == path)
      html.title(if p.heading == none { site-title } else { plain(p.heading.body) + " · " + site-title })
    }
    html.link(rel: "stylesheet", href: href("style.css", path))
  })
  html.body({
    page-start(part: part, path: path)
    html.nav(class: "sidebar noPrint", sidebar(path))
    html.main(class: "sheet", {
      html.header(class: "running-head", {
        html.span(site-title)
        html.span(if part == none { site-author } else { parts.at(part).title })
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

// The title page: title block, an optional abstract, then every part's contents down to
// sections, like the start of a book.
#let title-page(author: none, date: none, abstract: none) = web-page("index.html", none, html.div(class: "title-page", {
  html.h1(site-title)
  html.p(class: "byline", (author, date).filter(x => x != none).join(" · "))
  if abstract != none {
    html.section(class: "abstract", {
      html.h2[Abstract]
      abstract
    })
  }
  html.section(class: "contents", {
    html.h2[Contents]
    context {
      let all = pages()
      for (id, part) in parts {
        if all.find(p => p.part == id) == none { continue }
        html.h3(class: "part-title", part.title)
        part-contents(all, id, expand: true)
      }
    }
  })
}))
