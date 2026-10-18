import "../host";
import "../hyperbolic";
import "../uniforms";
import "../vertexHelpers";

// TODO switch to [SpecializationConstant]
static const bool DEBUG_VISUALS = false;
static const float STROKE_PX = 6;
static const float POINT_RADIUS_PX = 8;
static const float POINT_BORDER_PX = 2;

enum ElementType : uint {
    Triangle = 0,
    Point = 1,
};

struct TrianglePlanes {
    HyperbolicPoint n0;
    HyperbolicPoint n1;
    HyperbolicPoint n2;
};

struct Material {
    ProjectionType projection;
    StructuredBuffer<HypQuad> vertexBuffer;
    /* Data buffer for rendered objects. Instance of [Primitive], though byte lengths vary and thus must be accessed by exact byte not index. */
    ByteAddressBuffer data;
}

ParameterBlock<Camera> camera;
ParameterBlock<Material> material;

struct VertexInput {
    // HyperbolicPoint position : POSITION;
    float2 position : POSITION;
    float2 uv : TEXCOORD0;
    int planesIndex : PLANES;
};

[HostStruct("storage")]
struct HypQuad {
    float4 rect;
    float4 color;
    int dataOffset;
    ElementType type;
}

struct VertexOutput {
    float4 position : SV_Position;
    float2 fragUV;
    float2 fragPosition;
    nointerpolation uint dataOffset;
    float4 color;
    nointerpolation ElementType type;
};

interface Primitive {
    // static This load(ByteAddressBuffer buf, uint offset);
}

[HostStruct("packed")]
struct HypTriangle : Primitive {
    float3 n0, n1, n2;
    // static This load(ByteAddressBuffer b, uint o) { return b.Load<HypTriangle>(o); }
}

[shader("vertex")]
VertexOutput vertexMain(uint vertexId: SV_VertexID, uint instanceId: SV_InstanceID) {
    HypQuad input = material.vertexBuffer[instanceId];
    VertexOutput output;
    // TODO generate position for each vertex id
    var uv = getQuadVertexUV(vertexId);
    float2 modelPos = input.rect.xy + (uv * input.rect.zw);
    float4 position = mul(camera.modelViewProjectionMatrix, float4(modelPos, 0, 1));
    output.position = position;
    output.fragUV = uv;
    output.fragPosition = modelPos;
    output.color = input.color;
    output.dataOffset = input.dataOffset;
    output.type = input.type;
    // if (input.normalCount == 3) {
    // output.n0 = material.lineNormals[input.normalStart].position;
    // output.n1 = material.lineNormals[input.normalStart + 1].position;
    // output.n2 = material.lineNormals[input.normalStart + 2].position;
    // output.type = ElementType.Triangle;
    // } else {
    // output.type = ElementType.Point;
    // }
    return output;
}
// Minkowski inner product
float dotM(float3 a, float3 b) { return a.x * b.x + a.y * b.y - a.z * b.z; }

// Minkowski cross product (normal to the plane through origin, a, and b)
float3 crossM(float3 a, float3 b) {
    return float3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, -(a.x * b.y - a.y * b.x));
}
enum ProjectionType : uint {
    PoincareDisk = 0,
    UpperHalfPlane = 1,
};

Projection getProjection(ProjectionType projectionType) {
    switch (projectionType) {
    case ProjectionType.UpperHalfPlane:
        return UpperHalfPlaneProjection();
    default:
        return PoincareDiskProjection();
    }
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
    let projection = getProjection(material.projection);
    HyperbolicPoint p = projection.invProject(input.fragPosition);
    // TODO add to writeup and clean up comments to explain the AA logic better here, this was updated by an llm from my simple discards but I think it can be explained a lot better.
    //  Mostly the idea seems to be to convert NDC distance into pixel distances, (which we can find by taking derivatives of properties on our fragment as a trick)
    //  then use this to lerp between colors (including in essence a transparent color where we were previously discarding, and instead only discard when alpha < 0

    // Disk units per pixel: same everywhere on screen, changes only with window size
    float unitsPerPx = length(ddx(input.fragPosition));
    // Hyperbolic stroke width that is STROKE_PX wide at the disk centre (metric factor 2 there)
    float strokeH = STROKE_PX * 2.0 * unitsPerPx;
    // Quad uv units per pixel, for point rendering
    float uvPerPx = length(ddx(input.fragUV));

    var triangle = material.data.Load<HypTriangle>(input.dataOffset); // for points this reads garbage data but is ignored, placed here so derivative isn't causing issue in if statement.
    float dist = min(min(distanceToLine(p, triangle.n0), distanceToLine(p, triangle.n1)), distanceToLine(p, triangle.n2));
    // Hyperbolic units per pixel *at this fragment* (grows towards the boundary)
    float hypPerPx = length(float2(ddx(dist), ddy(dist)));

    if (input.type == ElementType.Triangle) {
        // Signed hyperbolic distance to the nearest edge, >= 0 inside the triangle
        float distPx = dist / hypPerPx;         // px from the triangle's edge
        float widthPx = strokeH / hypPerPx;     // stroke width in px here: 16 at centre, -> 0 at boundary
        float outside = saturate(0.5 - distPx); // AA'd triangle edge (replaces the sign test + discard)
        float inStroke = saturate(0.5 - (distPx - widthPx));
        float alpha = lerp(0.1, 1.0, inStroke) * (1.0 - outside);
        if (alpha <= 0.0)
            discard;
        return float4(input.color.xyz, alpha * input.color.a);
    } else {
        // Point rendering: disc of POINT_RADIUS_PX with a POINT_BORDER_PX border, both edges AA'd
        float4 fillColor = input.color;
        float4 borderColor = float4(0, 0, 0, 1);
        float distancePx = length(input.fragUV - 0.5) / uvPerPx;
        // Coverage of the whole disc, and how far we are into the border (0 = fill, 1 = border)
        float discAlpha = saturate(0.5 - (distancePx - POINT_RADIUS_PX));
        float borderMix = saturate(0.5 + (distancePx - (POINT_RADIUS_PX - POINT_BORDER_PX)));
        float4 color = lerp(fillColor, borderColor, borderMix);
        float alpha = color.a * discAlpha;
        if (alpha <= 0.0)
            discard;
        return float4(color.rgb, alpha);
    }
}

float distanceToLine(HyperbolicPoint point, float3 normal) {
    return asinh(point.dotM(normal));
}
