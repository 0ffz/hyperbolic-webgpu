import "../uniforms";

struct UiQuad {
    float4 rect;
    float4 color;
    float4 atlasBounds;
    float cornerRadius;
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
    float2 atlasUV;
    float2 uv;
    nointerpolation float4 rect;
    nointerpolation float cornerRadius;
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
VertexOutput vertexMain(uint instanceId: SV_InstanceID, uint idx: SV_VertexID) {
    VertexOutput output;
    UiQuad quad = material.quads[instanceId];
    // Remaps indices [0, 1, 2, 3, 4, 5] -> [0, 1, 2, 2, 1, 3]
    uint corner_idx = (idx < 3) ? idx : (6 - idx);
    float2 uv = float2(float(corner_idx & 1), float((corner_idx >> 1) & 1));
    float2 pixelPos = quad.rect.xy + (uv * quad.rect.zw);

    output.position = screen_to_ndc(pixelPos, camera.viewport);
    output.color = quad.color;
    output.atlasUV = quad.atlasBounds.xy + uv * quad.atlasBounds.zw;
    output.uv = uv;
    output.rect = quad.rect;
    output.cornerRadius = quad.cornerRadius;
    // output.position = float4(width * (2 * uv.x - 1) + xOffset, height * (1 - 2 * uv.y) + yOffset, 0, 1);
    return output;
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
    // Render primitives
    if (input.atlasUV.equals(float2(0, 0))) {
        float2 halfSize = input.rect.zw * 0.5;
        float2 center = input.rect.xy + halfSize;
        float2 p = input.position.xy - center;
        float radius = min(input.cornerRadius, min(halfSize.x, halfSize.y));
        float d = roundedBoxSDF(p, halfSize, radius);
        float aa = fwidth(d);
        float alpha = saturate(0.5 - d / aa);
        float4 color = input.color;
        color.a *= alpha;
        return color;
    }

    // Render text with MSDF sampling
    float4 msdf = material.texture.Sample(material.sampler, input.atlasUV);
    float sd = median(msdf.rgb);
    // float screenPxDistance = 8 * (sd - 0.5); // TODO the 8 is hardcoded right now, switch to uniform defined in MSDF json file
    // float opacity = clamp(screenPxDistance + 0.5, 0, 1);
    // float4 bgColor = float4(input.color.rgb, 0);
    // float4 fgColor = input.color;
    // return lerp(bgColor, fgColor, opacity);
    let pxRange = 8;
    float range = screenPxRange(input.atlasUV, pxRange);
    float opacity = saturate(range * (sd - 0.5) + 0.5);
    return float4(input.color.rgb, input.color.a * opacity);
}

float roundedBoxSDF(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

float screenPxRange(float2 atlasUV, float pxRange) {
    uint2 texSize;
    material.texture.GetDimensions(texSize.x, texSize.y);
    float2 unitRange = pxRange / float2(texSize); // range in normalized UV
    float2 screenTexSize = 1.0 / fwidth(atlasUV); // texels-per-pixel, inverted
    return max(0.5 * dot(unitRange, screenTexSize), 1.0);
}
