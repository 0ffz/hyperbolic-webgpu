package me.dvyy.slang.codegen.specs

data class KotlinTypeSpec(
    val qualifiedName: String,
    val simpleName: String,
) {
    companion object {
        const val STRUCTS_PACKAGE = "me.dvyy.engine.structs"
        const val MEMORY_SEGMENT_PACKAGE = "me.dvyy.memorysegment"

        fun engineStruct(name: String) = KotlinTypeSpec("$STRUCTS_PACKAGE.$name", name)
    }
}

/** How a slang field type is exposed on a generated `Ref<T>`. */
sealed class SlangTypeSpec(val type: KotlinTypeSpec) {
    /**
     * Read and written through the `MemorySegment.get[accessor]`/`set[accessor]` functions, wrapped to convert to [type].
     */
    class Value(
        type: KotlinTypeSpec,
        val accessor: String,
        val wrapGet: (String) -> String = { it },
        val wrapSet: (String) -> String = { it },
    ) : SlangTypeSpec(type)

    /** Exposed as a `Ref<[type]>` at the field's offset. */
    class Reference(type: KotlinTypeSpec) : SlangTypeSpec(type)

    /** Exposed as a function from index to `Ref` of the [element] type. */
    class Array(val element: Reference, val count: Int, val stride: Int) : SlangTypeSpec(element.type)

    companion object {
        val Float = Value(KotlinTypeSpec("kotlin.Float", "Float"), accessor = "Float")
        val Int = Value(KotlinTypeSpec("kotlin.Int", "Int"), accessor = "Int")

        fun enum(type: KotlinTypeSpec) = Value(type, accessor = "Int", wrapGet = { "${type.simpleName}.of($it)" }, wrapSet = { "$it.id" })
    }
}
