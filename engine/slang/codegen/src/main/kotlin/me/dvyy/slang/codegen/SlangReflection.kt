package me.dvyy.slang.codegen

/** Raw reflection data read from a slang module, before deciding what to generate. */
data class ReflectedModule(
    val name: String,
    val structs: List<ReflectedStruct>,
    val enums: List<ReflectedEnum>,
)

data class ReflectedStruct(
    val name: String,
    val attributes: List<UserAttribute>,
    val layouts: Map<LayoutRules, StructLayout>,
)

data class StructLayout(
    val size: Int,
    val alignment: Int,
    val stride: Int,
    val fields: List<FieldLayout>,
)

data class FieldLayout(
    val name: String,
    val offset: Int,
    val type: ReflectedType,
)

data class ReflectedEnum(
    val name: String,
    val cases: List<Case>,
) {
    data class Case(val name: String, val value: Long)
}

data class UserAttribute(val name: String, val arguments: List<String?>)

sealed interface ReflectedType {
    /** Name as slang prints it, used for error messages. */
    val name: String

    data class Scalar(override val name: String, val scalarType: Int) : ReflectedType
    data class Vector(override val name: String, val element: ReflectedType, val count: Int) : ReflectedType
    data class Matrix(override val name: String, val element: ReflectedType, val rows: Int, val columns: Int) : ReflectedType
    data class Struct(override val name: String) : ReflectedType
    data class Enum(override val name: String) : ReflectedType
    data class Array(override val name: String, val element: ReflectedType, val count: Int, val stride: Int) : ReflectedType
    data class Unsupported(override val name: String, val kind: Int) : ReflectedType
}

/** How a struct is laid out in memory, depends on how the shader accesses it. */
enum class LayoutRules(val attributeName: String) {
    /** `StructuredBuffer<T>`, std430-like. */
    Storage("storage"),

    /** `ConstantBuffer<T>` and `ParameterBlock<T>`, uniform buffer rules. */
    Uniform("uniform"),

    /** `ByteAddressBuffer.Load<T>`, tightly packed scalar layout. */
    Packed("packed");

    companion object {
        fun fromAttribute(name: String?) = entries.firstOrNull { it.attributeName == name }
    }
}
