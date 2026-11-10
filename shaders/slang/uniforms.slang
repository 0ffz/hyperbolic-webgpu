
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
        return { a.xyz, normalize(b.xyz - a.xyz) };
    }
}

struct Ray {
    float3 pos;
    float3 dir;
}
