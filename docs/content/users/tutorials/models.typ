#import "/lib/template.typ": *
#import "/figures/diagrams.typ"

= 🚧 Models of the plane

You might have noticed this app has several different "models" you can choose from for your constructions.
In this tutorial, we'll explore what properties do and don't change between different models and how to measure them.

== Setting up the construction

Let's set up a new construction with three shapes:

#plain-note[
  Clear your construction then add a line, circle, and triangle with their respective tools.

  Position each shape so they don't overlap.
]

== Making measurements

Let's make a few measurements before going further:

#plain-note[
  Use the "Angle" tool to measure the angle of one side of the triangle.

  Click again on the "Angle" tool and select "Area" from the list of measurements.

  Click on the circle to get its area.
]

You should see two new variables show up in the construction panel, with an evaluated number on the right.

== Switching models

In the top left of the construction panel you'll find a "Model" dropdown.

#plain-note[
  Click on the dropdown and switch between different models.

  For each model try moving individual points as well as full shapes around.
  What does each shape look like in each model?
]

#note[
  In 3D models like the Hyperboloid, drag on empty space or _right click_ to change the camera perspective. Use the scroll wheel to zoom in and out.
]

Let's focus on a specific model:

#plain-note[ //TODO correct accent for all uses of Poincare
  Switch to the _Poincare Disk_.

  Drag the circle towards the edge of the disk.
]

Your circle should look much smaller now.

However, notice that its area measurement in the construction panel _stayed the same_. As well, the circle always looks like a Euclidean circle.
Similarly, if you move the triangle around, the angle measurement also stays the same.

== Further reading

- To learn more about how each model is related, look at

//TODO delete and link to technical guide?