import io.ygdrasil.webgpu.ArrayBuffer
import korlibs.math.geom.Vector3F
import me.dvyy.memorysegment.*
import kotlin.jvm.JvmInline
import kotlin.math.sqrt

object Cube {
    val cubePositionOffset = 0uL
    val cubeUVOffset = 16uL * 1uL
    val cubeVertexCount = 3u

    fun Vec3fStruct.point(x: Float, y: Float) {
        this.x = x
        this.y = y
        this.z = sqrt(x * x + y * y + 1f)
    }

    infix fun Vector3F.crossM(b: Vector3F) = Vector3F(y * b.z - z * b.y, z * b.x - x * b.z, -(x * b.y - y * b.x))

    val cubeVertexArray = arrayOf(
        // float4 position, float2 uv,
        0.0, 1.0, sqrt(1.0 + 1),  0.0, 0.0, 1.0,
        -100.0, -100.0,  sqrt(20_000.0 + 1), 0.0, 0.0, 0.0,
        1.0, 0.0, sqrt(1.0 + 1), 0.0,  1.0, 0.0,
//        0.5, 0.5, 1.0, 1.0,
    ).let { FloatArray(it.size) { index -> it[index].toFloat() } }

    val vertices = Ptr(memorySegmentOf(TriangleVertex.byteSize * 3), TriangleVertex.byteSize, ::TriangleVertex).also {
        it[0] {
            position.point(0f, 1f)
            uv { x = 0f; y = 1f }
        }
        it[1] {
            position.point(-100f, -100f)
            uv { x = 0f; y = 0f }
        }
        it[2] {
            position.point(1f, 0f)
            uv { x = 1f; y = 0f }
        }
    }
//    val vertices = arrayOf(
//        TriangleVertex(point(0f, 1f), Vector2F(0f, 1f), 0),
//        TriangleVertex(point(-100f, -100f), Vector2F(0f, 0f), 0),
//        TriangleVertex(point(1f, 0f), Vector2F(1f, 0f), 0),
//    )
//    val planes = arrayOf(
//        TrianglePlanes(
//            vertices[0].position crossM vertices[2].position,
//            vertices[2].position crossM vertices[1].position,
//            vertices[1].position crossM vertices[0].position,
//        )
//    )

}
class SegmentBuilder<T: SegmentWrapper>() {
    inline fun add(block: T.() -> Unit) {

    }
}

data class TrianglePlanes(
    val n0: Vector3F,
    val n1: Vector3F,
    val n2: Vector3F,
) {
//    fun toFloats(array: FloatArray)
}

inline operator fun <T: SegmentWrapper> T.invoke(block: T.() -> Unit) {
    apply { block(this) }
}
@JvmInline
value class TriangleVertex(override val segment: MemorySegment): SegmentWrapper {
    val position get() = Vec3fStruct(segment.slice(0, 12))
    val uv get() = Vec2fStruct(segment.slice(16, 8))
//    var planesIndex
//        get() = segment.getInt(24)
//        set(value) = segment.setInt(24, value)

    companion object {
        val byteSize = 24
    }
}

@JvmInline
value class Vec2fStruct(override val segment: MemorySegment): SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)
}

@JvmInline
value class Vec3fStruct(override val segment: MemorySegment): SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)
    var z
        get() = segment.getFloat(8)
        set(value) = segment.setFloat(8, value)

//    interface Layout {
//        var x: Int
//        var y: Int
//        var z: Int
//    }
    companion object {
//        ).withByteAlignment(16L)
        val length = 12
        val alignment = 16
    }
}
