#version 300 es
// The outline wallpaper transition: the new picture's subject first, in one of four styles, then
// the rest by one of five reveals, over the old picture. Driven by `progress` 0..1 over 3 s.
// Ported from Velumeron's quickshell/wallpaper/shaders/slot.frag (mode 5), which follows
// WallpaperFx by Diego Malagrida (pocket-dots, GPL-3.0). Maps: launcher/outline/TransitionMaps.kt.
// Both pictures and the maps are fitted to the surface already: picture uv = map uv = screen uv.
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uOld;
uniform sampler2D uNew;
uniform sampler2D uField;   // R line order, G depth inside, B signed distance
uniform sampler2D uOrder;   // the outside's arrival, 16 bits in G (high) and B (low)
uniform float progress;
uniform float sw;           // the surface, px
uniform float sh;
uniform float fw;           // the maps, texels
uniform float fh;
uniform float lineW;        // the line's width, px
uniform float sdRange;      // the field's B spans +-sdRange map px
uniform vec3  ink;          // the line's colour
uniform vec2  subject;      // the subject's centre of mass, uv
uniform float style;        // how the subject arrives (see outline())
uniform float reveal;       // how the rest follows (see arrival())

const float CELL = 4.0;     // px: fronts eat through in crisp cells

vec4 pic(vec2 uv) { return texture(uNew, uv); }
float ease(float x) { x = clamp(x, 0.0, 1.0); return x * x * (3.0 - 2.0 * x); }
vec2 cam(vec2 uv, float zoom) { return 0.5 + (uv - 0.5) / zoom; }

// The 16-bit order, interpolated by hand: the sampler's filter would blend the two bytes apart.
float orderAt(vec2 texel) {
    texel = clamp(texel, vec2(0.0), vec2(fw, fh) - 1.0);
    vec4 o = texture(uOrder, (texel + 0.5) / vec2(fw, fh));
    return (floor(o.g * 255.0 + 0.5) * 256.0 + floor(o.b * 255.0 + 0.5)) / 65535.0;
}
float orderSmooth(vec2 muv) {
    vec2 p = muv * vec2(fw, fh) - 0.5;
    vec2 i = floor(p), f = p - i;
    return mix(mix(orderAt(i), orderAt(i + vec2(1.0, 0.0)), f.x),
               mix(orderAt(i + vec2(0.0, 1.0)), orderAt(i + vec2(1.0, 1.0)), f.x), f.y);
}

float hash(vec2 q) { return fract(sin(dot(q, vec2(127.1, 311.7))) * 43758.5453); }
vec4 over(vec4 top, vec4 under) { return top + under * (1.0 - top.a); }
vec4 backOff(vec4 c, float amount) { return c + vec4(0.0, 0.0, 0.0, amount) * (1.0 - c.a); }

//   0 outward   the order map: from the subject to the edges, roughened
//   1 radial    a clock hand once around the subject, from twelve
//   2 iris      a circle opening from the subject to the farthest corner
//   3 sweep     a slanted edge across the screen, from the subject's side
//   4 dissolve  scattered cells, those near the subject first
float arrival(vec2 m, float z) {
    vec2 q = cam(m, z);
    float noise = orderSmooth(q);
    if (reveal < 0.5) return noise;
    vec2 asp = vec2(fw / max(fh, 1.0), 1.0);
    vec2 d = (q - subject) * asp;
    float dmax = length(max(subject, 1.0 - subject) * asp);
    if (reveal < 1.5) {
        float ang = length(d) < 1e-5 ? 0.0 : atan(d.x, -d.y);
        return clamp(fract(ang / 6.2831853 + 1.0) * 0.94 + noise * 0.06, 0.0, 1.0);
    }
    if (reveal < 2.5) return clamp(length(d) / dmax * 0.95 + noise * 0.05, 0.0, 1.0);
    if (reveal < 3.5) {
        float x = subject.x < 0.5 ? q.x : 1.0 - q.x;
        return clamp(((x + 0.18 * (q.y - 0.5)) / 1.18 + 0.09) * 0.95 + noise * 0.05, 0.0, 1.0);
    }
    return clamp(hash(floor(m * vec2(sw, sh) / 14.0)) * 0.7 + length(d) / dmax * 0.3, 0.0, 1.0);
}

