package me.dvyy.slang.codegen

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BOOLEAN
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.invoke.MethodHandle
import java.nio.file.Path

/**
 * FFM bindings for the parts of libslang's flat C API (`slang.h`/`slang-deprecated.h`) used for reflection.
 *
 * Slang objects are passed around as raw [MemorySegment] pointers, see [SlangReflectionParser] for how they're used.
 * C enums (`SlangDeclKind`, `SlangTypeKind`, ...) are all 32 bit and returned as [Int].
 */
class SlangNative(libraryPath: Path) {
    private val linker = Linker.nativeLinker()
    private val lookup = SymbolLookup.libraryLookup(libraryPath, Arena.global())

    private fun fn(name: String, result: MemoryLayout?, vararg args: MemoryLayout): MethodHandle {
        val descriptor = if (result == null) FunctionDescriptor.ofVoid(*args) else FunctionDescriptor.of(result, *args)
        return linker.downcallHandle(lookup.findOrThrow(name), descriptor)
    }

    // == Session & compile request ==
    private val createGlobalSession = fn("slang_createGlobalSession", JAVA_INT, JAVA_LONG, ADDRESS)
    private val getBuildTagString = fn("spGetBuildTagString", ADDRESS)
    private val createCompileRequest = fn("spCreateCompileRequest", ADDRESS, ADDRESS)
    private val destroyCompileRequest = fn("spDestroyCompileRequest", null, ADDRESS)
    private val setCompileFlags = fn("spSetCompileFlags", null, ADDRESS, JAVA_INT)
    private val addCodeGenTarget = fn("spAddCodeGenTarget", JAVA_INT, ADDRESS, JAVA_INT)
    private val setTargetForceScalarLayout = fn("spSetTargetForceGLSLScalarBufferLayout", null, ADDRESS, JAVA_INT, JAVA_BOOLEAN)
    private val addSearchPath = fn("spAddSearchPath", null, ADDRESS, ADDRESS)
    private val addTranslationUnit = fn("spAddTranslationUnit", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS)
    private val addTranslationUnitSourceFile = fn("spAddTranslationUnitSourceFile", null, ADDRESS, JAVA_INT, ADDRESS)
    private val compile = fn("spCompile", JAVA_INT, ADDRESS)
    private val getDiagnosticOutput = fn("spGetDiagnosticOutput", ADDRESS, ADDRESS)
    private val getReflection = fn("spGetReflection", ADDRESS, ADDRESS)
    private val getModule = fn("spCompileRequest_getModule", JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS)

    // == Declarations ==
    private val declGetKind = fn("spReflectionDecl_getKind", JAVA_INT, ADDRESS)
    private val declGetName = fn("spReflectionDecl_getName", ADDRESS, ADDRESS)
    private val declGetChildrenCount = fn("spReflectionDecl_getChildrenCount", JAVA_INT, ADDRESS)
    private val declGetChild = fn("spReflectionDecl_getChild", ADDRESS, ADDRESS, JAVA_INT)
    private val getTypeFromDecl = fn("spReflection_getTypeFromDecl", ADDRESS, ADDRESS)

    // == Types ==
    private val findTypeByName = fn("spReflection_FindTypeByName", ADDRESS, ADDRESS, ADDRESS)
    private val getTypeLayout = fn("spReflection_GetTypeLayout", ADDRESS, ADDRESS, ADDRESS, JAVA_INT)
    private val typeGetKind = fn("spReflectionType_GetKind", JAVA_INT, ADDRESS)
    private val typeGetName = fn("spReflectionType_GetName", ADDRESS, ADDRESS)
    private val typeGetScalarType = fn("spReflectionType_GetScalarType", JAVA_INT, ADDRESS)
    private val typeGetFieldCount = fn("spReflectionType_GetFieldCount", JAVA_INT, ADDRESS)
    private val typeGetFieldByIndex = fn("spReflectionType_GetFieldByIndex", ADDRESS, ADDRESS, JAVA_INT)
    private val typeGetUserAttributeCount = fn("spReflectionType_GetUserAttributeCount", JAVA_INT, ADDRESS)
    private val typeGetUserAttribute = fn("spReflectionType_GetUserAttribute", ADDRESS, ADDRESS, JAVA_INT)
    private val typeGetElementCount = fn("spReflectionType_GetElementCount", JAVA_LONG, ADDRESS)
    private val typeGetElementType = fn("spReflectionType_GetElementType", ADDRESS, ADDRESS)
    private val typeGetRowCount = fn("spReflectionType_GetRowCount", JAVA_INT, ADDRESS)
    private val typeGetColumnCount = fn("spReflectionType_GetColumnCount", JAVA_INT, ADDRESS)

