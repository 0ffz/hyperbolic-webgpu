#import "/lib/template.typ": *

== Move <ref:tool-move>

Allows moving shapes in hyperbolic space by *left clicking* on them and dragging.
If a drag starts at point $A$ and ends at $B$, the move tool applies the _hyperbolic translation_ from $A$ to $B$ to the selected shape (highlighted in blue).

In other words, when dragging a shape, the point on the shape under the cursor will _always_ remain under the cursor, and the shape will never be distorted in hyperbolic space (any visible distortion is caused only by the projection.)

#definition(name: "Hyperbolic translation")[
  A hyperbolic translation from $A$ to $B$ is the unique direct isometry which:\

  1. Maps $A$ to $B$
  2. Maps the geodesic through $A$ and $B$ to itself.
  3. Has no fixed points in $H^2$
]

=== Dependant shapes

#definition(name: "Free point")[
A point is considered _free_ if it's defined only in terms of two numbers,
e.g. `A = (1, 0)` is free, while `C = (1, a)` is not.
]

If a shape is constructed in terms of other shapes or points (for instance, `l = line(A, B)` is a geodesic constructed in terms of two points $A, B$), the application will work backwards through each expression to see if there is a consistent Lorentz transformation can be applied to each free point which would preserve hyperbolic distances across all of them.

For instance, moving the reflection of a triangle should be allowed since all the dependant points would be moved in the same way, while moving a line made of a point, and a boost applied to the same point would not be, since this would not preserve distances between both points on the line.
Dragging each individual point on the line _is_ allowed since the full line is no longer considered selected, only either point.

