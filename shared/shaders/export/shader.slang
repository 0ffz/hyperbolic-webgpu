import "../host";
import "../hyperbolic";
import "../uniforms";
import "../vertexHelpers";

// TODO switch to [SpecializationConstant]
static const bool DEBUG_VISUALS = false;
static const float STROKE_PX = 12;
static const float POINT_RADIUS_PX = 8;
static const float POINT_BORDER_PX = 2;

enum ElementType : uint {
    Triangle = 0,
    Point = 1,
    Circle = 2,
    Background = 3
};

// enum CoordinateType : uint {
//     Intrinsic = 0,
//     World = 1
// }

[HostStruct("storage")]
struct ShapeStyle {
    float4 fill;
    float4 outline;
}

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
    ShapeStyle style;
}

struct VertexOutput {
    float4 position : SV_Position;
    float2 fragUV;
    float2 fragPosition;
    nointerpolation uint dataOffset;
    float4 outline;
    float4 fill;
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
[HostStruct("packed")]
struct HypCircle : Primitive {
    HyperbolicPoint center;
    float radius;
}
[HostStruct("packed")]
struct Circle : Primitive {
    float2 center;
    float radius;
}

[shader("vertex")]
VertexOutput vertexMain(uint vertexId: SV_VertexID, uint instanceId: SV_InstanceID) {
    HypQuad input = material.vertexBuffer[instanceId];
    VertexOutput output;
    // TODO generate position for each vertex id
    var uv = getQuadVertexUV(vertexId);
    float2 modelPos = input.rect.xy + (uv * input.rect.zw);
    float4 position = float4(modelPos, 0, 1);
    output.position = position;
    output.fragUV = uv;
    output.fragPosition = modelPos;
    output.fill = input.style.fill;
    output.outline = input.style.outline;
    output.dataOffset = input.dataOffset;
    output.type = input.type;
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
    Hyperboloid = 2,
};

Projection getProjection(ProjectionType projectionType) {
    switch (projectionType) {
    case ProjectionType.UpperHalfPlane:
        return UpperHalfPlaneProjection();
    case ProjectionType.PoincareDisk:
        return PoincareDiskProjection();
    case ProjectionType.Hyperboloid:
        return HyperboloidProjection();
    default:
        return PoincareDiskProjection();
    }
}

// TODO start simpler, just get the euclidean circle rendering right!
//  References https://blog.pkh.me/p/44-perfecting-anti-aliasing-on-signed-distance-functions.html
[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
    let projection = getProjection(material.projection);
    HyperbolicPoint p;
    float2 ndc = (input.position.xy / camera.viewport) * float2(2, -2) + float2(-1, 1);
    Ray ray = camera.raycast(ndc);
    bool intersects = projection.intersect(ray, p);
    // TODO add to writeup and clean up comments to explain the AA logic better here, this was updated by an llm from my simple discards but I think it can be explained a lot better.
    //  Mostly the idea seems to be to convert NDC distance into pixel distances, (which we can find by taking derivatives of properties on our fragment as a trick)
    //  then use this to  lerp between colors (including in essence a transparent color where we were previously discarding, and instead only discard when alpha < 0

    // Disk units per pixel: same everywhere on screen, changes only with window size
    float unitsPerPx = length(ddx(input.fragPosition));
    float uvPerPx = length(ddx(input.fragUV));
    // Hyperbolic stroke width that is STROKE_PX wide at the disk centre (metric factor 2 there)
    float strokeH = STROKE_PX * 2.0 * unitsPerPx;

    var triangle = material.data.Load<HypTriangle>(input.dataOffset); // for points this reads garbage data but is ignored, placed here so derivative isn't causing issue in if statement.
    float dist = triangleSdf(p, triangle);
    // Hyperbolic units per pixel *at this fragment* (grows towards the boundary)
    float hypPerPx = length(float2(ddx(dist), ddy(dist))); // max(length(float2(ddx_fine(dist), ddy_fine(dist))), 1e-6)
    float4 fillColor = input.fill;
    float4 borderColor = input.outline;
    if (input.type == ElementType.Point) {
        // Point rendering: disc of POINT_RADIUS_PX with a POINT_BORDER_PX border, both edges AA'd
        float distancePx = length(input.fragUV - 0.5) / uvPerPx;
        // Coverage of the whole disc, and how far we are into the border (0 = fill, 1 = border)
        float discAlpha = saturate(0.5 - (distancePx - POINT_RADIUS_PX));
        float borderMix = saturate(0.5 + (distancePx - (POINT_RADIUS_PX - POINT_BORDER_PX)));
        float4 color = lerp(fillColor, borderColor, borderMix);
        float alpha = color.a * discAlpha;
        //        return float4(1, 0, 0, 1);
        if (alpha <= 0.0)
            discard;
        return float4(color.rgb, alpha);
        //        float dist = (0.5 - length(input.fragUV - 0.5));
        //        return shadeSDF(dist, uvPerPx, POINT_BORDER_PX * uvPerPx, fillColor, borderColor);
    } else if (!intersects) {
        discard;
    } else if (input.type == ElementType.Background) {
        var pt = p.position;
        float3 normal = normalize(float3(pt.x, pt.y, -pt.z));
        bool shaded = material.projection == ProjectionType.Hyperboloid;
        float aligned = shaded ? pow(dot(normal, camera.raycast(float2(0, 0)).dir), 2) : 1;
        //        return float4(frac(ray.pos.xy), frac(ray.dir.z), 1);
        return lerp(float4(0, 0, 0, 0.5), fillColor, aligned);
        //        float dist = ((1) - length(input.fragPosition));
        //        float w = min(length(float2(ddx(dist), ddy(dist))), 1);
        //        return shadeSDF(dist, w, 0 * unitsPerPx, fillColor, borderColor);
    } else if (input.type == ElementType.Circle) {
        var hypCircle = material.data.Load<HypCircle>(input.dataOffset);
        float circleDist = circleSDF(p, hypCircle.center, hypCircle.radius);
        float hypPerPx = length(float2(ddx(circleDist), ddy(circleDist)));
        return shadeSDF(circleDist, hypPerPx, strokeH, fillColor, borderColor, 0.5);
        return float4(circleDist, 0, 0, 1);
    } else if (input.type == ElementType.Triangle) {
        return shadeSDF(dist, hypPerPx, strokeH, fillColor, borderColor, 0.5);
    }
    return float4(0, 0, 0, 0);
}

// float4 shadeCircle(VertexOutput input) {
//     float dist = (0.5) - length(input.fragUV - 0.5);
//     return float4(0, 0, 0, dist / 10.0);
// }
//  SDF for hyperbolic triangle, + inside, - outside
float triangleSdf(HyperbolicPoint p, HypTriangle triangle) {
    return min(min(distanceToLine(p, triangle.n0), distanceToLine(p, triangle.n1)), distanceToLine(p, triangle.n2));
}

float distanceToLine(HyperbolicPoint point, float3 normal) {
    return asinh(point.dotM(normal));
}

float circleSDF(HyperbolicPoint point, HyperbolicPoint center, float radius) {
    return radius - acosh(max(-point.dotM(center), 1.0));
}

float4 shadeSDF(
    float distance,
    float distPerPx,
    float stroke,
    float4 fillColor,
    float4 borderColor,
    float borderOffset = 0.0, // 0.0 = inner border, 0.5 = centered on edge, 1.0 = outer border
) {
    float4 bgColor = float4(borderColor.xyz, 0);
    float edgeOuter = -borderOffset * stroke;
    float edgeInner = (1 - borderOffset) * stroke;
    float alphaTotal = smoothstep(-distPerPx, 0, distance - edgeOuter);
    float alphaFill = smoothstep(-distPerPx / 2, distPerPx / 2, distance - edgeInner);
    float alphaBorder = alphaTotal - alphaFill;
    float alphaBg = 1.0 - alphaTotal;
    return alphaBg * bgColor + alphaBorder * borderColor + alphaFill * fillColor;
}
