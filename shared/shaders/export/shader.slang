import "../hyperbolic";
import "../uniforms";

struct TrianglePlanes {
    HyperbolicPoint n0;
    HyperbolicPoint n1;
    HyperbolicPoint n2;
};

struct Material {
    ProjectionType projection;
    StructuredBuffer<VertexInput> vertexBuffer;
    StructuredBuffer<TrianglePlanes> planesBuffer;
}

ParameterBlock<Camera> camera;
ParameterBlock<Material> material;

struct VertexInput {
    // HyperbolicPoint position : POSITION;
    float2 position : POSITION;
    float2 uv : TEXCOORD0;
    int planesIndex : PLANES;
};

struct VertexOutput {
    float4 position : SV_Position;
    // [vk::location(0)]
    float2 fragUV : TEXCOORD0;
    // [vk::location(1)]
    float2 fragPosition : TEXCOORD1;
    nointerpolation float3 n0 : NORMAL0;
    nointerpolation float3 n1 : NORMAL1;
    nointerpolation float3 n2 : NORMAL2;
};

[shader("vertex")]
VertexOutput vertexMain(uint vertexId: SV_VertexID) {
    VertexInput input = material.vertexBuffer[vertexId];
    VertexOutput output;
    output.position = mul(camera.modelViewProjectionMatrix, float4(input.position, 0.0, 1.0));
    output.fragUV = input.uv;
    output.fragPosition = input.position;
    var planes = material.planesBuffer[input.planesIndex];
    output.n0 = planes.n0.position;
    output.n1 = planes.n1.position;
    output.n2 = planes.n2.position;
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
    // Test the fragment against the three planes
    float d0 = p.dotM(input.n0);
    float d1 = p.dotM(input.n1);
    float d2 = p.dotM(input.n2);
    if (!((d0 >= 0 && d1 >= 0 && d2 >= 0) || (d0 <= 0 && d1 <= 0 && d2 <= 0))) {
        discard;
    }

    return float4(input.fragUV, 0, 1);
}
