package io.paritytech.polkadotapp.design.components.glass.engine

// Round lenses: each is a circle with four more melted into its outline, which drift to make it wobble, and
// one further circle for reaching out to another lens. One layer holds up to LENSES of them.
internal const val GLASS_ORBS_SHADER = """
uniform float uCount;

// xy: center in pixels, z: pixels per unit, w: angle of the key light
uniform float4 uPlace[LENSES];
// the inverse of the lens's stretch, row by row
uniform float4 uWarp[LENSES];
// x: radius, y: how far apart two outlines still melt into one
uniform float4 uBody[LENSES];
// xy: offset, z: radius of a circle melted into the outline; a radius of zero is no circle
uniform float4 uLobeA[LENSES];
uniform float4 uLobeB[LENSES];
uniform float4 uLobeC[LENSES];
uniform float4 uLobeD[LENSES];
// one more circle, with its own melting distance in w: a lens reaching out to another
uniform float4 uGuest[LENSES];
// x: bend, y: color fringe, z: shadow, w: shine
uniform float4 uOptics[LENSES];
// x: amount, y: width, z: offset, w: gray of the soft halo around the lens
uniform float4 uHalo[LENSES];
// rgb: the color standing in for empty pixels, a: strength of the wide rim glow
uniform float4 uFace[LENSES];
// x: lift, y: shade of the lens's face over empty pixels, z: how hard its edge is, w: the light along it
uniform float4 uTone[LENSES];

float3 circle(float2 p, float2 center, float radius) {
    float2 offset = p - center;
    float len = length(offset);
    return float3(len - radius, offset / max(len, 0.0001));
}

// x: distance to the outline, negative inside; yz: which way the outline faces.
float3 field(float2 p, float4 body, float4 la, float4 lb, float4 lc, float4 ld, float4 guest) {
    float3 result = circle(p, float2(0.0), body.x);
    if (la.z > 0.0) {
        result = melt(result, circle(p, la.xy, la.z), body.y);
    }
    if (lb.z > 0.0) {
        result = melt(result, circle(p, lb.xy, lb.z), body.y);
    }
    if (lc.z > 0.0) {
        result = melt(result, circle(p, lc.xy, lc.z), body.y);
    }
    if (ld.z > 0.0) {
        result = melt(result, circle(p, ld.xy, ld.z), body.y);
    }
    if (guest.z > 0.0) {
        result = melt(result, circle(p, guest.xy, guest.z), guest.w);
    }
    return result;
}

float4 orb(
    float2 frag, float4 base, float4 place, float4 warp, float4 body,
    float4 la, float4 lb, float4 lc, float4 ld, float4 guest, float4 optics, float4 halo, float4 face, float4 tone,
    float fade
) {
    float2 q = (frag - place.xy) / place.z;
    float2 p = float2(dot(warp.xy, q), dot(warp.zw, q));
    // The melted circles drift at most 40 along each axis, so this is everything the lens can touch.
    float bound = body.x + 60.0;
    if (guest.z > 0.0) {
        bound = max(bound, length(guest.xy) + guest.z);
    }
    if (isClear(p, bound, halo.x)) {
        return float4(0.0);
    }
    float3 surface = field(p, body, la, lb, lc, ld, guest);
    if (surface.x > REACH) {
        return float4(0.0);
    }
    float ring = field(p + float2(0.0, -SHADOW_DROP), body, la, lb, lc, ld, guest).x;
    return shade(frag, base, place, warp, surface, ring, optics, halo, face, tone, fade);
}

half4 main(float2 frag) {
    float4 base = float4(uSource.eval(frag));
    float4 result = base;
    float fade = stageFade(frag);
    for (int i = 0; i < LENSES; i++) {
        if (float(i) >= uCount) {
            break;
        }
        float4 layer = orb(
            frag, base, uPlace[i], uWarp[i], uBody[i], uLobeA[i], uLobeB[i], uLobeC[i], uLobeD[i], uGuest[i],
            uOptics[i], uHalo[i], uFace[i], uTone[i], fade
        );
        result = layer + result * (1.0 - layer.a);
    }
    return half4(result);
}
"""
