import io.ygdrasil.webgpu.GPUVertexFormat
import korlibs.io.async.runBlockingNoJs
import korlibs.math.geom.Vector2F
import korlibs.math.geom.Vector3F
import kotlinx.serialization.json.Json
import me.dvyy.engine.core.text.MSDFAtlas
import me.dvyy.engine.structs.Struct
import me.dvyy.engine.structs.Vec2fStruct
import me.dvyy.engine.structs.Vec3fStruct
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
    val text = "Test text".map { char -> atlas.glyphs.first { it.unicode == char.code } }
    val quadData = Ptr(memorySegmentOf(UiQuad.byteSize.toInt() * text.size), UiQuad.byteSize, ::UiQuad).also {
        var xOffset = 0f
        val fontSize = 50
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
    fun Vector3F.toUpperHalfPlane(): Vector2F {
        return Vector2F(x / (z + y), 1 / (z - y))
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
    val hyperbolicPoints = mutableListOf(point(0f, 1f), point(-100f, -100f), point(1f, 0f))

    val planes = Ptr(memorySegmentOf(TrianglePlanes.byteSize.toInt() * 1), TrianglePlanes.byteSize, ::TrianglePlanes)
    val uiUniforms = CameraUniforms(memorySegmentOf(16))

    init {
//        updateVertices(-1f, -1f)
        recomputePlanes()
    }
    fun updateVertices(x: Float, y: Float) {
        val closestPoint = hyperbolicPoints.minBy {
            val screen = it.toPoincareDisk()
            screen.distanceTo(Vector2F(x, y))
        }
        val index = hyperbolicPoints.indexOf(closestPoint)
        hyperbolicPoints[index] = point(x, y)
        val minX = hyperbolicPoints.minOf { it.toPoincareDisk().x }
        val maxX = hyperbolicPoints.maxOf { it.toPoincareDisk().x }
        val minY = hyperbolicPoints.minOf { it.toPoincareDisk().y }
        val maxY = hyperbolicPoints.maxOf { it.toPoincareDisk().y }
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
                n0.crossM(hyperbolicPoints[0], hyperbolicPoints[1])
                n1.crossM(hyperbolicPoints[1], hyperbolicPoints[2])
                n2.crossM(hyperbolicPoints[2], hyperbolicPoints[0])
            }
        }
    }
}

@JvmInline
value class CameraUniforms(override val segment: MemorySegment) : SegmentWrapper {
    val viewport get() = Vec2fStruct(segment.slice(0, 8))
    companion object: Struct<CameraUniforms> {
        override val members = listOf(Vec2fStruct)
        override val byteSize = 8uL

    }
}

//fun Struct.toVertexFormats(): List<GPUVertexFormat> {
//    return when (this) {
//        Vec2fStruct -> listOf(GPUVertexFormat.Float32x2)
//        Vec3fStruct -> listOf(GPUVertexFormat.Float32x3)
//        else -> members.flatMap { it.toVertexFormats() }
//    }
//}

//fun StructLayout.toVertexBufferLayout() {
//    toVertexFormats().mapIndexed { index, format ->
//        VertexAttribute(index, offset)
//    }
//}

//class SegmentBuilder<T : SegmentWrapper>() {
//    inline fun add(block: T.() -> Unit) {
//
//    }
//}

inline operator fun <T : SegmentWrapper> T.invoke(block: T.() -> Unit) {
    apply { block(this) }
}

@JvmInline
value class TrianglePlanes(override val segment: MemorySegment) : SegmentWrapper {
    val n0 get() = Vec3fStruct(segment.slice(0, 12))
    val n1 get() = Vec3fStruct(segment.slice(16, 12))
    val n2 get() = Vec3fStruct(segment.slice(32, 12))

    companion object : Struct<TrianglePlanes> {
        override val byteSize = 48uL
        override val members = listOf(
            Vec3fStruct,
            Vec3fStruct,
            Vec3fStruct,
        )
    }
}

/**
 * Hyperbolic point modelled on hyperboloid, position satisfies satisfying x^2 + y^2 - t^2 = -1
 */
data class HyperbolicPoint(val x: Float, val y: Float) {
    val t: Float = sqrt(x * x + y * y + 1f)

    fun distanceTo(other: HyperbolicPoint) {

    }
}