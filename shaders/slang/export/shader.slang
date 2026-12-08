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
    Triangle,
    Point,
    Circle,
    Geodesic,
    LineSegment,
    Tiling,
    Background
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
    uint dataOffset;
    ElementType type;
    ShapeStyle style;
}
struct VertexOutput {
    float4 position : SV_Position;
    float2 fragUV;
    float2 fragPosition;
    nointerpolation uint dataOffset;
    nointerpolation float4 outline;
    nointerpolation float4 fill;
    nointerpolation ElementType type;
};

interface Primitive {
    float distance(HyperbolicPoint p);
}

float loadDistance<T : Primitive>(uint offset, HyperbolicPoint p) {
    return material.data.Load<T>(offset).distance(p);
}

float shapeDistance(ElementType type, uint offset, HyperbolicPoint p) {
    switch (type) {
    case ElementType.Triangle:
        return loadDistance<HypTriangle>(offset, p);
    case ElementType.Circle:
        return loadDistance<HypCircle>(offset, p);
    case ElementType.Geodesic:
        return loadDistance<HypGeodesic>(offset, p);
    case ElementType.LineSegment:
        return loadDistance<HypLineSegment>(offset, p);
    case ElementType.Tiling:
        return loadDistance<HypTiling>(offset, p);
    default:
        return -1.0;
    }
}

[HostStruct("packed")]
struct HypTriangle : Primitive {
    float3 n0, n1, n2;
    float distance(HyperbolicPoint p) {
        return min(min(distanceToLine(p, n0), distanceToLine(p, n1)), distanceToLine(p, n2));
    }
}

[HostStruct("packed")]
struct HypGeodesic : Primitive {
    float3 normal;
    float distance(HyperbolicPoint p) {
        return -abs(distanceToLine(p, normal));
    }
}
[HostStruct("packed")]
struct HypLineSegment : Primitive {
    HyperbolicPoint a;
    HyperbolicPoint b;
    float3 normal;
    bool footIsBetweenEndpoints(HyperbolicPoint point) {
        float ab = a.dotL(b);
        float pa = point.dotL(a);
        float pb = point.dotL(b);
        return pb + ab * pa >= 0 && pa + ab * pb >= 0;
    }

    float distance(HyperbolicPoint p) {
        if (footIsBetweenEndpoints(p)) {
            return -abs(distanceToLine(p, normal));
        } else {
            return -min(p.distanceTo(a), p.distanceTo(b));
        }
    }
}
// TODO this is from https://roy.red/posts/uniting-spherical-and-hyperbolic-tilings/
[HostStruct("packed")]
struct HypTiling : Primitive {
    float p;
    float q;
    float r;

    float3 fold(float space, float3 p, in float3 dir, inout int n) {
        // Reflect if we're outside the fundamental region
        float dt = dot(p, dir);
        if (dt < 0.) {
            n = n + 1;
            return p - 2 * dt * dir * float3(1, 1, space);
        }
        return p;
    }
    float distance(HyperbolicPoint point) {
        float space = float(sign(q * r + p * r + p * q - p * q * r));
        // Calculate cutting planes
        float ab = -cospi(1 / p);
        float bc = -cospi(1 / q);
        float ac = -cospi(1 / r);
        float3 a = float3(1, 0, 0);
        float3 b = float3(ab, sinpi(1 / p), 0.);
        float c0 = ac;
        float c1 = (bc - b[0] * c0) / b[1];
        float3 c = float3(c0, c1, sqrt(abs(1. - c0 * c0 - c1 * c1)));
        int n = 0;
        int m = 0;
        var w = point.position;
        for (int i = 0; i < 10; i++) {
            w = fold(space, w, a, m);
            w = fold(space, w, b, m);
            w = fold(space, w, c, n);
        }
        return dotL(w, a);
    }
}

float distanceToLine(HyperbolicPoint point, float3 normal) {
    return asinh(point.dotL(normal));
}

[HostStruct("packed")]
struct HypCircle : Primitive {
    HyperbolicPoint center;
    float radius;
    float distance(HyperbolicPoint p) { return radius - acosh(max(-p.dotL(center), 1.0)); }
}
[HostStruct("packed")]
struct Circle : Primitive {
    float2 center;
    float radius;
    float distance(HyperbolicPoint p) { return 1; }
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
// Lorentzian inner product x ∘ y (Ratcliffe §3.1)
float dotL(float3 a, float3 b) { return a.x * b.x + a.y * b.y - a.z * b.z; }

// Lorentzian cross product x ⊗ y = J(x × y) (Ratcliffe §3.2), normal to the plane through origin, a, and b
float3 crossL(float3 a, float3 b) {
    return float3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, -(a.x * b.y - a.y * b.x));
}
enum ProjectionType : uint {
    PoincareDisk = 0,
    UpperHalfPlane = 1,
    Hyperboloid = 2,
    Klein = 3,
    Gans = 4,
    Hemisphere = 5,
    Band = 6,
};

