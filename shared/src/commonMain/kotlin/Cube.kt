import io.ygdrasil.webgpu.GPUVertexFormat
import korlibs.io.async.runBlockingNoJs
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.memorysegment.*
import me.dvyy.shared.generated.resources.Res
import kotlin.jvm.JvmInline
import kotlin.math.sqrt

object Cube {
    private val json = Json { ignoreUnknownKeys = true }
    val atlas = runBlockingNoJs {
        val data = Res.readBytes("files/font-hack-regular.json")
        println("Read bytes!")
        json.decodeFromString(MSDFAtlas.serializer(), data.decodeToString())
    }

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

    val quadData = Ptr(memorySegmentOf(UiQuad.byteSize.toInt() * 2), UiQuad.byteSize, ::UiQuad).also {
        val glyph = atlas.glyphs.first { it.unicode == '?'.code }
        it[0] {

            rect {
                val glyph = glyph.planeBounds!!
                val fontSize = 100
                x = 20f; y = 20f; z = glyph.width.toFloat() * fontSize; w = glyph.height.toFloat() * fontSize; }
            color { x = 1f; y = 1f; z = 1f; w = 1f }

            atlasBounds {
                val glyph = glyph.atlasBounds!!
                val width = atlas.atlas.width.toFloat()
                val height = atlas.atlas.height.toFloat()
                x = glyph.left.toFloat() / width
                y = 1f - glyph.top.toFloat() / height
                z = glyph.width.toFloat() / width
                w = glyph.height.toFloat() / height
            }
        }
        it[1] {
            rect { x = 20f; y = 120f; z = 100f; w = 100f; }
            color { x = 0f; y = 1f; w = 1f }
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
    val uiUniforms = UiUniforms(memorySegmentOf(16))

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
}

@JvmInline
value class UiUniforms(override val segment: MemorySegment) : SegmentWrapper {
    val viewport get() = Vec2fStruct(segment.slice(0, 8))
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

