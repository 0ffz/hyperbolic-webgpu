struct HyperbolicPoint {
  // Position as X, Y, T, satisfying X^2 + Y^2 - T^2 = -1
  float3 position;

  float2 toPoincareDisk() { return position.xy / (position.z + 1.0); }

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

HyperbolicPoint fromPoincare(float2 uv) {
  var u = uv.x;
  var v = uv.y;
  var A = u * u + v * v;
  return HyperbolicPoint(
      float3(2 * u / (1 - A), 2 * v / (1 - A), (1 + A) / (1 - A)));
}
