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
  // float3 n0; // crossM(A, B)
  // float3 n1; // crossM(B, C)
  // float3 n2; // crossM(C, A)
};

struct TrianglePlanes {
    float3 n0;
    float3 n1;
    float3 n2;
};

[vk::binding(0, 0)]
ConstantBuffer<Uniforms> uniforms : register(b0, space0);
[vk::binding(1, 0)]
StructuredBuffer<TrianglePlanes> planesBuffer;

struct VertexInput {
  // [vk::location(0)]
  HyperbolicPoint position : POSITION;
  // [vk::location(1)]
  float2 uv : TEXCOORD0;
  uint planesIndex : PLANES;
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
  output.position = float4(input.position.toPoincareDisk(),
                           uniforms.modelViewProjectionMatrix[0][0] * 0.0, 1.0);
  // var planes = planesBuffer[input.planesIndex];
  output.fragUV = input.uv;
  output.fragPosition = input.position.toPoincareDisk();
  output.n0 = crossM(float3(0, 1, sqrt(2)), float3(1, 0, sqrt(2))); // planes.n0;
  output.n1 =  crossM(float3(1, 0, sqrt(2)), float3(-100, -100, sqrt(20000 + 1))); // planes.n2;
  output.n2 =  crossM(float3(-100, -100, sqrt(20000 + 1)), float3(0, 1, sqrt(2))); // planes.n1;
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
  float d0 = -dotM(p.position, input.n0);
  float d1 = -dotM(p.position, input.n1);
  float d2 = -dotM(p.position, input.n2);
  float minDist = min(min(d0, d1), d2);
  float gradient = fwidth(minDist);
  float alpha = saturate((minDist / gradient) + 0.5);
  // (d0 >= 0 && d1 >= 0 && d2 >= 0) || (d0 <= 0 && d1 <= 0 && d2 <= 0);
  if (alpha <= 0.0) {
    discard;
  }
  // discard when outside the hyperbolic triangle;

  return float4(input.fragUV, 0, alpha);
}
