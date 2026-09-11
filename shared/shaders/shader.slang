struct Uniforms
{
    float4x4 modelViewProjectionMatrix;
};

[vk::binding(0, 0)]
ConstantBuffer<Uniforms> uniforms : register(b0, space0);

struct VertexInput
{
    [vk::location(0)] float4 position : POSITION;
    [vk::location(1)] float2 uv : TEXCOORD0;
};

struct VertexOutput
{
    float4 position : SV_Position;
    [vk::location(0)] float2 fragUV : TEXCOORD0;
    [vk::location(1)] float4 fragPosition : TEXCOORD1;
};

[shader("vertex")]
VertexOutput vertexMain(VertexInput input)
{
    VertexOutput output;
    output.position = mul(uniforms.modelViewProjectionMatrix, input.position);
    output.fragUV = input.uv;
    output.fragPosition = 0.5 * (input.position + float4(1.0, 1.0, 1.0, 1.0));
    return output;
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target
{
    return input.fragPosition;
}
