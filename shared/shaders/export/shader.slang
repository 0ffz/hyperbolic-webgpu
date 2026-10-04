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
};
enum ElementType : uint {
    Triangle = 0,
    Point = 1,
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
    if (input.type == ElementType.Triangle) {
        // Test the fragment against the three planes
        float d0 = sign(p.dotM(input.n0));
        float d1 = sign(p.dotM(input.n1));
        float d2 = sign(p.dotM(input.n2));
        if (!((d0 >= 0 && d1 >= 0 && d2 >= 0) || (d0 <= 0 && d1 <= 0 && d2 <= 0))) {
            if (DEBUG_VISUALS)
                return float4(1, 0, 0, 1);
            else
                discard;
        }
        float distance = min(min(distanceToLine(p, input.n0), distanceToLine(p, input.n1)), distanceToLine(p, input.n2));
        if (distance > 0.05)
            return float4(input.color.xyz, 0.1);
    } else {
        float dist = length(input.fragUV - 0.5f);
        // Point rendering
        if(dist > 0.1f) discard;
    }
    return input.color;
}

float distanceToLine(HyperbolicPoint point, float3 normal) {
    return asinh(point.dotM(normal));
}
