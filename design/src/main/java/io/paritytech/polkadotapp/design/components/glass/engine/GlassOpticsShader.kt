package io.paritytech.polkadotapp.design.components.glass.engine

// Elastic glass over whatever the layer holds. A lens bends the pixels beneath its rim, splits them into
// colors along the edge, and adds its own shadow and highlights. It is a flat, screen-space approximation:
// there is no ray and no solid, only a distance to the lens's outline.
//
// The optics are ported from Glassen's `orb.h`, restated for AGSL: the edge width comes from the lens's own
// scale because AGSL has no derivatives. Distances are in Glassen's units, where a round lens at rest is 300
// in radius, so its constants carry over unchanged. Y runs down the screen.
//
// This is the half every kind of lens shares. `const int LENSES = n;` goes before it and one of the outline
// texts after it, which supply the outline and `main`.
internal const val GLASS_OPTICS_SHADER = """
uniform shader uSource;
// xy: size of the layer in pixels, z: how far in from its edge a lens's halo and shadow fade out, w: pixels
// to a dp
uniform float4 uStage;

const float REACH = 400.0;
// How far below the outline the crescent of shadow is taken from.
const float SHADOW_DROP = 200.0;
// Farther than this from where the crescent is taken, there is none of it.
const float SHADOW_REACH = 153.0;
// How far out from its outline a lens shades what is around it.
const float RIM_SHADE = 100.0;
// How far in from the outline the line of light along it reaches, in dp.
const float EDGE_LINE = 2.2;

// Two outlines melt together more the more their edges face each other.
float3 melt(float3 a, float3 b, float reach) {
    float k = reach * clamp(0.5 - 0.5 * dot(a.yz, b.yz), 0.0, 1.0);
    if (k < 0.0001) {
        return b.x < a.x ? b : a;
    }
    float h = clamp(0.5 + 0.5 * (a.x - b.x) / k, 0.0, 1.0);
    float3 joined = mix(a, b, h);
    joined.x -= k * h * (1.0 - h);
    return joined;
}

// A quarter circle: all of the effect at the edge, none once `height` deep.
float profile(float depth, float height) {
    float t = clamp(depth / height, 0.0, 1.0);
    return 1.0 - sqrt(t * (2.0 - t));
}

float4 spectrum(float2 at, float2 spread, float3 fill) {
    float3 color = float3(0.0);
    float alpha = 0.0;
    for (int i = 0; i < 7; i++) {
        float wavelength = 1.0 - float(i) / 3.0;
        float4 texel = float4(uSource.eval(at + spread * wavelength));
        float3 rgb = texel.rgb + fill * (1.0 - texel.a);
        color += rgb * float3(max(wavelength, 0.0) * 0.5, (1.0 - abs(wavelength)) / 3.0, max(-wavelength, 0.0) * 0.5);
        alpha += texel.a / 7.0;
    }
    return float4(color, alpha);
}

float gaussianTail(float x) {
    x = clamp(x, -2.0, 2.0);
    float q = x * x;
    return (((0.0029544830322265625 * q - 0.034454345703125) * q + 0.168212890625) * q - 0.560546875) * x + 0.5;
}

float highlight(float d, float aa, float2 normal, float2 direction, float height, float spread, float amount, float taper) {
    float depth = -d;
    float falloff = mix(depth < height ? 1.0 : 0.0, 1.0 - clamp(depth / height, 0.0, 1.0), taper);
    float band = clamp(0.5 + depth / aa, 0.0, 1.0) * clamp(0.5 + (height - depth) / aa, 0.0, 1.0);
    float angular = clamp((dot(normal, direction) - cos(spread)) / (1.0 - cos(spread)), 0.0, 1.0);
    float h = falloff * band * angular;
    return h / (1.0 + (1.0 / amount - 2.0) * (1.0 - h));
}

// A line along the inside of the outline, at its brightest on the outline and gone `width` in.
float edgeLine(float depth, float width, float aa) {
    float fade = clamp(1.0 - depth / max(width, 0.0001), 0.0, 1.0);
    return clamp(0.5 + depth / aa, 0.0, 1.0) * fade * fade;
}

// What one lens adds on top of the layer at this pixel, premultiplied. `surface` is the outline at this
// pixel (x: distance, negative inside; yz: which way it faces) and `ring` the distance SHADOW_DROP above.
float4 shade(
    float2 frag, float4 base, float4 place, float4 warp, float3 surface, float ring,
    float4 optics, float4 halo, float4 face, float4 tone, float fade
) {
    float d = surface.x;
    float2 normal = surface.yz / max(length(surface.yz), 0.0001);
    float aa = max(length(float2(dot(warp.xz, normal), dot(warp.yw, normal))) / place.z, 0.0001);
    float inside = clamp(0.5 - d / aa, 0.0, 1.0);
    // A hard edge is the same rim with less of it: everything the rim does happens nearer the outline.
    float rim = max(1.0 - tone.z, 0.05);
    float4 stretch = float4(warp.w, -warp.y, -warp.z, warp.x) / (warp.x * warp.w - warp.y * warp.z);

    float3 under = base.rgb + face.rgb * (1.0 - base.a);
    float3 color = mix(under, float3(halo.w), halo.x * gaussianTail((d - halo.z) / halo.y));
    float open = 1.0;
    if (inside > 0.0) {
        float depth = max(-d, 0.0);
        float2 bend = normal * (-optics.x * profile(depth, 100.0 * rim));
        float2 fringe = float2(normal.y, normal.x) * (optics.y * profile(depth - 50.0 * rim, 300.0 * rim));
        float4 scene = spectrum(
            frag + float2(dot(stretch.xy, bend), dot(stretch.zw, bend)) * place.z,
            float2(dot(stretch.xy, fringe), dot(stretch.zw, fringe)) * place.z,
            face.rgb
        );
        float luminance = dot(scene.rgb, float3(0.2126, 0.7152, 0.0722));
        // The face's lift and shade fall on empty pixels, not on artwork seen through the lens.
        scene.rgb += float3(tone.x - tone.y * luminance) * (1.0 - scene.a);
        open = 1.0 - inside * scene.a;
        color = mix(color, scene.rgb, inside);
    }

    float shadow = optics.z * clamp(
        gaussianTail(ring / 54.0 * 0.70710659) - gaussianTail((ring + 60.0) / 54.0 * 0.70710659), 0.0, 1.0
    );
    // The band of shadow a rolled rim casts across its own face has no place on a flat one.
    color *= 1.0 - shadow * open * mix(1.0, rim * rim, inside);

    // The bevel, the highlights and the line of light lie along the inside of the outline and nowhere else:
    // not outside the lens, where only its halo and shadow fall, and not deep within it. Each is left out
    // where it comes to nothing, so the picture stays as it was. `deep` is the depth with room for the
    // edge's softness taken off.
    float2 key = float2(sin(place.w), -cos(place.w));
    float deep = -d - aa;
    if (inside > 0.0 && deep < 54.0 * rim) {
        float2 side = float2(key.y, -key.x);
        float bevel = highlight(d, aa, normal, side, 54.0 * rim, 2.0944, 0.02, 0.75)
            + highlight(d, aa, normal, -side, 54.0 * rim, 2.0944, 0.02, 0.75);
        color *= float3(1.0) - 0.8 * bevel * (float3(3.0) - 2.0 * color);
    }
    color *= 1.0 - 0.01 * (1.0 - clamp(d / RIM_SHADE, 0.0, 1.0)) * open;
    if (inside > 0.0) {
        if (deep < max(108.0 * rim, 6.0)) {
            float sharp = 0.0;
            if (deep < 6.0) {
                sharp = highlight(d, aa, normal, key, 6.0, 1.0472, 0.08, 1.0)
                    + highlight(d, aa, normal, -key, 6.0, 1.0472, 0.08, 1.0);
            }
            float wide = highlight(d, aa, normal, key, 108.0 * rim, 2.0944, face.a, 1.0)
                + highlight(d, aa, normal, -key, 108.0 * rim, 2.0944, face.a, 1.0);
            color += float3(optics.w * (sharp + wide - sharp * wide));
        }

        // Glass with nothing in it is shown against the dark by its outline: a line of light all the way
        // round, strongest where the edge faces the light or faces away from it, and split a little into
        // its colors with the blue of it outermost.
        float thin = aa * uStage.w * EDGE_LINE;
        if (tone.w > 0.0 && deep < 1.5 * thin) {
            float3 line = float3(
                edgeLine(-d - 0.5 * thin, thin, aa), edgeLine(-d - 0.25 * thin, thin, aa), edgeLine(-d, thin, aa)
            );
            color += tone.w * (0.45 + 0.55 * abs(dot(normal, key))) * line;
        }
    }

    // Only as opaque as it takes to turn what was underneath into this color, so the lens's shadow and
    // glow lie over the layer like any other paint. Well inside the outline that is wholly opaque.
    color = clamp(color, float3(0.0), float3(1.0));
    float alpha = inside;
    if (inside < 1.0) {
        float3 change = max(
            (under - color) / max(under, float3(0.00001)),
            (color - under) / max(float3(1.0) - under, float3(0.00001))
        );
        alpha = max(inside, clamp(max(change.r, max(change.g, change.b)), 0.0, 1.0));
    }
    return float4(color - under * (1.0 - alpha), alpha) * mix(fade, 1.0, inside);
}

// True where a lens whose outline lies within `bound` of its middle cannot show: beyond its reach, or, when
// it has no halo, beyond both the shade round its rim and the shadow it drops.
bool isClear(float2 p, float bound, float halo) {
    float away = length(p) - bound;
    if (away > REACH) {
        return true;
    }
    return halo == 0.0 && away >= RIM_SHADE && length(p + float2(0.0, -SHADOW_DROP)) - bound >= SHADOW_REACH;
}

// What a lens casts around itself would otherwise stop dead at the edge of the layer.
float stageFade(float2 frag) {
    float2 toEdge = min(frag, uStage.xy - frag);
    float fade = clamp(min(toEdge.x, toEdge.y) / max(uStage.z, 1.0), 0.0, 1.0);
    return fade * fade * (3.0 - 2.0 * fade);
}
"""
