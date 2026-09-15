import io.ygdrasil.webgpu.AutoClosableContext
import io.ygdrasil.webgpu.BindGroupEntry
import io.ygdrasil.webgpu.BufferBinding
import io.ygdrasil.webgpu.BufferDescriptor
import io.ygdrasil.webgpu.GPUBuffer
import io.ygdrasil.webgpu.GPUBufferUsageFlags
import io.ygdrasil.webgpu.GPUCommandBuffer
import io.ygdrasil.webgpu.GPUCommandEncoder
import io.ygdrasil.webgpu.GPUDevice
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.byteSize
import me.dvyy.memorysegment.copyTo

fun binds(vararg buffers: GPUBuffer) = buffers.mapIndexed { index, buffer -> BindGroupEntry(index.toUInt(), BufferBinding(buffer)) }

fun GPUDevice.createAndWriteBuffer(usage: GPUBufferUsageFlags, copyFrom: SegmentWrapper): GPUBuffer {
    val buffer = createBuffer(BufferDescriptor(size = copyFrom.segment.byteSize, usage = usage, mappedAtCreation = true))
    copyFrom.segment.copyTo(buffer.getMappedRange().asMemorySegment())
    buffer.unmap()
    return buffer
}

context(binding: AutoClosableContext)
fun GPUDevice.encodeCommand(block: GPUCommandEncoder.() -> Unit): GPUCommandBuffer = with(binding) {
    val encoder = createCommandEncoder().bind()
    block(encoder)
    return encoder.finish().bind()
}