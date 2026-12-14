package me.dvyy.engine.core

import io.ygdrasil.webgpu.*
import me.dvyy.engine.buffers.ByteAddressBuffer
import me.dvyy.engine.buffers.StorageBuffer
import me.dvyy.engine.buffers.UniformBuffer
import me.dvyy.engine.core.resources.Handle
import me.dvyy.engine.core.resources.SamplerHandle
import me.dvyy.engine.core.resources.ShaderDefinition
import me.dvyy.engine.core.resources.TextureHandle
import me.dvyy.engine.structs.Struct

abstract class MaterialDefinition(
    val vertexShader: ShaderDefinition,
    val fragmentShader: ShaderDefinition,
    val depthWrite: Boolean = true,
    val depthCompare: GPUCompareFunction = GPUCompareFunction.Less,
    val primitive: PrimitiveState = PrimitiveState(),
    val blend: BlendState = BlendState(
        color = BlendComponent(
            GPUBlendOperation.Add,
            GPUBlendFactor.SrcAlpha,
            GPUBlendFactor.OneMinusSrcAlpha
        ),
        alpha = BlendComponent(
            GPUBlendOperation.Add,
            GPUBlendFactor.One,
            GPUBlendFactor.OneMinusSrcAlpha
        ),
    ),
) {
    fun <R, T : Struct<R>> uniform(bind: Int, group: Int, struct: T): Bind.Uniform<R> {
        return Bind.Uniform(group, bind)
    }

    fun <R, T : Struct<R>> storage(bind: Int, group: Int, struct: T): Bind.Storage<R> {
        return Bind.Storage(group, bind)
    }

    fun byteAddress(bind: Int, group: Int): Bind.Storage<ByteAddressBuffer> {
        return Bind.Storage(group, bind)
    }

    fun texture(bind: Int, group: Int): Bind.Texture {
        return Bind.Texture(group, bind)
    }

    fun sampler(bind: Int, group: Int): Bind.Sampler {
        return Bind.Sampler(group, bind)
    }
}

sealed interface Bind {
    val group: Int
    val binding: Int

    data class Uniform<T>(override val group: Int, override val binding: Int) : Bind
    data class Storage<T>(override val group: Int, override val binding: Int) : Bind
    data class Texture(override val group: Int, override val binding: Int) : Bind
    data class Sampler(override val group: Int, override val binding: Int) : Bind
}

class MaterialBindContext {
    val binds = mutableListOf<Pair<Bind, Handle>>()
}

context(binds: MaterialBindContext)
infix fun <T> Bind.Uniform<T>.set(buffer: UniformBuffer<T>) {
    binds.binds += this to buffer.bufferHandle
}

context(binds: MaterialBindContext)
infix fun <T> Bind.Storage<T>.set(buffer: StorageBuffer<T>) {
    binds.binds += this to buffer.bufferHandle
}

context(binds: MaterialBindContext)
infix fun Bind.Storage<ByteAddressBuffer>.set(buffer: ByteAddressBuffer) {
    binds.binds += this to buffer.bufferHandle
}

context(binds: MaterialBindContext)
infix fun Bind.Texture.set(texture: TextureHandle) {
    binds.binds += this to texture
}

context(binds: MaterialBindContext)
infix fun Bind.Sampler.set(sampler: SamplerHandle) {
    binds.binds += this to sampler
}


class MaterialInstance<T : MaterialDefinition>(val definition: T, val binds: List<Pair<Bind, Handle>>)

inline fun <T : MaterialDefinition> T.instance(block: context(MaterialBindContext) T.() -> Unit): MaterialInstance<T> {
    val context = MaterialBindContext()
    block(context, this)
    return MaterialInstance(this, context.binds.toList())
}

@RenderGraphDSL
class BindGroupBuilder