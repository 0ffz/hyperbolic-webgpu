#import "/lib/template.typ": *

== Move

Allows moving shapes in hyperbolic space by *left clicking* on them and dragging.

Let $A$ be the point where the drag started and $B$ be the point where it ended, then the transform tool applies a Lorentz boost along the geodesic going through $A, B$ with distance $d_(H)(A, B)$.

In other words, when dragging a shape, the point under the cursor will _always_ remain under the cursor, while other points will be moved in a way that preserves hyperbolic distances.

=== Free points/shapes

#definition[
  A point is considered _free_ if it's defined only in terms of two numbers,\
  e.g. `A = (1, 0)` is free, while `C = (1, a)` is not.]

If a shape is constructed in terms of other shapes or points (for instance, `l = line(A, B)` is a geodesic constructed in terms of two points $A, B$), the application will work backwards through each expression to see if it preserves Lorentz transforms, until it has either found all free points or a non-free point. If all points were free and expressions would correctly move the final shape by the Lorentz boost described earlier, it applies the boost to each free point instead.

