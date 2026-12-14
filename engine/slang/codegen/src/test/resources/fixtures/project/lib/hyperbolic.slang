import uniforms;
import host;

[HostStruct("packed")]
struct HyperbolicPoint {
    // Position as X, Y, T, satisfying X^2 + Y^2 - T^2 = -1
    float3 position;

    float2 toPoincareDisk() { return position.xy / (position.z + 1.0); }

    float2 toUpperHalfPlane() { return float2(position.x / (position.z + position.y), 1.0 / position.z - position.y); }

    HyperbolicPoint crossL(HyperbolicPoint other) {
        var a = position;
        var b = other.position;
        return HyperbolicPoint(float3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z,
                                      -(a.x * b.y - a.y * b.x)));
    }

    float dotL(float3 other) {
        var a = position;
        var b = other;
        return a.x * b.x + a.y * b.y - a.z * b.z;
    }
    float dotL(HyperbolicPoint other) {
        var a = position;
        var b = other.position;
        return a.x * b.x + a.y * b.y - a.z * b.z;
    }

    // TODO llm-generated, cleanup
    //  Hyperbolic distance, cosh d = -<p, q>. Uses the chord form d = 2 asinh(|p - q|_L / 2) instead of
    //  acosh(-<p, q>), which loses precision for nearby points (acosh is flat near 1 and -<p, q> - 1 cancels).
    float distanceTo(HyperbolicPoint other) {
        float3 chord = position - other.position;
        // Chords between points on the upper sheet are spacelike, clamp float error so sqrt stays real
        // Spelled out: inside this struct an unqualified dotL(chord) resolves to the member, giving <position, chord>
        float chordLengthSq = dot(chord.xy, chord.xy) - chord.z * chord.z;
        float chordLength = sqrt(max(chordLengthSq, 0.0));
        return 2.0 * asinh(0.5 * chordLength);
    }
}

interface Projection {
    bool intersect(Ray ray, out HyperbolicPoint point);
}

interface FlatProjection {
    bool contains(float2 uv);
    HyperbolicPoint invProject(float2 uv);
    float2 project(HyperbolicPoint point);
}
extension<T : FlatProjection> T : Projection {
    bool intersect(Ray ray, out HyperbolicPoint point) {
        point = HyperbolicPoint(float3(0, 0, 0)); // out must be assigned on every path
        // Parallel to z = 0. This covers both +-inf (off the plane) and 0/0 NaN (lying in it).
        if (abs(ray.dir.z) < 1e-8)
            return false;
        float t = -ray.pos.z / ray.dir.z;
        if (t < 0)
            return false; // plane is behind the ray
        float3 hit = ray.pos + t * ray.dir;
        point = this.invProject(hit.xy);
        return contains(hit.xy);
    }
}
struct PoincareDiskProjection : FlatProjection {
    bool contains(float2 uv) {
        var u = uv.x;
        var v = uv.y;
        return u * u + v * v < 1;
    }
    HyperbolicPoint invProject(float2 uv) {
        static const float MAX_A = 1.0 - 1e-4;
        var A = dot(uv, uv);
        // project points outside boundary back inside, these are smapled in 2x2 blocks for ddx and ddy
        if (A > MAX_A) {
            uv *= sqrt(MAX_A / A);
            A = MAX_A;
        }
        var u = uv.x;
        var v = uv.y;
        return HyperbolicPoint(float3(2 * u / (1 - A), 2 * v / (1 - A), (1 + A) / (1 - A)));
    }
    float2 project(HyperbolicPoint point) {
        var position = point.position;
        return position.xy / (position.z + 1.0);
    }
}

