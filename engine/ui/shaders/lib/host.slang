/**
 * Generates a Kotlin `Struct` for this struct (see slang-codegen), laid out for how the shader accesses it:
 * - "storage": StructuredBuffer<T>
 * - "uniform": ConstantBuffer<T> / ParameterBlock<T>
 * - "packed": ByteAddressBuffer.Load<T>
 */
[__AttributeUsage(_AttributeTargets.Struct)]
struct HostStructAttribute {
    string layout;
};
