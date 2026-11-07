import "../host";
import "../uniforms";
import "../vertexHelpers";

[HostStruct("storage")]
struct UiQuad {
    float4 rect;
    float4 color;
    float4 borderColor;
    float4 atlasBounds;
    float cornerRadius;
    float borderWidth;
    /** Only the part of the quad inside this (x0, y0, x1, y1) rect in pixels is drawn. */
    float4 clip;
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
    float4 borderColor;
    float2 atlasUV;
    float2 uv;
    nointerpolation float4 rect;
    nointerpolation float borderWidth;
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
    float2 uv = getQuadVertexUV(idx);
    float2 pixelPos = quad.rect.xy + (uv * quad.rect.zw);
    // Clip by squashing the quad's corners into the clip rect, then working out where they now sit on the
    // original quad so the atlas UVs stay put. A quad entirely outside collapses to nothing and isn't rasterized.
    // The fragment shader still gets the unclipped rect, so rounded corners and borders keep their shape.
    pixelPos = clamp(pixelPos, quad.clip.xy, max(quad.clip.xy, quad.clip.zw));
    uv = (pixelPos - quad.rect.xy) / max(quad.rect.zw, float2(1e-6));

    output.position = screen_to_ndc(pixelPos, camera.viewport);
    output.color = quad.color;
    output.borderColor = quad.borderColor;
    output.borderWidth = quad.borderWidth;
    output.atlasUV = quad.atlasBounds.xy + uv * quad.atlasBounds.zw;
    output.uv = uv;
    output.rect = quad.rect;
    output.cornerRadius = quad.cornerRadius;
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
        float aa = max(fwidth(d), 1e-5);
        float outer = saturate(0.5 - d / aa); // whole shape
        float inner = saturate(0.5 - (d + input.borderWidth) / aa);
        // float4 fill = float4(input.color.rgb * input.color.a, input.color.a);
        // float4 border = float4(input.borderColor.rgb * input.borderColor.a, input.borderColor.a);
        // return lerp(border, fill, inner) * outer;
        float4 fill = input.color;
        float4 border = input.borderColor;
        float4 col = lerp(border, fill, inner);
        return float4(col.rgb, col.a * outer);
        // float4 color = input.color;
        // color.a *= alpha;
        // return color;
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
    // opacity = pow(opacity, 2.2)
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
