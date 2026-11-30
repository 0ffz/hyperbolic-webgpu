#import "lib/template.typ": *

// A link styled as a card: an icon (a Typst symbol as a placeholder) beside a title and
// a one-line description. Styled by `.doc-card` in lib/web.css.
#let doc-card(href, icon, title, body) = context if target() == "html" {
  html.a(href: href, class: "doc-card", {
    html.span(class: "doc-card-title", {
      html.span(class: "doc-card-icon", icon)
      title
    })
    html.span(class: "doc-card-body", body)
  })
} else {
  link(href)[#icon *#title*: #body]
}

An application for creating constructions in the hyperbolic plane. Supports various projections of the plane, interactive tools, and custom algebra definitions. The user guide contains hands-on tutorials, explanations of concepts in the hyperbolic plane meant to help guide someone through concepts in non-euclidean geometry.

// Many ideas in hyperbolic space have good visual intuitions. In particular, geometric constructions on the hyperbolic plane provide a nice playing field for different oprations. There already exists much construction software for the Euclidean plane, but tools for the hyperbolic plane are much less developed. Software like Desmos or GeoGebra have an algebraic expression system, in essense a code interpreter, which enables complex visualizations that aren't possible with simple tools alone. As well, little software exists for interactively visualizing isometries in hyperbolic space.
// This application tries to address these issues while staying accessible in a web browser, and lays the groundwork for visualizing other spaces with powerful tools.
// Its code is free and open source, available on GitHub under the GNU General Public License.

#context if target() == "html" {
  html.div(class: "doc-cards", {
    doc-card(
      "users/index.html",
      sym.floral,
      [User guide],
      [Materials for using the application and learning about hyperbolic space.],
    )
    doc-card(
      "developers/index.html",
      sym.integral,
      [Technical docs],
      [Deeper dive into the math needed to render and construct hyperbolic shapes.],
    )
  })
}
