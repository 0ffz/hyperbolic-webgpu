import kotlin.math.sqrt

object Cube {

    val cubeVertexSize = 16uL + 8uL // Byte size of one cube vertex.
    val cubePositionOffset = 0uL
    val cubeUVOffset = 16uL * 1uL
    val cubeVertexCount = 3u

    val cubeVertexArray = arrayOf(
        // float4 position, float2 uv,
        0.0, 1.0, sqrt(1.0 + 1),  0.0, 0.0, 1.0,
        -100.0, -100.0,  sqrt(20_000.0 + 1), 0.0, 0.0, 0.0,
        1.0, 0.0, sqrt(1.0 + 1), 0.0,  1.0, 0.0,
//        0.5, 0.5, 1.0, 1.0,
    ).let { FloatArray(it.size) { index -> it[index].toFloat() } }

}