    // == Variables & attributes ==
    private val variableGetName = fn("spReflectionVariable_GetName", ADDRESS, ADDRESS)
    private val variableGetType = fn("spReflectionVariable_GetType", ADDRESS, ADDRESS)
    private val variableGetUserAttributeCount = fn("spReflectionVariable_GetUserAttributeCount", JAVA_INT, ADDRESS)
    private val variableGetUserAttribute = fn("spReflectionVariable_GetUserAttribute", ADDRESS, ADDRESS, JAVA_INT)
    private val variableGetDefaultValueInt = fn("spReflectionVariable_GetDefaultValueInt", JAVA_INT, ADDRESS, ADDRESS)
    private val attributeGetName = fn("spReflectionUserAttribute_GetName", ADDRESS, ADDRESS)
    private val attributeGetArgumentCount = fn("spReflectionUserAttribute_GetArgumentCount", JAVA_INT, ADDRESS)
    private val attributeGetArgumentValueString = fn("spReflectionUserAttribute_GetArgumentValueString", ADDRESS, ADDRESS, JAVA_INT, ADDRESS)

    // == Layouts ==
    private val typeLayoutGetSize = fn("spReflectionTypeLayout_GetSize", JAVA_LONG, ADDRESS, JAVA_INT)
    private val typeLayoutGetAlignment = fn("spReflectionTypeLayout_getAlignment", JAVA_INT, ADDRESS, JAVA_INT)
    private val typeLayoutGetStride = fn("spReflectionTypeLayout_GetStride", JAVA_LONG, ADDRESS, JAVA_INT)
    private val typeLayoutGetFieldCount = fn("spReflectionTypeLayout_GetFieldCount", JAVA_INT, ADDRESS)
    private val typeLayoutGetFieldByIndex = fn("spReflectionTypeLayout_GetFieldByIndex", ADDRESS, ADDRESS, JAVA_INT)
    private val typeLayoutGetElementTypeLayout = fn("spReflectionTypeLayout_GetElementTypeLayout", ADDRESS, ADDRESS)
    private val typeLayoutGetElementStride = fn("spReflectionTypeLayout_GetElementStride", JAVA_LONG, ADDRESS, JAVA_INT)
    private val variableLayoutGetVariable = fn("spReflectionVariableLayout_GetVariable", ADDRESS, ADDRESS)
    private val variableLayoutGetTypeLayout = fn("spReflectionVariableLayout_GetTypeLayout", ADDRESS, ADDRESS)
    private val variableLayoutGetOffset = fn("spReflectionVariableLayout_GetOffset", JAVA_LONG, ADDRESS, JAVA_INT)

    val buildTag: String get() = (getBuildTagString.invoke() as MemorySegment).string()!!

    fun createGlobalSession(): MemorySegment = Arena.ofConfined().use { arena ->
        val out = arena.allocate(ADDRESS)
        check((createGlobalSession.invoke(SLANG_API_VERSION, out) as Int) >= 0) { "Failed to create slang global session" }
        out.get(ADDRESS, 0)
    }

    /**
     * Compiles a single module with no codegen, returning the request (owns all reflection pointers derived from it).
     *
     * @param forceScalarLayout Use scalar layout rules, which match `ByteAddressBuffer.Load<T>` (only respected by the SPIR-V target).
     */
    fun compileModule(
        session: MemorySegment,
        file: Path,
        moduleName: String,
        searchPaths: List<Path>,
        target: Int,
        forceScalarLayout: Boolean,
    ): MemorySegment = Arena.ofConfined().use { arena ->
        val request = createCompileRequest.invoke(session) as MemorySegment
        setCompileFlags.invoke(request, SLANG_COMPILE_FLAG_NO_CODEGEN)
        val targetIndex = addCodeGenTarget.invoke(request, target) as Int
        setTargetForceScalarLayout.invoke(request, targetIndex, forceScalarLayout)
        searchPaths.forEach { addSearchPath.invoke(request, arena.allocateFrom(it.toString())) }
        val unit = addTranslationUnit.invoke(request, SLANG_SOURCE_LANGUAGE_SLANG, arena.allocateFrom(moduleName)) as Int
        addTranslationUnitSourceFile.invoke(request, unit, arena.allocateFrom(file.toString()))
        if ((compile.invoke(request) as Int) < 0) {
            val diagnostics = (getDiagnosticOutput.invoke(request) as MemorySegment).string()
            destroyCompileRequest.invoke(request)
            throw SlangCompileException("Failed to compile $file:\n$diagnostics")
        }
        request
    }

