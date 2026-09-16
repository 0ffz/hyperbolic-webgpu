import io.ygdrasil.webgpu.GPUVertexFormat
import io.ygdrasil.webgpu.VertexAttribute
import io.ygdrasil.webgpu.VertexBufferLayout
import me.dvyy.memorysegment.MemorySegment
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.getInt
import me.dvyy.memorysegment.setInt
import me.dvyy.memorysegment.slice
import kotlin.jvm.JvmInline

@JvmInline
value class TriangleVertex(override val segment: MemorySegment) : SegmentWrapper {
    val position get() = Vec2fStruct(segment.slice(0, 8))
    val uv get() = Vec2fStruct(segment.slice(8, 8))
    var planesIndex
        get() = segment.getInt(16)
        set(value) = segment.setInt(16, value)

    companion object : StructLayout {
        override val byteSize = 20uL
        override val members: List<StructLayout> = listOf(
            Vec3fStruct,
            Vec2fStruct,
            StructLayout.FloatLayout,
        )
        val cubePositionOffset = 0uL
        val cubeUVOffset = 8uL
        val vertexBufferLayout = VertexBufferLayout(
            arrayStride = byteSize,
            attributes = listOf(
                //TODO convert struct layout automatically
                VertexAttribute(
                    shaderLocation = 0u,
                    offset = cubePositionOffset,
                    format = GPUVertexFormat.Float32x3
                ),
                VertexAttribute(
                    shaderLocation = 1u,
                    offset = cubeUVOffset,
                    format = GPUVertexFormat.Float32x2
                ),
                VertexAttribute(
                    shaderLocation = 2u,
                    offset = cubeUVOffset + 8uL,
                    format = GPUVertexFormat.Sint32
                )
            )
        )
    }
}