import host;

enum Sparse : uint {
    A = 3,
    B,
    C = 0x10,
};

[HostStruct("storage")]
struct Inner {
    float3 v;
    Sparse s;
};

[HostStruct("storage")]
struct Outer {
    float4x4 m;
    Inner inner;
    float2 points[3];
    Inner inners[2];
    int i;
    uint u;
    float f;
};

[HostStruct("packed")]
struct Packed {
    float3 a, b;
    int c;
};

// Not marked, so not generated
struct Ignored {
    bool flag;
};
