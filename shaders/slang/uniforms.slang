
import "host";

[HostStruct("uniform")]
struct Camera {
    float4x4 modelViewProjectionMatrix;
    float4x4 invViewProjMat;
    float2 viewport;

    Ray raycast(float2 ndc) {
        float4 a = mul(invViewProjMat, float4(ndc, 0, 1));
        a /= a.w;
        float4 b = mul(invViewProjMat, float4(ndc, 1, 1));
        b /= b.w;
        return { a.xyz, b.xyz - a.xyz };
    }
}

struct Ray {
    float3 pos;
    /// Not normalized (runs from the near to the far plane), our intersections only need the hit point, which doesn't
    /// depend on dir's length. normalize() it yourself where a unit vector matters.
    float3 dir;
}
