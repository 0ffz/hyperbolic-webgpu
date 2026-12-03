package me.dvyy.hyperbolic.editor.tools

import androidx.collection.ObjectList
import androidx.collection.objectListOf
import me.dvyy.engine.ui.text.Lucide
import me.dvyy.engine.ui.text.LucideIcon

/** Tools selectable from the "Tools" section. */
enum class Tool(val icon: LucideIcon, val label: String) {
    Move(Lucide.Move, "Move"),
    Point(Lucide.CircleDot, "Point"),
    Midpoint(Lucide.CircleDot, "Midpoint"),
    Line(Lucide.Spline, "Line"),
    Triangle(Lucide.TriangleRight, "Triangle"),
    Reflect(Lucide.MirrorRectangular, "Reflect"),
    Transform(Lucide.Move3D, "Transform"),
    Circle(Lucide.Circle, "Circle points"),
    Intersect(Lucide.SquaresIntersect, "Intersection"),
    Angle(Lucide.Angle, "Angle");

    companion object {
        val toolPanel = listOf<Pair<Tool, ObjectList<Tool>>>(
            Move to objectListOf(),
            Point to objectListOf(),
            Midpoint to objectListOf(),
            Line to objectListOf(),
            Triangle to objectListOf(),
            Reflect to objectListOf(),
//            Transform to objectListOf(),
            Circle to objectListOf(),
            Intersect to objectListOf(),
            Angle to objectListOf(),
        )
    }
}