//   0 pen         two pens trace it, it fills in crisp cells from its edge
//   1 cut-out     it lifts in whole over the dimmed old picture, ringed by its line
//   2 ink         the pen draws, ink floods inward with a wet edge in the line colour
//   3 silhouette  a flat silhouette in the line colour develops into the picture
vec4 outline(vec2 uv) {
    float p = progress;
    bool cut = style > 0.5 && style < 1.5;
    float zSubject = 1.0 + (cut ? 0.05 : 0.03) * (1.0 - ease(cut ? p / 0.5 : p));
    float zRest = 1.0 + 0.015 * (1.0 - ease(p));

    vec4 f = texture(uField, cam(uv, zSubject));
    float sdPx = (f.b * 2.0 - 1.0) * sdRange * sw * zSubject / fw;
    float sdStep = max(fwidth(sdPx), 1e-3);
    float inside = clamp(0.5 - sdPx / sdStep, 0.0, 1.0);
    float core = clamp(0.5 - (abs(sdPx) - lineW * 0.5) / sdStep, 0.0, 1.0);
    vec2 grid = vec2(sw, sh) / CELL;
    vec2 cellUv = (floor(uv * grid) + 0.5) / grid;
    vec4 c;

    if (style < 0.5) {
        float tIn = ease((p - 0.42) / 0.26) * 1.02 - 0.01;
        float inA = texture(uField, cam(cellUv, zSubject)).g <= tIn ? 1.0 : 0.0;
        float tOut = ease((p - 0.55) / 0.43) * 1.02 - 0.01;
        float outA = arrival(cellUv, zRest) <= tOut ? 1.0 : 0.0;
        c = mix(pic(cam(uv, zRest)) * outA, pic(cam(uv, zSubject)) * inA, inside);
        c = backOff(c, 0.35 * ease(p / 0.12) * (1.0 - ease((p - 0.8) / 0.2)));
        float drawn = clamp((p - 0.02) / 0.40, 0.0, 1.0);
        float fade = 1.0 - ease((p - 0.62) / 0.22);
        if (f.r > 0.0 && f.r <= drawn && fade > 0.0) c = mix(c, vec4(ink, 1.0), core * fade);
    } else if (cut) {
        vec4 subj = pic(cam(uv, zSubject)) * ease((p - 0.04) / 0.26) * inside;
        // Ends a full soft edge past the last point (1.05 - 1 > 0.035), so nothing stays part-covered.
        float tOut = ease((p - 0.40) / 0.56) * 1.08 - 0.03;
        float wA = clamp((tOut - arrival(uv, zRest)) / 0.035, 0.0, 1.0);
        c = over(subj, pic(cam(uv, zRest)) * wA);
        c = backOff(c, 0.42 * ease(p / 0.15) * (1.0 - ease((p - 0.8) / 0.2)));
        float lineA = ease((p - 0.04) / 0.20) * (1.0 - ease((p - 0.45) / 0.22));
        c = mix(c, vec4(ink, 1.0), core * lineA);
    } else if (style < 2.5) {
        // Each front ends past its wet edge everywhere (1.20 - depth >= 0.20 > 0.14): ending at
        // 1.04 - depth left the deepest, last-filled pixels ink-tinted and part transparent, a
        // bright patch inside the subject until the change was over (fixed the same in Velumeron).
        float front = ease((p - 0.18) / 0.42) * 1.24 - 0.04 - f.g;
        vec4 s = pic(cam(uv, zSubject));
        s.rgb = mix(s.rgb, ink, (1.0 - smoothstep(0.0, 0.14, front)) * 0.85);
        float front2 = ease((p - 0.36) / 0.60) * 1.18 - 0.04 - arrival(uv, zRest);
        vec4 w = pic(cam(uv, zRest));
        w.rgb = mix(w.rgb, ink, (1.0 - smoothstep(0.0, 0.10, front2)) * 0.55);
        c = mix(w * clamp(front2 / 0.04, 0.0, 1.0), s * clamp(front / 0.05, 0.0, 1.0), inside);
        c = backOff(c, 0.30 * ease(p / 0.12) * (1.0 - ease((p - 0.8) / 0.2)));
        float drawn = clamp((p - 0.02) / 0.30, 0.0, 1.0);
        float fade = 1.0 - ease((p - 0.55) / 0.25);
        if (f.r > 0.0 && f.r <= drawn && fade > 0.0) c = mix(c, vec4(ink, 1.0), core * fade);
    } else {
        float develop = ease((p - 0.28) / 0.32);
        vec4 subj = vec4(mix(ink, pic(cam(uv, zSubject)).rgb, develop), 1.0) * ease((p - 0.03) / 0.20) * inside;
        float tOut = ease((p - 0.50) / 0.47) * 1.02 - 0.01;
        float outA = arrival(cellUv, zRest) <= tOut ? 1.0 : 0.0;
        c = over(subj, pic(cam(uv, zRest)) * outA);
        c = backOff(c, 0.45 * ease(p / 0.12) * (1.0 - ease((p - 0.8) / 0.2)));
    }
    return c;
}

void main() {
    // Premultiplied over the old picture, which is where nothing has arrived yet.
    fragColor = over(outline(vUv), texture(uOld, vUv));
}
