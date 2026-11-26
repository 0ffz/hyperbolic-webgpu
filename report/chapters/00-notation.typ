#import "../lib/template.typ": *

This section is for those interested in diving deep into the math needed to build this application. No coding knowledge is assumed, though the first chapter tries to give some background about GPU rendering, as much of our adventures here will be centered around efficiently drawing hyperbolic shapes.

#heading(numbering: none)[Notation]

#table(
  columns: (auto, 1fr, auto),
  stroke: none,
  inset: (x: 0.6em, y: 0.4em),
  table.hline(stroke: 0.6pt),
  table.header([*Object*], [*Notation*], [*Examples*]),
  table.hline(stroke: 0.4pt),
  [Points], [capital italic], [$A, B, C, P, T$],
  [The same point in another model], [prime, only when both models appear together],
    [$A$ on the hyperboloid, $A'$ in the disk],
  [Directions and normals], [lowercase with an arrow], [$arrow(n)_1, arrow(m)_2$],
  [Differences of points], [written out], [$A - P$],
  [Scalars and parameters], [lowercase italic], [$r, t, s, x_A, y_A$],
  [Lines], [$ell$ with a subscript], [$ell_1 (t) = arrow(m)_1 t + A$],
  [Homogeneous coordinates], [same letter as the point or line], [$A = (x_A, y_A, 1)$, $ell = (a, b, c)$],
  [Matrices], [bold upright capital], [$upright(bold(Q))$, $upright(bold(Q))^*$ (adjugate)],
  table.hline(stroke: 0.6pt),
)

A point stands for its position vector, so $A - P$ and $arrow(m) t + A$ make sense
without extra marks. Points in the upper half-plane are complex numbers, still written as
capitals: $A = x_A + i y_A$, with conjugate $overline(A)$. For two vectors in $RR^2$,
$arrow(u) times arrow(v)$ is the scalar $u_x v_y - u_y v_x$.

#pagebreak()
