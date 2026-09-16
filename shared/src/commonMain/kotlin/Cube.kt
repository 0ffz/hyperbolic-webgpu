import io.ygdrasil.webgpu.GPUVertexFormat
import korlibs.io.async.runBlockingNoJs
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3F
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.memorysegment.*
import me.dvyy.shared.generated.resources.Res
import kotlin.jvm.JvmInline
import kotlin.math.sqrt

object Cube {
    private val json = Json { ignoreUnknownKeys = true }
    val atlas = runBlockingNoJs {
        val data = Res.readBytes("files/font-gidole-regular.json")
        println("Read bytes!")
        json.decodeFromString(MSDFAtlas.serializer(), data.decodeToString())
    }

    fun point(x: Float, y: Float): Vector3F {
        return Vector3F(x, y, sqrt(x * x + y * y + 1f))
    }

    fun Vec3fStruct.crossM(a: Vector3F, b: Vector3F) {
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
    val text = "Hello world!".map { char -> atlas.glyphs.first { it.unicode == char.code } }
    val quadData = Ptr(memorySegmentOf(UiQuad.byteSize.toInt() * text.size), UiQuad.byteSize, ::UiQuad).also {
        val glyph = atlas.glyphs.first { it.unicode == '?'.code }
        var xOffset = 0f
        val fontSize = 100
        text.forEachIndexed { index, glyph ->
            it[index] {
                rect {
                    //TODO correctly skip adding triangles for whitespace but advance
                    val glyph = glyph.planeBounds ?: return@rect
                    x = xOffset * fontSize; y = 100f - glyph.top.toFloat() * fontSize; z = glyph.width.toFloat() * fontSize; w = glyph.height.toFloat() * fontSize;
                }
                color { x = 1f; y = 1f; z = 1f; w = 1f }
                atlasBounds {
                    val glyph = glyph.atlasBounds ?: return@atlasBounds
                    val width = atlas.atlas.width.toFloat()
                    val height = atlas.atlas.height.toFloat()
                    x = glyph.left.toFloat() / width
                    y = 1f - glyph.top.toFloat() / height
                    z = glyph.width.toFloat() / width
                    w = glyph.height.toFloat() / height
                }
            }
            xOffset += glyph.advance.toFloat()
        }
//        it[0] {
//        }
//        it[1] {
//            rect { x = 20f; y = 120f; z = 100f; w = 100f; }
//            color { x = 0f; y = 1f; w = 1f }
//        }
    }

    fun Vector3F.toPoincareDisk(): Vector2F {
        return Vector2F(x / (z + 1.0), y / (z + 1.0))
    }

    val vertices = Ptr(memorySegmentOf(TriangleVertex.byteSize.toInt() * 4), TriangleVertex.byteSize, ::TriangleVertex).also {
        it[0] {
            position(-1f, -1f) //.point(0f, 1f)
            uv { x = 0f; y = 0f }
            planesIndex = 0
        }
        it[1] {
            position(-1f, 1f) //(-100f, -100f)
            uv { x = 0f; y = 1f }
            planesIndex = 0
        }
        it[2] {
            position(1f, -1f)
            uv { x = 1f; y = 0f }
            planesIndex = 0
        }
        it[3] {
            position(1f, 1f)
            uv { x = 1f; y = 1f }
            planesIndex = 0
        }
    }
    val normalPositions = mutableListOf(point(0f, 1f), point(-100f, -100f), point(1f, 0f))

    val planes = Ptr(memorySegmentOf(TrianglePlanes.byteSize.toInt() * 1), TrianglePlanes.byteSize, ::TrianglePlanes)
    val uiUniforms = UiUniforms(memorySegmentOf(16))

    fun updateVertices(x: Float, y: Float) {
        normalPositions[0] = point(x, y)
        val minX = normalPositions.minOf { it.toPoincareDisk().x }
        val maxX = normalPositions.maxOf { it.toPoincareDisk().x }
        val minY = normalPositions.minOf { it.toPoincareDisk().y }
        val maxY = normalPositions.maxOf { it.toPoincareDisk().y }
        // bound vertices to cube
        //TODO handle cases where midpoints extend beyond each vertex position
        vertices[0].position(minX, minY)
        vertices[1].position(minX, maxY)
        vertices[2].position(maxX, minY)
        vertices[3].position(maxX, maxY)
    }

    fun recomputePlanes() {
        planes.also {
            it[0] {
                n0.crossM(normalPositions[0], normalPositions[1])
                n1.crossM(normalPositions[1], normalPositions[2])
                n2.crossM(normalPositions[2], normalPositions[0])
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

