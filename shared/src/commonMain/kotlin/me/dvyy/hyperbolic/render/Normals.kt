package me.dvyy.hyperbolic.render

import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.structs.Vec3fStruct
import me.dvyy.engine.structs.invoke
import me.dvyy.hyperbolic.model.construction.Construction
import me.dvyy.hyperbolic.model.primitive.Primitive
import me.dvyy.hyperbolic.model.primitive.dotM

fun computeNormals(construction: Construction, triangleNormals: StorageBuffer<Vec3fStruct>) {
    triangleNormals.edit { normals ->
        var normalIndex = 0
        construction.primitives.forEach { shape ->
            if(shape is Primitive.Triangle) {
                //TODO write out how this ensures inwards facing normals
                //TODO make sure these stay inwards if ever applying transformations
                val p0 = shape.a
                val p1 = shape.b
                val p2 = shape.c
                val n0 = p0 crossM p1
                val n1 = p1 crossM p2
                val n2 = p2 crossM p0
// n0 is unit-normalised, so the sign matches det(p0, p1, p2)
                val s = if (n0.dotM(p2.toVector()) < 0f) -1f else 1f
                normals[normalIndex + 0](n0 * s)
                normals[normalIndex + 1](n1 * s)
                normals[normalIndex + 2](n2 * s)
            }
            normalIndex += shape.normalCount
        }
    }
}