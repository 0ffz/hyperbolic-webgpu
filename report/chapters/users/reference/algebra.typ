#import "../../../lib/template.typ": *

= Algebra

Similar to Desmos or GeoGebra, this application lets you define shapes, transformations, and much more using custom expressions. Any tool use actually creates a new entry under the hood, but writing these yourself enables much more powerful visualizations.

== Expressions

You'll find a list of expressions on the left side of the screen. Each line lets you run some calculation and optionally declare a variable, that is, give it a name. Variables can be a shape, real number, or transformaion.

Declared variables must have a unique name, and they can never be reassigned.

```kotlin
A = (0, 0) // A point declaration
A = (0, 1) // Error, cannot redeclare 'A'
p = 3.14   // A real number
B = (p, p) // A point defined in terms of a previous variable
```

== Operators

=== Real numbers

Typical math operators are implemented for real numbers with usual order of operations. Notably, multiplication is always evaluated right-to-left (this matters for matrices).

```kotlin
5 * (1 + 2) / 2 - 1
```

=== Matrices

Matrices can be multiplied, if shapes mismach an error message will be shown

```kotlin
A = (0.0, 0.0)
B1 = boost(xAxis, 1.0)
B2 = boost(yAxis, 1.0)
R = rotate(origin, pi / 2)
Combined = B2 * R * B1 // Each variable above is a 3x3 matrix so can be combined
proj = Combined * A // Gets the projection of A under Combined
```

== Functions

=== Built-in functions

- $(0, 1)$ - Hyperbolic point declaration, given $x,y$ coordinates on the hyperboloid
- $"geodesic"(A, B)$ - The geodesic passing through points $A$ and $B$
- $"circle"("center", "radius")$
- $"midpoint"(A, B)$

=== Custom functions
```kotlin
f(x) = x * x
average(a, b) = (a + b) / 2
t = f(2) // returns 4
avg = average(2, 4) // returns 3
```
