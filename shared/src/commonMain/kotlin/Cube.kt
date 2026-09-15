import TriangleVertex
import io.ygdrasil.webgpu.GPUVertexFormat
import me.dvyy.memorysegment.*
import kotlin.jvm.JvmInline
import kotlin.math.sqrt

object Cube {
    val cubePositionOffset = 0uL
    val cubeUVOffset = 16uL * 1uL
    val cubeVertexCount = 4u

    fun Vec3fStruct.point(x: Float, y: Float) {
        this.x = x
        this.y = y
        this.z = sqrt(x * x + y * y + 1f)
    }

    fun Vec3fStruct.crossM(a: Vec3fStruct, b: Vec3fStruct) {
        x = a.y * b.z - a.z * b.y
        y = a.z * b.x - a.x * b.z
        z = -(a.x * b.y - a.y * b.x)
    }

    val cubeVertexArray = arrayOf(
        // float4 position, float2 uv,
        0.0, 1.0, sqrt(1.0 + 1), 0.0, 0.0, 1.0,
        -100.0, -100.0, sqrt(20_000.0 + 1), 0.0, 0.0, 0.0,
        1.0, 0.0, sqrt(1.0 + 1), 0.0, 1.0, 0.0,
//        0.5, 0.5, 1.0, 1.0,
    ).let { FloatArray(it.size) { index -> it[index].toFloat() } }

    val quadVertex = floatArrayOf(-1f, 1f, 1f, 1f, -1f, -1f, 1f, -1f) // Single quad
    val quadData = Ptr(memorySegmentOf(UiQuad.byteSize.toInt() * 1), UiQuad.byteSize, ::UiQuad).also {
        it[0] {
            rect { x = 0f; y = 0f; z = 1f; w = 1f; }
            color { x = 1f; w = 1f}
        }
    }
    val vertices = Ptr(memorySegmentOf(TriangleVertex.byteSize.toInt() * 4), TriangleVertex.byteSize, ::TriangleVertex).also {
        it[0] {
            position.point(0f, 1f)
            uv { x = 0f; y = 1f }
            planesIndex = 0
        }
        it[1] {
            position.point(-100f, -100f)
            uv { x = 0f; y = 0f }
            planesIndex = 0
        }
        it[2] {
            position.point(1f, 0f)
            uv { x = 1f; y = 0f }
            planesIndex = 0
        }
        it[3] {
            position.point(-100f, 100f)
            uv { x = 1f; y = 0f }
            planesIndex = 0
        }
    }

    val planes = Ptr(memorySegmentOf(TrianglePlanes.byteSize.toInt() * 1), TrianglePlanes.byteSize, ::TrianglePlanes)

    fun updateVertices(x: Float, y: Float) {
        vertices[0].position.point(x, y)
    }

    fun recomputePlanes() {
        planes.also {
            it[0] {
                n0.crossM(vertices[0].position, vertices[1].position)
                n1.crossM(vertices[1].position, vertices[2].position)
                n2.crossM(vertices[2].position, vertices[0].position)
            }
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

fun StructLayout.toVertexFormats(): List<GPUVertexFormat> {
    return when (this) {
        Vec2fStruct -> listOf(GPUVertexFormat.Float32x2)
        Vec3fStruct -> listOf(GPUVertexFormat.Float32x3)
        else -> members.flatMap { it.toVertexFormats() }
    }
}

//fun StructLayout.toVertexBufferLayout() {
//    toVertexFormats().mapIndexed { index, format ->
//        VertexAttribute(index, offset)
//    }
//}

class SegmentBuilder<T : SegmentWrapper>() {
    inline fun add(block: T.() -> Unit) {

    }
}

inline operator fun <T : SegmentWrapper> T.invoke(block: T.() -> Unit) {
    apply { block(this) }
}

interface StructLayout {
    val members: List<StructLayout>
    val byteSize: ULong
    val alignment: ULong get() = byteSize

    object FloatLayout : StructLayout {
        override val members: List<StructLayout> = listOf()
        override val byteSize: ULong = 4uL
        override val alignment: ULong = 4uL
    }
}

@JvmInline
value class TrianglePlanes(override val segment: MemorySegment) : SegmentWrapper {
    val n0 get() = Vec3fStruct(segment.slice(0, 12))
    val n1 get() = Vec3fStruct(segment.slice(16, 12))
    val n2 get() = Vec3fStruct(segment.slice(32, 12))

    companion object : StructLayout {
        override val byteSize = 48uL
        override val members: List<StructLayout> = listOf(
            Vec3fStruct,
            Vec3fStruct,
            Vec3fStruct,
        )
    }
}

@JvmInline
value class TriangleVertex(override val segment: MemorySegment) : SegmentWrapper {
    val position get() = Vec3fStruct(segment.slice(0, 12))
    val uv get() = Vec2fStruct(segment.slice(16, 8))
    var planesIndex
        get() = segment.getInt(24)
        set(value) = segment.setInt(24, value)

    companion object : StructLayout {
        override val byteSize = 28uL
        override val members: List<StructLayout> = listOf(
            Vec3fStruct,
            Vec2fStruct,
            StructLayout.FloatLayout,
        )
    }
}

@JvmInline
value class Vec2fStruct(override val segment: MemorySegment) : SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)

    companion object : StructLayout {
        override val byteSize = 8uL
        override val alignment = 8uL
        override val members = listOf(StructLayout.FloatLayout, StructLayout.FloatLayout)
    }
}

@JvmInline
value class Vec3fStruct(override val segment: MemorySegment) : SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)
    var z
        get() = segment.getFloat(8)
        set(value) = segment.setFloat(8, value)

    companion object : StructLayout {
        override val byteSize = 12uL
        override val alignment = 16uL
        override val members = listOf(StructLayout.FloatLayout, StructLayout.FloatLayout, StructLayout.FloatLayout)
    }
}

@JvmInline
value class Vec4fStruct(override val segment: MemorySegment) : SegmentWrapper {
    var x
        get() = segment.getFloat(0)
        set(value) = segment.setFloat(0, value)
    var y
        get() = segment.getFloat(4)
        set(value) = segment.setFloat(4, value)
    var z
        get() = segment.getFloat(8)
        set(value) = segment.setFloat(8, value)
    var w
        get() = segment.getFloat(12)
        set(value) = segment.setFloat(12, value)

    companion object : StructLayout {
        override val byteSize = 16uL
        override val alignment = 16uL
        override val members = listOf(StructLayout.FloatLayout, StructLayout.FloatLayout, StructLayout.FloatLayout, StructLayout.FloatLayout)
    }
}
