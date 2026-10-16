struct HyperbolicPoint {
  // Position as X, Y, T, satisfying X^2 + Y^2 - T^2 = -1
  float3 position;

  float2 toPoincareDisk() { return position.xy / (position.z + 1.0); }

  float2 toUpperHalfPlane() { return float2(position.x / (position.z + position.y), 1.0 / position.z - position.y); }

  HyperbolicPoint crossM(HyperbolicPoint other) {
    var a = position;
    var b = other.position;
    return HyperbolicPoint(float3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z,
                                  -(a.x * b.y - a.y * b.x)));
  }

  float dotM(float3 other) {
    var a = position;
    var b = other;
    return a.x * b.x + a.y * b.y - a.z * b.z;
  }
}

interface Projection {
  HyperbolicPoint invProject(float2 uv);
  float2 project(HyperbolicPoint point);
}

struct PoincareDiskProjection: Projection {
  HyperbolicPoint invProject(float2 uv) {
    var u = uv.x;
    var v = uv.y;
    var A = u * u + v * v;
    return HyperbolicPoint(float3(2 * u / (1 - A), 2 * v / (1 - A), (1 + A) / (1 - A)));
  }
  float2 project(HyperbolicPoint point) {
    var position = point.position;
    return position.xy / (position.z + 1.0);
  }
}

struct UpperHalfPlaneProjection: Projection {
  HyperbolicPoint invProject(float2 uv) {
    var u = uv.x;
    var v = uv.y;
    var A = u * u + v * v;
    return HyperbolicPoint(
      float3(u / v, (A - 1) / (2 * v), (A + 1) / (2 * v)));
  }
  float2 project(HyperbolicPoint point) {
      var p = point.position;
      var w = 1.0 / (p.z - p.y);
      return float2(p.x * w, w);
  }
}

HyperbolicPoint fromPoincare(float2 uv) {
  var u = uv.x;
  var v = uv.y;
  var A = u * u + v * v;
  return HyperbolicPoint(
      float3(2 * u / (1 - A), 2 * v / (1 - A), (1 + A) / (1 - A)));
}

/* Camera for the 3D view of the hyperboloid, see Projection.Hyperboloid. eye.w = tMax, forward.w = focal length. */
struct HyperboloidCamera {
  float4 eye;
  float4 right;
  float4 up;
  float4 forward;

  /* Unnormalized direction of the ray through a screen position in [-1, 1]^2. */
  float3 rayDirection(float2 screenPos) {
    return forward.xyz * forward.w + right.xyz * screenPos.x + up.xyz * screenPos.y;
  }
}

/* Ray parameters s0 <= s1 where o + s d meets x^2 + y^2 - t^2 = -1 (either sheet), false on a miss. */
bool intersectHyperboloid(float3 o, float3 d, out float s0, out float s1) {
  s0 = 0;
  s1 = 0;
  float a = d.x * d.x + d.y * d.y - d.z * d.z;
  float b = o.x * d.x + o.y * d.y - o.z * d.z;
  float c = o.x * o.x + o.y * o.y - o.z * o.z + 1.0;
  float disc = b * b - a * c;
  if (disc < 0)
    return false;
  // Stable form, a is ~0 for rays parallel to the light cone
  float q = -(b + (b >= 0 ? 1.0 : -1.0) * sqrt(disc));
  s0 = min(q / a, c / q);
  s1 = max(q / a, c / q);
  return true;
}
