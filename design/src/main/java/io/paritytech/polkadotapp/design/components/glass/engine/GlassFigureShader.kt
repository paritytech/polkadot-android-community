package io.paritytech.polkadotapp.design.components.glass.engine

// One lens whose outline is built from parts melted together. A part is a rounded box, which can be turned,
// hollowed out to leave a wall, and cut straight across, giving discs, bars, slabs, rings and arches; or it
// is a band bent into an arc with round ends. One layer holds one figure.
internal const val GLASS_FIGURE_SHADER = """
const int PARTS = $GLASS_PARTS_MOST;

// 1 when the layer has its figure, 0 when it has nothing to show
uniform float uCount;
// xy: center in pixels, z: pixels per unit, w: angle of the key light
uniform float4 uPlace;
// the inverse of the figure's stretch, row by row
uniform float4 uWarp;
// x: how many parts, y: how far from the middle the outline reaches, z: how far the outline is let out
uniform float4 uFigure;
// x: bend, y: color fringe, z: shadow, w: shine
uniform float4 uOptics;
// x: amount, y: width, z: offset, w: gray of the soft halo around the figure
uniform float4 uHalo;
// rgb: the color standing in for empty pixels, a: strength of the wide rim glow
uniform float4 uFace;
// x: lift, y: shade of the figure's face over empty pixels, z: how hard its edge is, w: the light along it
uniform float4 uTone;
// xy: middle of the part, zw: cosine and sine of its turn
uniform float4 uPartA[PARTS];
// xy: half its width and height, corners included, z: corner radius, w: thickness of wall left when hollow.
// A corner radius below zero makes the part an arc: x is then how far out its middle line runs and y half
// its thickness
uniform float4 uPartB[PARTS];
// xy: the way the cut faces in the part's own space, z: how far from its middle the cut is, w: how far
// apart this part and the ones before it still melt into one. For an arc, xy are the sine and cosine of how
// far round it runs to either side of straight up
uniform float4 uPartC[PARTS];

// x: distance to the outline, negative inside; yz: which way the outline faces. The corner radius must not
// exceed the smaller half size.
float3 roundedBox(float2 p, float2 extent, float corner) {
    float2 side = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    float2 q = abs(p) - extent + float2(corner);
    float2 past = max(q, float2(0.0));
    float far = length(past);
    if (far > 0.0) {
        return float3(far - corner, side * past / far);
    }
    if (q.x > q.y) {
        return float3(q.x - corner, side.x, 0.0);
    }
    return float3(q.y - corner, 0.0, side.y);
}

// Leaves a wall this thick inside the outline. A wall of twice the smaller half size or more is solid.
float3 hollow(float3 s, float wall) {
    float hole = -s.x - wall;
    return hole > s.x ? float3(hole, -s.yz) : s;
}

// Keeps the side the cut faces away from.
float3 cut(float3 s, float2 p, float3 line) {
    float beyond = dot(p, line.xy) - line.z;
    return beyond > s.x ? float3(beyond, line.xy) : s;
}

// A band `thick` to either side of a middle line `radius` out, with a round end where the line stops.
float3 arc(float2 p, float radius, float thick, float2 sweep) {
    float side = p.x < 0.0 ? -1.0 : 1.0;
    float2 q = float2(abs(p.x), -p.y);
    if (sweep.y * q.x > sweep.x * q.y) {
        float2 past = q - sweep * radius;
        float far = max(length(past), 0.0001);
        return float3(far - thick, side * past.x / far, -past.y / far);
    }
    float far = max(length(q), 0.0001);
    float facing = far < radius ? -1.0 : 1.0;
    return float3(abs(far - radius) - thick, facing * side * q.x / far, -facing * q.y / far);
}

float3 part(float2 p, float4 a, float4 b, float4 c) {
    float2 o = p - a.xy;
    float2 l = float2(a.z * o.x + a.w * o.y, a.z * o.y - a.w * o.x);
    float3 s;
    if (b.z < 0.0) {
        s = arc(l, b.x, b.y, c.xy);
    } else {
        s = cut(hollow(roundedBox(l, b.xy, b.z), b.w), l, c.xyz);
    }
    return float3(s.x, a.z * s.y - a.w * s.z, a.w * s.y + a.z * s.z);
}

float3 field(float2 p) {
    float3 result = part(p, uPartA[0], uPartB[0], uPartC[0]);
    for (int i = 1; i < PARTS; i++) {
        if (float(i) >= uFigure.x) {
            break;
        }
        // A part farther off than it can melt from leaves the outline as it is, so it is not worked out.
        float4 size = uPartB[i];
        float around = size.z < 0.0 ? size.x + size.y : length(size.xy);
        if (length(p - uPartA[i].xy) - around >= result.x + uPartC[i].w) {
            continue;
        }
        result = melt(result, part(p, uPartA[i], uPartB[i], uPartC[i]), uPartC[i].w);
    }
    result.x -= uFigure.z;
    return result;
}

half4 main(float2 frag) {
    float4 base = float4(uSource.eval(frag));
    if (uCount < 1.0) {
        return half4(base);
    }
    float2 q = (frag - uPlace.xy) / uPlace.z;
    float2 p = float2(dot(uWarp.xy, q), dot(uWarp.zw, q));
    if (isClear(p, uFigure.y, uHalo.x)) {
        return half4(base);
    }
    float3 surface = field(p);
    if (surface.x > REACH) {
        return half4(base);
    }
    float ring = field(p + float2(0.0, -SHADOW_DROP)).x;
    float4 layer = shade(frag, base, uPlace, uWarp, surface, ring, uOptics, uHalo, uFace, uTone, stageFade(frag));
    return half4(layer + base * (1.0 - layer.a));
}
"""
