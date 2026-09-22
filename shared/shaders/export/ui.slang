import "../uniforms";

struct UiQuad {
  float4 rect;
  float4 color;
  float4 atlasBounds;
}

struct Material {
  StructuredBuffer<UiQuad> quads;
  Texture2D<float4> texture;
  SamplerState sampler;
}

ParameterBlock<Camera> camera;
ParameterBlock<Material> material;

struct VertexOutput {
  float4 position : SV_Position;
  float4 color;
  float2 fragUV;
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
  UiQuad quad = material.quads[instanceId];
  uint idx = vertexId % 6;
  // Remaps indices [0, 1, 2, 3, 4, 5] -> [0, 1, 2, 2, 1, 3]
  uint corner_idx = (idx < 3) ? idx : (6 - idx);
  float2 uv = float2(float(corner_idx & 1), float((corner_idx >> 1) & 1));
  float2 pixelPos = quad.rect.xy + (uv * quad.rect.zw);

  output.position = screen_to_ndc(pixelPos, camera.viewport);
  output.color = quad.color;
  output.fragUV = quad.atlasBounds.xy + uv * quad.atlasBounds.zw;
  // output.position = float4(width * (2 * uv.x - 1) + xOffset, height * (1 - 2 * uv.y) + yOffset, 0, 1);
  return output;
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
  // msdf sampling
  if(input.fragUV.equals(float2(0,0))) {
    return input.color;
  }
  float4 msdf = material.texture.Sample(material.sampler, input.fragUV);
  float sd = median(msdf.rgb);
  float screenPxDistance = 8 * (sd - 0.5); //TODO the 8 is hardcoded right now, switch to uniform defined in MSDF json file
  float opacity = clamp(screenPxDistance + 0.5, 0, 1);
  float4 bgColor = float4(input.color.rgb,0);
  float4 fgColor = input.color;
  return lerp(bgColor, fgColor, opacity);
}
