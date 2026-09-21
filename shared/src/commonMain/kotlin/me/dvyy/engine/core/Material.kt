package me.dvyy.engine.core

import io.ygdrasil.webgpu.*
import me.dvyy.engine.core.resources.BufferHandle
import me.dvyy.engine.core.resources.ShaderDefinition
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
    )
) {
    fun <T: Struct<*>> uniform(bind: Int, group: Int, struct: T) : Bind<T> {
        return Bind(group, bind)
    }
    fun <T: Struct<*>> storage(bind: Int, group: Int, struct: T) : Bind<T> {
        return Bind(group, bind)
    }
}
data class Bind<T>(val group: Int, val binding: Int)

class MaterialBindContext {
    val binds = mutableListOf<Pair<Bind<*>, BufferHandle>>()
}
context(binds: MaterialBindContext)
infix fun <T> Bind<T>.set(buffer: BufferHandle) {
    binds.binds += this to buffer
}
class MaterialInstance<T: MaterialDefinition>(val definition: T, val binds: List<Pair<Bind<*>, BufferHandle>>) {

}
inline fun <T: MaterialDefinition> T.instance(block: context(MaterialBindContext) T.() -> Unit): MaterialInstance<T> {
    val context = MaterialBindContext()
    block(context, this)
    return MaterialInstance(this, context.binds.toList())
}

@RenderGraphDSL
class BindGroupBuilder() {

}