    fun destroyCompileRequest(request: MemorySegment) {
        destroyCompileRequest.invoke(request)
    }

    fun reflection(request: MemorySegment) = getReflection.invoke(request) as MemorySegment

    /** Gets the module declaration of the first translation unit in [request]. */
    fun moduleDecl(request: MemorySegment, moduleName: String): MemorySegment = Arena.ofConfined().use { arena ->
        val out = arena.allocate(ADDRESS)
        check((getModule.invoke(request, 0L, out) as Int) >= 0) { "Failed to get module $moduleName" }
        val module = out.get(ADDRESS, 0)
        // Only reachable through the COM interface, IModule::getModuleReflection.
        // Slang's COM interfaces are append-only, check getName as well to catch a changed vtable before trusting the result.
        val name = callComMethod(module, IMODULE_GET_NAME).string()
        check(name == moduleName) { "IModule vtable layout mismatch (getName returned $name), check slot indices against slang.h" }
        callComMethod(module, IMODULE_GET_MODULE_REFLECTION)
    }

    private fun callComMethod(obj: MemorySegment, slot: Int): MemorySegment {
        val vtable = obj.reinterpret(ADDRESS.byteSize()).get(ADDRESS, 0).reinterpret(ADDRESS.byteSize() * (slot + 1))
        val method = linker.downcallHandle(vtable.getAtIndex(ADDRESS, slot.toLong()), FunctionDescriptor.of(ADDRESS, ADDRESS))
        return method.invoke(obj) as MemorySegment
    }

    fun declKind(decl: MemorySegment) = declGetKind.invoke(decl) as Int
    fun declName(decl: MemorySegment) = (declGetName.invoke(decl) as MemorySegment).string()
    fun declChildren(decl: MemorySegment): List<MemorySegment> =
        List(declGetChildrenCount.invoke(decl) as Int) { declGetChild.invoke(decl, it) as MemorySegment }

    fun typeFromDecl(decl: MemorySegment) = getTypeFromDecl.invoke(decl) as MemorySegment

    fun findTypeByName(reflection: MemorySegment, name: String): MemorySegment? = Arena.ofConfined().use { arena ->
        (findTypeByName.invoke(reflection, arena.allocateFrom(name)) as MemorySegment).orNull()
    }

    fun typeLayout(reflection: MemorySegment, type: MemorySegment, rules: Int) =
        getTypeLayout.invoke(reflection, type, rules) as MemorySegment

    fun typeKind(type: MemorySegment) = typeGetKind.invoke(type) as Int
    fun typeName(type: MemorySegment) = (typeGetName.invoke(type) as MemorySegment).string()
    fun scalarType(type: MemorySegment) = typeGetScalarType.invoke(type) as Int
    fun typeFields(type: MemorySegment): List<MemorySegment> =
        List(typeGetFieldCount.invoke(type) as Int) { typeGetFieldByIndex.invoke(type, it) as MemorySegment }

    fun typeAttributes(type: MemorySegment): List<MemorySegment> =
        List(typeGetUserAttributeCount.invoke(type) as Int) { typeGetUserAttribute.invoke(type, it) as MemorySegment }

    fun elementCount(type: MemorySegment) = typeGetElementCount.invoke(type) as Long
    fun elementType(type: MemorySegment) = typeGetElementType.invoke(type) as MemorySegment
    fun rowCount(type: MemorySegment) = typeGetRowCount.invoke(type) as Int
    fun columnCount(type: MemorySegment) = typeGetColumnCount.invoke(type) as Int

    fun variableName(variable: MemorySegment) = (variableGetName.invoke(variable) as MemorySegment).string()
    fun variableType(variable: MemorySegment) = variableGetType.invoke(variable) as MemorySegment
    fun variableAttributes(variable: MemorySegment): List<MemorySegment> =
        List(variableGetUserAttributeCount.invoke(variable) as Int) { variableGetUserAttribute.invoke(variable, it) as MemorySegment }