struct UpperHalfPlaneProjection : FlatProjection {
    bool contains(float2 uv) {
        return uv.y > 0;
    }
    HyperbolicPoint invProject(float2 uv) {
        var u = uv.x;
        var v = max(uv.y, 1e-4); // never sample below axis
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

// Central projection from the origin onto t = 1, geodesics are straight chords
struct KleinProjection : FlatProjection {
    bool contains(float2 uv) { return dot(uv, uv) < 1; }
    HyperbolicPoint invProject(float2 uv) {
        static const float MAX_A = 1.0 - 1e-4;
        var A = dot(uv, uv);
        if (A > MAX_A) {
            uv *= sqrt(MAX_A / A);
            A = MAX_A;
        }
        // (u, v, 1) has Lorentz norm A - 1, rescale it onto the hyperboloid
        return HyperbolicPoint(float3(uv, 1.0) / sqrt(1.0 - A));
    }
    float2 project(HyperbolicPoint point) { return point.position.xy / point.position.z; }
}

// Orthographic projection onto t = 0 (drop t), covers the whole plane
struct GansProjection : FlatProjection {
    bool contains(float2 uv) { return true; }
    HyperbolicPoint invProject(float2 uv) { return HyperbolicPoint(liftToHyperboloid(float3(uv, 0))); }
    float2 project(HyperbolicPoint point) { return point.position.xy; }
}

// Strip |v| < pi/2, the disk under 2 atanh(w). Composed with the disk's inverse: (u, v) -> (sinh u, sin v, cosh u) / cos v
struct BandProjection : FlatProjection {
    bool contains(float2 uv) { return abs(uv.y) < 1.5707963; }
    HyperbolicPoint invProject(float2 uv) {
        float v = clamp(uv.y, -1.5706963, 1.5706963); // cos v >= 1e-4, like the disk's clamp
        return HyperbolicPoint(float3(sinh(uv.x), sin(v), cosh(uv.x)) / cos(v));
    }
    float2 project(HyperbolicPoint point) {
        var p = point.position;
        return float2(asinh(p.x / sqrt(1.0 + p.y * p.y)), atan(p.y));
    }
}

static const float hyperboloidTopCutoff = 4;

struct HyperboloidProjection : Projection {
    bool intersect(Ray ray, out HyperbolicPoint point) {
        var p = ray.pos;
        var d = ray.dir;
        point = HyperbolicPoint(float3(0, 0, 0));
        float a = d.x * d.x + d.y * d.y - d.z * d.z;
        float b = p.x * d.x + p.y * d.y - p.z * d.z;
        float c = p.x * p.x + p.y * p.y - p.z * p.z + 1.0;
        float disc = b * b - a * c;
        // Misses still return a nearby point (2x2 helper pixels feed ddx/ddy, see the disk projection).
        if (disc < 0) {
            // Extremum of <x(t),x(t)> + 1 = at² + 2bt + c. At the silhouette the tangent ray's double root is exactly
            // this t, so the point slides continuously off the edge.
            float tClosest = abs(a) > 1e-8 ? max(-b / a, 0.0) : 0.0;
            point = HyperbolicPoint(liftToHyperboloid(p + tClosest * d));
            return false;
        }
        // Stable form, a is ~0 for rays parallel to the light cone
        float q = -(b + (b >= 0 ? 1.0 : -1.0) * sqrt(disc));
        var t1 = min(q / a, c / q);
        var t2 = max(q / a, c / q);
        bool v1 = t1 > 0 && inRange(p.z + t1 * d.z, 0, hyperboloidTopCutoff);
        bool v2 = t2 > 0 && inRange(p.z + t2 * d.z, 0, hyperboloidTopCutoff);
        if (!v1 && !v2) {
            // Hit outside the drawn cap (z > 4): use the real hit anyway
            float tNear = max(t1 > 0 ? t1 : t2, 0.0);
            point = HyperbolicPoint(liftToHyperboloid(p + tNear * d));
            return false;
        }
        float t = v1 ? t1 : t2;
        var hit = p + t * d;
        point = HyperbolicPoint(hit);
        return true;
    }
}

// Unit upper hemisphere, a hyperboloid point (x, y, t) sits at (x, y, 1) / t
struct HemisphereProjection : Projection {
    bool intersect(Ray ray, out HyperbolicPoint point) {
        var p = ray.pos;
        var d = ray.dir;
        float a = dot(d, d);
        float b = dot(p, d);
        float c = dot(p, p) - 1.0;
        float disc = b * b - a * c;
        if (disc < 0) {
            // Misses still return a nearby point for ddx/ddy: the point on the ray closest to the centre, pushed onto
            // the sphere. At the silhouette this is exactly the tangent point, so it's continuous across the edge.
            point = fromHemisphere(normalize(p + max(-b / a, 0.0) * d));
            return false;
        }
        float sqrtD = sqrt(disc);
        float t1 = (-b - sqrtD) / a;
        float t2 = (-b + sqrtD) / a;
        bool v1 = t1 > 0 && p.z + t1 * d.z >= 0;
        bool v2 = t2 > 0 && p.z + t2 * d.z >= 0;
        float t = v1 ? t1 : (v2 ? t2 : max(t1, 0.0));
        point = fromHemisphere(p + t * d);
        return v1 || v2;
    }
}

// Inverse of (x, y, t) -> (x, y, 1) / t. Clamping the height keeps points below the rim finite (t <= 1e4).
HyperbolicPoint fromHemisphere(float3 h) { return HyperbolicPoint(float3(h.xy, 1.0) / max(h.z, 1e-4)); }

bool inRange(float x, float a, float b) { return x >= min(a, b) && x <= max(a, b); }

// Vertical projection onto the upper sheet. Defined for any input (unlike normalizing by sqrt(-<x,x>), which fails
// outside the light cone) and exact for points already on either sheet.
float3 liftToHyperboloid(float3 x) { return float3(x.xy, sqrt(1.0 + dot(x.xy, x.xy))); }
