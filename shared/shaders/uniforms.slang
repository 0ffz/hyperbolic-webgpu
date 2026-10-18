
import "host";

[HostStruct("uniform")]
struct Camera {
  float4x4 modelViewProjectionMatrix;
  float2 viewport;
}