Projection getProjection(ProjectionType projectionType) {
    switch (projectionType) {
    case ProjectionType.UpperHalfPlane:
        return UpperHalfPlaneProjection();
    case ProjectionType.PoincareDisk:
        return PoincareDiskProjection();
    case ProjectionType.Hyperboloid:
        return HyperboloidProjection();
    case ProjectionType.Klein:
        return KleinProjection();
    case ProjectionType.Gans:
        return GansProjection();
    case ProjectionType.Band:
        return BandProjection();
    case ProjectionType.Hemisphere:
        return HemisphereProjection();
    default:
        return PoincareDiskProjection();
    }
}

// TODO start simpler, just get the euclidean circle rendering right!
//  References https://blog.pkh.me/p/44-perfecting-anti-aliasing-on-signed-distance-functions.html
[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target {
    // Calculate the hyperbolic position for this pixel in the current projection.
    // This is done by drawing a ray from the camera for each pixel and intersecting with the (potentially 3D) shape of our embedding.
    let projection = getProjection(material.projection);
    HyperbolicPoint p;
    float2 ndc = input.fragPosition;
    Ray ray = camera.raycast(ndc);
    bool intersects = projection.intersect(ray, p);

    // At this point we have our hyperbolic point p for this pixel and calculate the distance to the current shape via an SDF
    float dist = shapeDistance(input.type, input.dataOffset, p);
    // We also calculate the derivative with respect to screen pixels using GPU features. This lets us estimate the pixel size and correctly apply antialiasing.
    // IMPORTANT! Make sure these ddx ddy calls get made before any early returns, WebGPU requires this and Chrome enforces it!
    float hypPerPx = length(float2(ddx(dist), ddy(dist)));

    // We want strokes to shrink as distance distorts in our models, so rather than using hypPerPx (which would keep them the same width everywhere)
    // we instead take derivative of the fragment position which only changes based on window size (thus strokes don't grow as our window does).
    float unitsPerPx = length(ddx(input.fragPosition));
    float uvPerPx = length(ddx(input.fragUV));
    float strokeH = STROKE_PX * 2.0 * unitsPerPx;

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
        // Surface normals: the hyperboloid's gradient of x² + y² - t², or for the hemisphere its world position (x, y, 1) / t
        bool hemisphere = material.projection == ProjectionType.Hemisphere;
        float3 normal = normalize(hemisphere ? float3(pt.x, pt.y, 1) : float3(pt.x, pt.y, -pt.z));
        bool shaded = material.projection == ProjectionType.Hyperboloid || hemisphere;
        float aligned = shaded ? pow(dot(normal, normalize(camera.raycast(float2(0, 0)).dir)), 2) : 1;
        return lerp(borderColor, fillColor, aligned);
    }
    float4 color = shadeSDF(dist, hypPerPx, strokeH, fillColor, borderColor, 0.5);
    // Fully transparent pixels don't change the framebuffer under our (non-premultiplied) blending, so skip their export.
    // Safe here since the ddx/ddy calls above already ran.
    if (color.a <= 0.0 && !DEBUG_VISUALS)
        discard;
    return color;
}

// float4 shadeCircle(VertexOutput input) {
//     float dist = (0.5) - length(input.fragUV - 0.5);
//     return float4(0, 0, 0, dist / 10.0);
// }
//  SDF for hyperbolic triangle, + inside, - outside

float4 shadeSDF(
    float distance,
    float distPerPx,
    float stroke,
    float4 fillColor,
    float4 borderColor,
    float borderOffset = 0.0, // 0.0 = inner border, 0.5 = centered on edge, 1.0 = outer border
) {
    float4 bgColor = float4(borderColor.xyz, 0);
    if (DEBUG_VISUALS)
        bgColor = float4(0.5, 0, 0, 0.1);
    float edgeOuter = -borderOffset * stroke;
    float edgeInner = (1 - borderOffset) * stroke;
    float alphaTotal = smoothstep(-distPerPx, 0, distance - edgeOuter);
    float alphaFill = smoothstep(-distPerPx / 2, distPerPx / 2, distance - edgeInner);
    float alphaBorder = alphaTotal - alphaFill;
    float alphaBg = 1.0 - alphaTotal;
    return alphaBg * bgColor + alphaBorder * borderColor + alphaFill * fillColor;
}
