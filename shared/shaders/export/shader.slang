import "../hyperbolic";

struct Uniforms {
  float4x4 modelViewProjectionMatrix;
  // float3 n0; // crossM(A, B)
  // float3 n1; // crossM(B, C)
  // float3 n2; // crossM(C, A)
};

struct TrianglePlanes {
  HyperbolicPoint n0;
  HyperbolicPoint n1;
  HyperbolicPoint n2;
};

[vk::binding(0, 0)]
ConstantBuffer<Uniforms> uniforms : register(b0, space0);
[vk::binding(1, 0)]
StructuredBuffer<TrianglePlanes> planesBuffer;

struct VertexInput {
  // HyperbolicPoint position : POSITION;
  float2 position : POSITION;
  float2 uv : TEXCOORD0;
  int planesIndex : PLANES;
};

struct VertexOutput {
  float4 position : SV_Position;
  // [vk::location(0)]
  float2 fragUV : TEXCOORD0;
  // [vk::location(1)]
  float2 fragPosition : TEXCOORD1;
  nointerpolation float3 n0 : NORMAL0;
  nointerpolation float3 n1 : NORMAL1;
  nointerpolation float3 n2 : NORMAL2;
};

[shader("vertex")]
VertexOutput vertexMain(VertexInput input) {
  VertexOutput output;
  output.position = float4(input.position,
                           uniforms.modelViewProjectionMatrix[0][0] * 0.0, 1.0);
  output.fragUV = input.uv;
  output.fragPosition = input.position;//.toPoincareDisk();
  var planes = planesBuffer[input.planesIndex];
  output.n0 = planes.n0.position;
  output.n1 = planes.n1.position;
  output.n2 = planes.n2.position;
  return output;
}
// Minkowski inner product
float dotM(float3 a, float3 b) { return a.x * b.x + a.y * b.y - a.z * b.z; }

// Minkowski cross product (normal to the plane through origin, a, and b)
float3 crossM(float3 a, float3 b) {
  return float3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z,
                -(a.x * b.y - a.y * b.x));
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
  HyperbolicPoint p = fromPoincare(input.fragPosition);

  // Test the fragment against the three planes
  float d0 = p.dotM(input.n0);
  float d1 = p.dotM(input.n1);
  float d2 = p.dotM(input.n2);
  // float minDist = min(min(d0, d1), d2);
  // float gradient = fwidth(minDist);
  // float alpha = saturate((minDist / gradient) + 0.5);
  if(!((d0 >= 0 && d1 >= 0 && d2 >= 0) || (d0 <= 0 && d1 <= 0 && d2 <= 0))) {
  // if (alpha <= 0.0) {
    discard;
  }
  // discard when outside the hyperbolic triangle;

  return float4(input.fragUV, 0, 1);
}
