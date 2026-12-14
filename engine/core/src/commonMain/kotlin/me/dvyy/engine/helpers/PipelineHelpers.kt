package me.dvyy.engine.helpers

import asMemorySegment
import io.ygdrasil.webgpu.*
import me.dvyy.engine.core.resources.Resource
import me.dvyy.engine.core.resources.asResource
import me.dvyy.engine.core.resources.resource
import me.dvyy.engine.core.resources.unaryPlus
import me.dvyy.memorysegment.SegmentWrapper
import me.dvyy.memorysegment.byteSize
import me.dvyy.memorysegment.copyTo

fun binds(vararg buffers: GPUBuffer) = buffers.mapIndexed { index, buffer -> BindGroupEntry(index.toUInt(), BufferBinding(buffer)) }

fun GPUDevice.createAndWriteBuffer(
    label: String, usage: GPUBufferUsageFlags, copyFrom: SegmentWrapper,
): Resource<GPUBuffer> {
    val buffer = createBuffer(BufferDescriptor(size = copyFrom.segment.byteSize, label = label, usage = usage, mappedAtCreation = true))
    copyFrom.segment.copyTo(buffer.getMappedRange().asMemorySegment())
    buffer.unmap()
    return buffer.asResource()
}

inline fun GPUDevice.encodeCommand(crossinline block: GPUCommandEncoder.() -> Unit): Resource<GPUCommandBuffer> = resource {
    val encoder = +createCommandEncoder()
    block(encoder)
    +encoder.finish()
}

inline fun GPUCommandEncoder.renderPass(
    descriptor: GPURenderPassDescriptor,
    crossinline block: GPURenderPassEncoder.() -> Unit,
) = beginRenderPass(descriptor) {
    block()
    end()
}