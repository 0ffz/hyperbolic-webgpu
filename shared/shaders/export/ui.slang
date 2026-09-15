struct UiQuad {
  float4 rect;
  float4 color;
}

struct VertexInput {
  float2 position : POSITION;
};

[vk::binding(0, 0)]
StructuredBuffer<UiQuad> quads;

struct VertexOutput {
  float4 position : SV_Position;
  float4 color: COLOR;
  // float2 fragUV : TEXCOORD0;
  // float2 fragPosition : TEXCOORD1;
};

// vertices are arranged [TL TR BL BR]
[shader("vertex")]
VertexOutput vertexMain(VertexInput input, uint instanceId: SV_InstanceID, uint vertexId: SV_VertexID) {
  VertexOutput output;
  UiQuad quad = quads[instanceId];
  float width = quad.rect.z;
  float height = quad.rect.w;
  float xOffset = quad.rect.x - 1 + width / 2;
  float yOffset = -quad.rect.y - 1 + height / 2;
  output.position = float4(width * (2 * input.position.x - 1) + xOffset, height * (1 - 2 * input.position.y) + yOffset, 0, 1);
  return output;
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
  return input.color;
}
