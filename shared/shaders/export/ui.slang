struct UiQuad {
  float4 rect;
  float4 color;
  float4 atlasBounds;
}

struct VertexInput {
  float2 position : POSITION;
};

struct Uniforms {
  float2 viewport;
}
[vk::binding(0, 0)]
ConstantBuffer<Uniforms> uniforms : register(b0, space0);
[vk::binding(1, 0)]
StructuredBuffer<UiQuad> quads;
[vk::binding(2, 0)]
Texture2D<float4> texture;
[vk::binding(3, 0)]
SamplerState sampler;


struct VertexOutput {
  float4 position : SV_Position;
  float4 color: COLOR;
  float2 fragUV : TEXCOORD0;
  // float2 fragPosition : TEXCOORD1;
};

float4 screen_to_ndc(float2 pixel_pos, float2 resolution) {
    float2 uv = pixel_pos / resolution;
    return float4(uv.x * 2.0 - 1.0, 1.0 - uv.y * 2.0, 0.0, 1.0);
}

float median(float3 rgb) {
    return max(min(rgb.r, rgb.g), min(max(rgb.r, rgb.g), rgb.b));
}


// vertices are arranged [TL TR BL BR]
[shader("vertex")]
VertexOutput vertexMain(uint instanceId: SV_InstanceID, uint vertexId: SV_VertexID) {
  VertexOutput output;
  UiQuad quad = quads[instanceId];
  uint idx = vertexId % 6;
  // Remaps indices [0, 1, 2, 3, 4, 5] -> [0, 1, 2, 2, 1, 3]
  uint corner_idx = (idx < 3) ? idx : (6 - idx);
  float2 uv = float2(float(corner_idx & 1), float((corner_idx >> 1) & 1));

  // float width = quad.rect.z;
  // float height = quad.rect.w;
  // float xOffset = quad.rect.x - 1 + width / 2;
  // float yOffset = -quad.rect.y - 1 + height / 2;
  float2 pixelPos = quad.rect.xy + (uv * quad.rect.zw);

  output.position = screen_to_ndc(pixelPos, uniforms.viewport);
  output.color = quad.color;
  output.fragUV = quad.atlasBounds.xy + uv * quad.atlasBounds.zw;
  // output.position = float4(width * (2 * uv.x - 1) + xOffset, height * (1 - 2 * uv.y) + yOffset, 0, 1);
  return output;
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
  // msdf sampling
  float4 msdf = texture.Sample(sampler, input.fragUV);
  float sd = median(msdf.rgb);
  float screenPxDistance = 8 * (sd - 0.5); //TODO the 8 is hardcoded right now, switch to uniform defined in MSDF json file
  float opacity = clamp(screenPxDistance + 0.5, 0, 1);
  float4 bgColor = float4(input.color.rgb,0);
  float4 fgColor = input.color;
  return lerp(bgColor, fgColor, opacity);
}
