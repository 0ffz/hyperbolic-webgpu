import "../hyperbolic";
import "../uniforms";
import "../vertexHelpers";

// TODO switch to [SpecializationConstant]
static const bool DEBUG_VISUALS = false;

struct TrianglePlanes {
    HyperbolicPoint n0;
    HyperbolicPoint n1;
    HyperbolicPoint n2;
};

struct Material {
    ProjectionType projection;
    HyperboloidCamera hyperboloid;
    StructuredBuffer<HypQuad> vertexBuffer;
    /* Buffer for the normals of each plane representing a hyperbolic line on the hyperboloid. */
    StructuredBuffer<HyperbolicPoint> lineNormals;
}

ParameterBlock<Camera> camera;
ParameterBlock<Material> material;

struct VertexInput {
    // HyperbolicPoint position : POSITION;
    float2 position : POSITION;
    float2 uv : TEXCOORD0;
    int planesIndex : PLANES;
};

struct HypQuad {
    float4 rect;
    float4 color;
    int normalStart;
    int normalCount;
}

struct VertexOutput {
    float4 position : SV_Position;
    // [vk::location(0)]
    float2 fragUV;
    // [vk::location(1)]
    float2 fragPosition;
    nointerpolation float3 n0;
    nointerpolation float3 n1;
    nointerpolation float3 n2;
    float4 color;
    ElementType type;
};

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
    if (input.normalCount == 3) {
        output.n0 = material.lineNormals[input.normalStart].position;
        output.n1 = material.lineNormals[input.normalStart + 1].position;
        output.n2 = material.lineNormals[input.normalStart + 2].position;
        output.type = ElementType.Triangle;
    } else if (input.normalCount == -1) {
        output.type = ElementType.Surface;
    } else {
        output.type = ElementType.Point;
    }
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
enum ElementType : uint {
    Triangle = 0,
    Point = 1,
    /* The hyperboloid itself, only drawn in the 3D view. */
    Surface = 2,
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
    if (input.type == ElementType.Point) {
        float dist = length(input.fragUV - 0.5f);
        if (dist > 0.1f) discard;
        return input.color;
    }
    // Copied out of input, since passing the stage input itself to functions produces WGSL that fails validation
    let element = Element(input.type, input.color, input.n0, input.n1, input.n2);
    if (material.projection == ProjectionType.Hyperboloid)
        return shadeHyperboloid(element, input.fragPosition);
    if (input.type == ElementType.Surface)
        discard;
    let projection = getProjection(material.projection);
    HyperbolicPoint p = projection.invProject(input.fragPosition);
    float4 color;
    if (!shade(p, element, color))
        discard;
    return color;
}

/* Casts the camera ray through this fragment and blends the element at each of its hits on the visible hyperboloid. */
float4 shadeHyperboloid(Element element, float2 screenPos) {
    let camera3d = material.hyperboloid;
    float3 eye = camera3d.eye.xyz;
    float3 dir = camera3d.rayDirection(screenPos);
    float s0, s1;
    if (!intersectHyperboloid(eye, dir, s0, s1))
        discard;
    float hits[2] = { s0, s1 };
    // Front to back with premultiplied alpha
    float4 total = float4(0);
    for (int i = 0; i < 2; i++) {
        float3 pos = eye + hits[i] * dir;
        if (hits[i] <= 0 || pos.z <= 0 || pos.z > camera3d.eye.w)
            continue;
        float4 color;
        if (!shade(HyperbolicPoint(pos), element, color))
            continue;
        // The far hit is seen through the near side
        if (i == 1)
            color.rgb *= 0.6;
        total += (1 - total.a) * float4(color.rgb * color.a, color.a);
    }
    if (total.a <= 0)
        discard;
    return float4(total.rgb / total.a, total.a);
}

/* The per-instance data a fragment needs to shade its element. */
struct Element {
    ElementType type;
    float4 color;
    float3 n0;
    float3 n1;
    float3 n2;
};

/* Colour of the element at p, returns false if p lies outside it. */
bool shade(HyperbolicPoint p, Element input, out float4 color) {
    color = input.color;
    if (input.type == ElementType.Triangle) {
        // Test the fragment against the three planes
        float d0 = sign(p.dotM(input.n0));
        float d1 = sign(p.dotM(input.n1));
        float d2 = sign(p.dotM(input.n2));
        if (!((d0 >= 0 && d1 >= 0 && d2 >= 0) || (d0 <= 0 && d1 <= 0 && d2 <= 0))) {
            color = float4(1, 0, 0, 1);
            return DEBUG_VISUALS;
        }
        float distance = min(min(distanceToLine(p, input.n0), distanceToLine(p, input.n1)), distanceToLine(p, input.n2));
        if (distance > 0.05)
            color = float4(input.color.xyz, 0.1);
    } else if (input.type == ElementType.Surface) {
        color = shadeSurface(p, input.color);
    }
    return true;
}

/* Lit, translucent hyperboloid with circles around the origin and geodesics through it as a grid. */
float4 shadeSurface(HyperbolicPoint p, float4 baseColor) {
    float3 pos = p.position;
    // Gradient of x^2 + y^2 - t^2, lit the same from either side
    float3 normal = normalize(float3(pos.xy, -pos.z));
    float light = 0.5 + 0.5 * abs(dot(normal, normalize(float3(0.4, -0.3, 0.85))));
    // Circles every 0.5 units of distance, geodesics every 30 degrees. No fwidth, since this runs in non-uniform control flow
    float radius = acosh(max(pos.z, 1.0)) / 0.5;
    float angle = atan2(pos.y, pos.x) / (3.14159265 / 6);
    float2 toLine = abs(frac(float2(radius, angle) + 0.5) - 0.5);
    bool onLine = toLine.x < 0.03 || (toLine.y < 0.04 && radius > 0.4);
    return float4(baseColor.rgb * light, onLine ? 0.6 : 0.3);
}

float distanceToLine(HyperbolicPoint point, float3 normal) {
    return asinh(point.dotM(normal));
}
