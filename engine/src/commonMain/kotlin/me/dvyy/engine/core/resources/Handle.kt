package me.dvyy.engine.core.resources

import kotlin.jvm.JvmInline

sealed interface Handle {
    val id: Long
}

@JvmInline
value class SamplerHandle(override val id: Long) : Handle

@JvmInline
value class BufferHandle(override val id: Long) : Handle

@JvmInline
value class TextureHandle(override val id: Long) : Handle