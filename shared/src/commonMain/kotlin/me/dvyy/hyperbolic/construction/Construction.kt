package me.dvyy.hyperbolic.construction

import me.dvyy.hyperbolic.HyperbolicPoint
import kotlin.jvm.JvmInline

/**
 * A construction of hyperbolic shapes. This allows creating shapes in terms of previously constructed shapes.
 */
class Construction {
    val constructed = mutableListOf<Constructed>()
    val primitives = mutableListOf<HyperbolicPrimitive>()
    val names = mutableListOf<String>()
    private var nextPoint = 'A'
    private var nextTriangle = 'a'
    inline fun forEach(block: (handle: ShapeHandle, name: String, constructed: Constructed) -> Unit) {
        for (i in constructed.indices) {
            block(ShapeHandle(i), names[i], constructed[i])
        }
    }

    fun nameOf(handle: ShapeHandle): String = names[handle.id]
    fun point(coordinates: HyperbolicPoint = HyperbolicPoint(0f,0f)): ShapeHandle {
        constructed += Constructed.Point(coordinates)
        names += nextPoint++.toString()
        return ShapeHandle(constructed.lastIndex)
    }

    fun triangle(a: ShapeHandle, b: ShapeHandle, c: ShapeHandle): ShapeHandle {
        constructed += Constructed.Triangle(a, b, c)
        names += nextTriangle++.toString()
        return ShapeHandle(constructed.lastIndex)
    }

    fun getPoint(handle: ShapeHandle): HyperbolicPoint? {
        return (constructed[handle.id] as? Constructed.Point)?.point
    }

    fun setPoint(handle: ShapeHandle, coordinates: HyperbolicPoint) {
        (constructed[handle.id] as? Constructed.Point)?.point = coordinates
    }

    fun build() {
        primitives.clear()
        for (item in constructed) {
            when (item) {
                is Constructed.Point -> {
                    primitives.add(HyperbolicPrimitive.Point(item.point))
                }

                is Constructed.Triangle -> {
                    val a = getPoint(item.a) ?: continue
                    val b = getPoint(item.b) ?: continue
                    val c = getPoint(item.c) ?: continue
                    primitives.add(HyperbolicPrimitive.Triangle(a, b, c))
                }
            }
        }
    }
}

sealed interface Constructed {
    data class Point(var point: HyperbolicPoint) : Constructed
    data class Triangle(var a: ShapeHandle, var b: ShapeHandle, var c: ShapeHandle) : Constructed
}

@JvmInline
value class ShapeHandle(val id: Int)