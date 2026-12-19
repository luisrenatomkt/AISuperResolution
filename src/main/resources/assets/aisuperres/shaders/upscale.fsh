// AI Super Resolution - spatial upscaling fragment shader (GLSL 1.20)
// "#version" and the feature switches BICUBIC / SHARPEN / PRESERVE are prepended by the mod.
//
//  - Default path: 1 hardware bilinear tap.
//  - BICUBIC: optimized Catmull-Rom (5 bilinear taps).
//  - SHARPEN + PRESERVE: contrast adaptive sharpening (RCAS-style, limited lobe, no halos).
//  - SHARPEN without PRESERVE: plain unsharp mask.
//  - PRESERVE: final colour is clamped to the range of the 2x2 source footprint (no ringing/halos).

uniform sampler2D uTex;
uniform vec2 uSrcSize;      // used internal size in texels
uniform vec2 uInvTexSize;   // 1 / allocated texture size
uniform vec2 uStep;         // internal texels covered by one output pixel
uniform float uSharp;       // 0..1

varying vec2 vUV;

// t is in texel units inside the used rectangle; clamped so we never read stale texels.
vec3 fetch(vec2 t) {
    t = clamp(t, vec2(0.5), uSrcSize - vec2(0.5));
    return texture2D(uTex, t * uInvTexSize).rgb;
}

#ifdef BICUBIC
vec3 sampleCubic(vec2 p) {
    vec2 tp1 = floor(p - 0.5) + 0.5;
    vec2 f = p - tp1;
    vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f));
    vec2 w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
    vec2 w2 = f * (0.5 + f * (2.0 - 1.5 * f));
    vec2 w3 = f * f * (-0.5 + 0.5 * f);
    vec2 w12 = w1 + w2;
    vec2 tp12 = tp1 + w2 / w12;
    vec2 tp0 = tp1 - 1.0;
    vec2 tp3 = tp1 + 2.0;

    vec3 c = fetch(vec2(tp12.x, tp0.y)) * (w12.x * w0.y)
           + fetch(vec2(tp0.x, tp12.y)) * (w0.x * w12.y)
           + fetch(vec2(tp12.x, tp12.y)) * (w12.x * w12.y)
           + fetch(vec2(tp3.x, tp12.y)) * (w3.x * w12.y)
           + fetch(vec2(tp12.x, tp3.y)) * (w12.x * w3.y);
    float s = w12.x * w0.y + w0.x * w12.y + w12.x * w12.y + w3.x * w12.y + w12.x * w3.y;
    return c / s;
}
#endif

void main() {
    vec2 p = vUV * uSrcSize;

#ifdef BICUBIC
    vec3 e = sampleCubic(p);
#else
    vec3 e = fetch(p);
#endif

#ifdef SHARPEN
    vec3 b = fetch(p + vec2(0.0, -uStep.y));
    vec3 d = fetch(p + vec2(-uStep.x, 0.0));
    vec3 f = fetch(p + vec2(uStep.x, 0.0));
    vec3 h = fetch(p + vec2(0.0, uStep.y));
#ifdef PRESERVE
    vec3 mn4 = min(min(b, d), min(f, h));
    vec3 mx4 = max(max(b, d), max(f, h));
    vec3 hitMin = min(mn4, e) / max(4.0 * mx4, vec3(0.0001));
    vec3 hitMax = (vec3(1.0) - max(mx4, e)) / min(4.0 * mn4 - vec3(4.0), vec3(-0.0001));
    vec3 lobeRGB = max(-hitMin, hitMax);
    float lobe = max(-0.1875, min(max(lobeRGB.r, max(lobeRGB.g, lobeRGB.b)), 0.0)) * uSharp;
    e = (lobe * (b + d + f + h) + e) / (4.0 * lobe + 1.0);
#else
    e = e + (e - (b + d + f + h) * 0.25) * (uSharp * 1.5);
#endif
#endif

#ifdef PRESERVE
    vec2 tp = floor(p - 0.5) + 0.5;
    vec3 a0 = fetch(tp);
    vec3 a1 = fetch(tp + vec2(1.0, 0.0));
    vec3 a2 = fetch(tp + vec2(0.0, 1.0));
    vec3 a3 = fetch(tp + vec2(1.0, 1.0));
    e = clamp(e, min(min(a0, a1), min(a2, a3)), max(max(a0, a1), max(a2, a3)));
#endif

    gl_FragColor = vec4(clamp(e, 0.0, 1.0), 1.0);
}