    fun variableDefaultInt(variable: MemorySegment): Long? = Arena.ofConfined().use { arena ->
        val out = arena.allocate(JAVA_LONG)
        if ((variableGetDefaultValueInt.invoke(variable, out) as Int) < 0) null else out.get(JAVA_LONG, 0)
    }

    fun attributeName(attribute: MemorySegment) = (attributeGetName.invoke(attribute) as MemorySegment).string()!!
    fun attributeStringArguments(attribute: MemorySegment): List<String?> = Arena.ofConfined().use { arena ->
        val size = arena.allocate(JAVA_LONG)
        List(attributeGetArgumentCount.invoke(attribute) as Int) { index ->
            val value = (attributeGetArgumentValueString.invoke(attribute, index, size) as MemorySegment).orNull()
            value?.reinterpret(size.get(JAVA_LONG, 0))?.toArray(JAVA_BYTE)?.decodeToString()
        }
    }

    fun layoutSize(typeLayout: MemorySegment) = (typeLayoutGetSize.invoke(typeLayout, SLANG_PARAMETER_CATEGORY_UNIFORM) as Long).toInt()
    fun layoutAlignment(typeLayout: MemorySegment) = typeLayoutGetAlignment.invoke(typeLayout, SLANG_PARAMETER_CATEGORY_UNIFORM) as Int
    fun layoutStride(typeLayout: MemorySegment) = (typeLayoutGetStride.invoke(typeLayout, SLANG_PARAMETER_CATEGORY_UNIFORM) as Long).toInt()
    fun layoutFields(typeLayout: MemorySegment): List<MemorySegment> =
        List(typeLayoutGetFieldCount.invoke(typeLayout) as Int) { typeLayoutGetFieldByIndex.invoke(typeLayout, it) as MemorySegment }

    fun layoutElement(typeLayout: MemorySegment) = typeLayoutGetElementTypeLayout.invoke(typeLayout) as MemorySegment
    fun layoutElementStride(typeLayout: MemorySegment) =
        (typeLayoutGetElementStride.invoke(typeLayout, SLANG_PARAMETER_CATEGORY_UNIFORM) as Long).toInt()

    fun fieldVariable(variableLayout: MemorySegment) = variableLayoutGetVariable.invoke(variableLayout) as MemorySegment
    fun fieldTypeLayout(variableLayout: MemorySegment) = variableLayoutGetTypeLayout.invoke(variableLayout) as MemorySegment
    fun fieldOffset(variableLayout: MemorySegment) =
        (variableLayoutGetOffset.invoke(variableLayout, SLANG_PARAMETER_CATEGORY_UNIFORM) as Long).toInt()

    companion object {
        const val SLANG_API_VERSION = 0L
        const val SLANG_COMPILE_FLAG_NO_CODEGEN = 1 shl 4
        const val SLANG_SOURCE_LANGUAGE_SLANG = 1
        const val SLANG_PARAMETER_CATEGORY_UNIFORM = 8

        const val SLANG_SPIRV = 6
        const val SLANG_WGSL = 28

        const val SLANG_LAYOUT_RULES_DEFAULT_STRUCTURED_BUFFER = 2
        const val SLANG_LAYOUT_RULES_DEFAULT_CONSTANT_BUFFER = 3

        const val SLANG_DECL_KIND_STRUCT = 1
        const val SLANG_DECL_KIND_ENUM = 7

        const val SLANG_TYPE_KIND_STRUCT = 1
        const val SLANG_TYPE_KIND_ARRAY = 2
        const val SLANG_TYPE_KIND_MATRIX = 3
        const val SLANG_TYPE_KIND_VECTOR = 4
        const val SLANG_TYPE_KIND_SCALAR = 5
        const val SLANG_TYPE_KIND_ENUM = 20

        const val SLANG_SCALAR_TYPE_INT32 = 3
        const val SLANG_SCALAR_TYPE_UINT32 = 4
        const val SLANG_SCALAR_TYPE_FLOAT32 = 8

        // Vtable slots: 3 ISlangUnknown + 14 IComponentType methods, then IModule's own in declaration order.
        private const val IMODULE_GET_NAME = 22
        private const val IMODULE_GET_MODULE_REFLECTION = 28

        private fun MemorySegment.orNull() = takeIf { it.address() != 0L }
        private fun MemorySegment.string(): String? = orNull()?.reinterpret(Long.MAX_VALUE)?.getString(0)
    }
}

class SlangCompileException(message: String) : Exception(message)
