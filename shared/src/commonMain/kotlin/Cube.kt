import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3F
import korlibs.memory.reinterpretAsFloat
import kotlin.math.sqrt

object Cube {

    val cubeVertexSize = 16uL + 8uL // Byte size of one cube vertex.
    val cubePositionOffset = 0uL
    val cubeUVOffset = 16uL * 1uL
    val cubeVertexCount = 3u

    fun point(x: Float, y: Float) = Vector3F(x, y, sqrt(x * x + y * y + 1f))

    infix fun Vector3F.crossM(b: Vector3F) = Vector3F(y * b.z - z * b.y, z * b.x - x * b.z, -(x * b.y - y * b.x))

    val vertices = arrayOf(
        TriangleVertex(point(0f, 1f), Vector2F(0f, 1f), 0),
        TriangleVertex(point(-100f, -100f), Vector2F(0f, 0f), 0),
        TriangleVertex(point(1f, 0f), Vector2F(1f, 0f), 0),
    )
    val planes = arrayOf(
        TrianglePlanes(
            vertices[0].position crossM vertices[2].position,
            vertices[2].position crossM vertices[1].position,
            vertices[1].position crossM vertices[0].position,
        )
    )

}

data class TrianglePlanes(
    val n0: Vector3F,
    val n1: Vector3F,
    val n2: Vector3F,
) {
//    fun toFloats(array: FloatArray)
}

data class TriangleVertex(
    val position: Vector3F,
    val uv: Vector2F,
    val planesIndex: Int,
) {
    fun toFloats(array: FloatArray, start: Int) {
        array[start] = position.x
        array[start + 1] = position.y
        array[start + 2] = position.z

        array[start + 4] = uv.x
        array[start + 4 + 1] = uv.y
        array[start + 4 + 2] = planesIndex.reinterpretAsFloat()
    }
}