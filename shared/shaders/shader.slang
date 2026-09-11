struct HyperbolicPoint {
  // Position as X, Y, T, satisfying X^2 + Y^2 - T^2 = -1
  float3 position;

  float2 toPoincareDisk() { return position.xy / (position.z + 1.0); }
}

HyperbolicPoint fromPoincare(float2 uv) {
  var u = uv.x;
  var v = uv.y;
  var A = u * u + v * v;
  return HyperbolicPoint(
      float3(2 * u / (1 - A), 2 * v / (1 - A), (1 + A) / (1 - A)));
}

struct Uniforms {
  float4x4 modelViewProjectionMatrix;
};

[vk::binding(0, 0)]
ConstantBuffer<Uniforms> uniforms : register(b0, space0);

struct VertexInput {
  [vk::location(0)]
  HyperbolicPoint position : POSITION;
  [vk::location(1)]
  float2 uv : TEXCOORD0;
};

struct VertexOutput {
  float4 position : SV_Position;
  [vk::location(0)]
  float2 fragUV : TEXCOORD0;
  [vk::location(1)]
  float2 fragPosition : TEXCOORD1;
};

[shader("vertex")]
VertexOutput vertexMain(VertexInput input) {
  VertexOutput output;
  // output.position = mul(uniforms.modelViewProjectionMatrix, input.position);
  output.position = float4(input.position.toPoincareDisk(),
                           uniforms.modelViewProjectionMatrix[0][0] * 0.0, 1.0);
  output.fragUV = input.uv;
  output.fragPosition = input.position.toPoincareDisk();
  return output;
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
  HyperbolicPoint p = fromPoincare(input.fragPosition);
  if (p.position.z > 5.0)
    discard;
  return float4(p.position.z, 0.0, 0.0, 1.0) / 100.0;
}
