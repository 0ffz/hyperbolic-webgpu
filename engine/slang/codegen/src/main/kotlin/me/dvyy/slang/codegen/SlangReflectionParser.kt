package me.dvyy.slang.codegen

import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_DECL_KIND_ENUM
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_DECL_KIND_STRUCT
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_LAYOUT_RULES_DEFAULT_CONSTANT_BUFFER
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_LAYOUT_RULES_DEFAULT_STRUCTURED_BUFFER
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_SPIRV
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_TYPE_KIND_ARRAY
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_TYPE_KIND_ENUM
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_TYPE_KIND_MATRIX
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_TYPE_KIND_SCALAR
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_TYPE_KIND_STRUCT
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_TYPE_KIND_VECTOR
import me.dvyy.slang.codegen.SlangNative.Companion.SLANG_WGSL
import java.lang.foreign.MemorySegment
import java.nio.file.Path
import kotlin.io.path.nameWithoutExtension

/**
 * Reads structs and enums declared in slang modules, along with each struct's layout under every [LayoutRules].
 *
 * Only declarations in the module itself are read, not ones it imports, so each type is reported by the module that defines it.
 */
class SlangReflectionParser(
    private val native: SlangNative,
    private val searchPaths: List<Path>,
) {
    private val session = native.createGlobalSession()

    fun parseModule(file: Path): ReflectedModule = with(native) {
        val moduleName = file.nameWithoutExtension
        // Uniform and storage layouts come from the WGSL target we actually ship.
        // Scalar layout is only respected by the SPIR-V target, but matches what WGSL emits for ByteAddressBuffer.Load<T>.
        val wgsl = compileModule(session, file, moduleName, searchPaths, SLANG_WGSL, forceScalarLayout = false)
        val scalar = compileModule(session, file, moduleName, searchPaths, SLANG_SPIRV, forceScalarLayout = true)
        try {
            val wgslReflection = reflection(wgsl)
            val scalarReflection = reflection(scalar)
            val decls = declChildren(moduleDecl(wgsl, moduleName))

            val structs = decls.filter { declKind(it) == SLANG_DECL_KIND_STRUCT }.map { decl ->
                val name = declName(decl)!!
                val type = typeFromDecl(decl)
                val scalarType = findTypeByName(scalarReflection, name)
                    ?: error("Struct $name missing from scalar layout reflection of $file")
                ReflectedStruct(
                    name = name,
                    attributes = typeAttributes(type).map { UserAttribute(attributeName(it), attributeStringArguments(it)) },
                    layouts = mapOf(
                        LayoutRules.Storage to structLayout(typeLayout(wgslReflection, type, SLANG_LAYOUT_RULES_DEFAULT_STRUCTURED_BUFFER)),
                        LayoutRules.Uniform to structLayout(typeLayout(wgslReflection, type, SLANG_LAYOUT_RULES_DEFAULT_CONSTANT_BUFFER)),
                        LayoutRules.Packed to structLayout(typeLayout(scalarReflection, scalarType, SLANG_LAYOUT_RULES_DEFAULT_STRUCTURED_BUFFER)),
                    ),
                )
            }

            val enums = decls.filter { declKind(it) == SLANG_DECL_KIND_ENUM }.map { decl ->
                // Enum cases aren't exposed as declarations, but show up as fields of the enum type with their value as the default.
                val cases = typeFields(typeFromDecl(decl)).map { case ->
                    val caseName = variableName(case)!!
                    ReflectedEnum.Case(caseName, variableDefaultInt(case) ?: error("No value for enum case $caseName"))
                }
                ReflectedEnum(declName(decl)!!, cases)
            }

            ReflectedModule(moduleName, structs, enums)
        } finally {
            destroyCompileRequest(wgsl)
            destroyCompileRequest(scalar)
        }
    }

    private fun structLayout(typeLayout: MemorySegment): StructLayout = with(native) {
        StructLayout(
            size = layoutSize(typeLayout),
            alignment = layoutAlignment(typeLayout),
            stride = layoutStride(typeLayout),
            fields = layoutFields(typeLayout).map { field ->
                val variable = fieldVariable(field)
                FieldLayout(
                    name = variableName(variable)!!,
                    offset = fieldOffset(field),
                    type = reflectType(variableType(variable), fieldTypeLayout(field)),
                )
            },
        )
    }

    private fun reflectType(type: MemorySegment, typeLayout: MemorySegment): ReflectedType = with(native) {
        val kind = typeKind(type)
        val name = typeName(type) ?: "<unnamed>"
        when (kind) {
            SLANG_TYPE_KIND_SCALAR -> ReflectedType.Scalar(name, scalarType(type))
            SLANG_TYPE_KIND_VECTOR -> ReflectedType.Vector(name, reflectType(elementType(type), typeLayout), elementCount(type).toInt())
            SLANG_TYPE_KIND_MATRIX -> ReflectedType.Matrix(name, reflectType(elementType(type), typeLayout), rowCount(type), columnCount(type))
            SLANG_TYPE_KIND_STRUCT -> ReflectedType.Struct(name)
            SLANG_TYPE_KIND_ENUM -> ReflectedType.Enum(name)
            SLANG_TYPE_KIND_ARRAY -> {
                val element = reflectType(elementType(type), layoutElement(typeLayout))
                val count = elementCount(type).toInt()
                ReflectedType.Array("${element.name}[$count]", element, count, layoutElementStride(typeLayout))
            }

            else -> ReflectedType.Unsupported(name, kind)
        }
    }
}
