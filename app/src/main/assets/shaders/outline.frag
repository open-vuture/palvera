#version 300 es
// The outline transition after Velumeron's slot.frag mode 5 and WallpaperFx by Diego Malagrida (pocket-dots, GPL-3.0).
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

// The four Sketch mechanics (styles 4-7), in px of a 1080 px tall screen so grain and rips keep their size.
const vec3 PAPER = vec3(0.94, 0.925, 0.89);   // a torn edge's paper fibre
float S_;          // screen height / 1080
vec2  aspS_;       // screen aspect, (w / h, 1)
vec2  subjS_;      // the subject's centre in SCREEN uv

float vnoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}
// 0 at twelve o'clock, clockwise to 1.
float angle01(vec2 d) { return length(d) < 1e-5 ? 0.0 : fract(atan(d.x, -d.y) / 6.2831853 + 1.0); }
vec4 inked(vec4 c, float a) { return mix(c, vec4(ink, 1.0), clamp(a, 0.0, 1.0)); }
vec4 oldAt(vec2 uv) { return texture(uOld, clamp(uv, 0.0, 1.0)); }
// Signed distance to the outline at a screen uv, screen px (negative inside).
float sdAt(vec2 suv) { return (texture(uField, clamp(suv, 0.0, 1.0)).b * 2.0 - 1.0) * sdRange * sw / fw; }
float jagPx(vec2 spx) { return (vnoise(spx / 7.0) - 0.5) * 7.0 + (vnoise(spx / 2.3) - 0.5) * 2.5; }

// Dust: when each 3 px grain of the old picture lets go, the subject from its edge in, then outward.
float releaseAt(vec2 u) {
    u = clamp(u, 0.0, 1.0);
    vec4 ff = texture(uField, u);
    float h = hash(floor(u * vec2(sw, sh) / S_ / 3.0));
    if (ff.b < 0.5) return 0.04 + ff.g * 0.20 + h * 0.06;
    return 0.30 + orderSmooth(u) * 0.44 + h * 0.06;   // last by 0.80: gone by 1
}
vec2 flight(vec2 u, float e) {
    vec2 d = (u - subjS_) * aspS_;
    vec2 dir = d / max(length(d), 1e-4);
    vec2 n = vec2(vnoise(u * 9.0), vnoise(u * 9.0 + 4.7)) - 0.5;
    return (dir * e * e * 1.4 + vec2(0.0, -e * 0.30) + n * e * 0.25) / aspS_;
}
// Tear: piece i (of seven, clockwise from twelve) comes loose; its rip lines wobble +-5 px.
float pieceE(int i, float p) { int k = int(mod(float(i + 7), 7.0)); return ease((p - (0.42 + float(k) * 0.05)) / 0.26); }
float tearJag(int i, float spn) {
    return (vnoise(vec2(spn / 9.0, mod(float(i + 7), 7.0) * 7.1)) - 0.5) * 10.0 / max(spn, 20.0) / 6.2831853;
}
// The cut-out's screen uv for a screen point q (aspect space), while it drops away (`eF` 0..1).
vec2 flapSource(vec2 q, vec2 sc, float eF) {
    float sF = 1.0 - 0.18 * eF, rot = eF * 0.3;
    vec2 rq = q - sc - vec2(0.03 * eF, eF * eF * 0.55);
    float cs = cos(-rot), sn = sin(-rot);
    return ((vec2(cs * rq.x - sn * rq.y, sn * rq.x + cs * rq.y) / sF) + sc) / aspS_;
}

vec4 wipeMech(vec2 uv, float p, float S, vec2 pn) {
    {
        // Chalk fog on the old picture; a wet sponge wipes the subject in rows, then the rest in six sweeps.
        vec4 f = texture(uField, uv);
        float sdPx = (f.b * 2.0 - 1.0) * sdRange * sw / fw;
        float sdStep = max(fwidth(sdPx), 1e-3);
        bool sub = sdPx / sdStep < 0.0;
        float grain = hash(floor(pn / 1.5));
        float fog = 0.55 * ease(p / 0.14) * (0.7 + 0.3 * grain);
        vec2 sc = subjS_ * vec2(sw, sh) / S;
        float yS = pn.y - (sc.y - 330.0) + 9.0 * sin(pn.x / 70.0);
        float rowS = floor(yS / 55.0);
        float xS = (pn.x - (sc.x - 560.0)) / 1120.0;
        xS = mod(rowS, 2.0) < 0.5 ? xS : 1.0 - xS;
        float ordS = (clamp(rowS, 0.0, 11.0) + clamp(xS + (vnoise(pn / 9.0) - 0.5) * 0.05, 0.0, 1.0)) / 12.0;
        float tS = ease((p - 0.08) / 0.38) * 1.16 - 0.03;
        float yR = pn.y + 28.0 * sin(pn.x / 170.0 + floor(pn.y / 180.0) * 1.7);
        float rowR = floor(yR / 180.0);
        float xR = pn.x / (sw / S);
        xR = mod(rowR, 2.0) < 0.5 ? xR : 1.0 - xR;
        float ordR = (clamp(rowR, 0.0, 5.0) + clamp(xR + (vnoise(pn / 11.0) - 0.5) * 0.035, 0.0, 1.0)) / 6.0;
        float tR = ease((p - 0.44) / 0.52) * 1.14 - 0.02;
        float o = sub ? ordS : ordR, t = sub ? tS : tR;
        if (o <= t) {
            float dry = clamp((t - o) / (sub ? 0.12 : 0.09), 0.0, 1.0);
            vec4 n = pic(uv);
            float streak = 0.9 + 0.1 * sin((sub ? yS : yR) * 1.1 + vnoise(pn / 25.0) * 4.0);
            n.rgb *= mix(0.58 * streak, 1.0, ease(dry));
            return n;
        }
        float front = step(t, o) * step(o, t + 0.014) * step(0.0, t);
        return inked(vec4(ink, 1.0) * fog, front * 0.6 * step(grain, 0.55));
    }
}

vec4 contoursMech(vec2 uv, float p, float S, vec2 pn) {
    {
        // Height lines close in on the subject band by band; then rough rings sweep round the rest.
        vec2 q = uv;
        vec4 f = texture(uField, q);
        float sdPx = (f.b * 2.0 - 1.0) * sdRange * sw / fw;
        float sdStep = max(fwidth(sdPx), 1e-3);
        float inside = clamp(0.5 - sdPx / sdStep, 0.0, 1.0);
        float core = clamp(0.5 - (abs(sdPx) - lineW * 0.5) / sdStep, 0.0, 1.0);
        float gk = f.g * 9.0, om = orderSmooth(q) * 12.0;
        float gkStep = max(fwidth(gk), 1e-4), omStep = max(fwidth(om), 1e-4);
        float kn = floor(gk + 0.5), kIn = floor(gk);
        float dIn = abs(fract(gk + 0.5) - 0.5) / gkStep;
        float lineIn = (1.0 - smoothstep(lineW * 0.45, lineW * 0.45 + 1.0, dIn)) * step(0.5, kn) * inside;
        float aIn = ease((p - (0.10 + kn * 0.03)) / 0.05);
        float fillIn = step(0.16 + (kIn + 1.0) * 0.03, p);
        float jn = floor(om + 0.5), jIn = floor(om);
        float dOut = abs(fract(om + 0.5) - 0.5) / omStep;
        float ang = angle01((q - subject) * vec2(fw / max(fh, 1.0), 1.0));
        float lineOut = (1.0 - smoothstep(lineW * 0.45, lineW * 0.45 + 1.0, dOut)) * step(0.5, jn) * (1.0 - inside)
                        * step(ang, (p - (0.34 + jn * 0.042)) / 0.07);
        float fillOut = step(0.34 + (jIn + 1.0) * 0.042 + 0.05, p);
        vec4 n = pic(uv);
        vec4 c = mix(n * fillOut, n * fillIn, inside);
        c = backOff(c, 0.42 * ease(p / 0.10) * (1.0 - ease((p - 0.82) / 0.18)));
        float fade = 1.0 - ease((p - 0.80) / 0.18);
        c = inked(c, (lineIn * aIn + lineOut) * fade * 0.9);
        if (f.r > 0.0 && f.r <= clamp((p - 0.02) / 0.10, 0.0, 1.0)) c = inked(c, core * fade);
        return c;
    }
}

vec4 dustMech(vec2 uv, float p, float S, vec2 pn) {
    {
        // The old picture crumbles into grains that blow away from the subject, the subject first.
        float rHere = releaseAt(uv);
        vec4 c;
        if (p < rHere) {
            vec2 cg = fract(pn / 3.0);
            float crack = step(rHere - 0.035, p) * (1.0 - step(0.18, min(min(cg.x, cg.y), min(1.0 - cg.x, 1.0 - cg.y))));
            c = vec4(0.0, 0.0, 0.0, 0.45 * crack * 0.8);
        } else c = pic(uv);
        // The grain that has flown to this pixel: where it came from, by fixed-point iteration.
        vec2 s = uv;
        for (int i = 0; i < 3; i++) s = uv - flight(s, max(p - releaseAt(s), 0.0));
        float e = p - releaseAt(s);
        if (e > 0.0 && e < 0.2 && distance(s, uv) > 0.5 / sh) {
            vec2 gc = s * vec2(sw, sh) / S / 3.0;
            float dotA = (1.0 - smoothstep(0.28, 0.42, length(fract(gc) - 0.5))) * step(hash(floor(gc) + 3.1), 0.55);
            vec4 dust = vec4(mix(oldAt(s).rgb, ink, 0.35 + 0.5 * e / 0.2), 1.0);
            c = mix(c, dust, dotA * (1.0 - e / 0.2));
        }
        return c;
    }
}

vec4 tearMech(vec2 uv, float p, float S, vec2 pn) {
    // The old sheet rips along the outline, the cut-out drops, then seven pieces fall clockwise from twelve.
    vec2 q = uv * aspS_, sc = subjS_ * aspS_;
    float rimSheet = max(2.0, 3.5 * S), rimFlap = max(1.0, 1.6 * S);
    float ripped = clamp((p - 0.03) / 0.26, 0.0, 1.0);
    float eF = ease((p - 0.30) / 0.30);
    vec4 top = vec4(0.0);
    if (eF > 0.0) {
        vec2 su = flapSource(q, sc, eF);
        vec2 spx = su * vec2(sw, sh) / S;
        float sdS = sdAt(su) + jagPx(spx) * S;
        float rip = texture(uField, clamp(su, 0.0, 1.0)).r;
        float a = (1.0 - smoothstep(-0.5, 0.5, sdS)) * (1.0 - smoothstep(0.55, 1.0, eF));
        if (a > 0.0 && all(greaterThanEqual(su, vec2(0.0))) && all(lessThanEqual(su, vec2(1.0)))) {
            vec3 col = oldAt(su).rgb;
            if (rip > 0.0 && rip <= ripped && sdS > -rimFlap) col = PAPER * (0.9 + 0.1 * hash(floor(spx)));
            top = vec4(col * (1.0 - 0.15 * eF), 1.0) * a;
        }
    }
    for (int k = 0; k < 7; k++) {
        if (top.a > 0.99) break;
        float e = pieceE(k, p);
        if (e <= 0.0) continue;                      // still in place: drawn below as the sheet
        float a0 = (float(k) + 0.5) / 7.0 * 6.2831853;
        vec2 b = vec2(sin(a0), -cos(a0));
        float rot = e * 0.5 * (hash(vec2(float(k), 3.0)) - 0.5);
        vec2 piv = sc + b * 0.35;
        vec2 rq = q - piv - (b * e * e * 0.55 + vec2(0.0, e * e * 0.5));
        float cs = cos(-rot), sn = sin(-rot);
        vec2 sq = vec2(cs * rq.x - sn * rq.y, sn * rq.x + cs * rq.y) + piv;
        vec2 su = sq / aspS_;
        if (su.x < 0.0 || su.y < 0.0 || su.x > 1.0 || su.y > 1.0) continue;
        vec2 d = sq - sc;
        float spn = length(d) * sh / S;
        float aLo = float(k) / 7.0 + tearJag(k, spn), aHi = float(k + 1) / 7.0 + tearJag(k + 1, spn);
        float x = fract(angle01(d) - aLo + 1.0), w = aHi - aLo;
        if (x >= w) continue;
        vec2 spx = su * vec2(sw, sh) / S;
        float sdS = sdAt(su) + jagPx(spx) * S;
        if (sdS < 0.0) continue;                     // the cut-out, or the hole it left
        float rip = texture(uField, su).r;
        float px2 = 6.2831853 * spn * S;
        bool rim = (rip > 0.0 && rip <= ripped && sdS < rimSheet) || x * px2 < rimSheet || (w - x) * px2 < rimSheet;
        vec3 col = rim ? PAPER * (0.9 + 0.1 * hash(floor(spx))) : oldAt(su).rgb;
        top += vec4(col * (1.0 - 0.12 * e), 1.0) * (1.0 - smoothstep(0.55, 1.0, e)) * (1.0 - top.a);
    }
    // Under the moving pieces: the hanging sheet (transparent, torn rims), or the new picture where it has gone.
    vec2 d0 = q - sc;
    float spn0 = length(d0) * sh / S;
    float ang0 = angle01(d0);
    int k0 = int(floor(ang0 * 7.0));
    float lo0 = float(k0) / 7.0 + tearJag(k0, spn0), hi0 = float(k0 + 1) / 7.0 + tearJag(k0 + 1, spn0);
    if (ang0 < lo0) k0 -= 1; else if (ang0 >= hi0) k0 += 1;
    float sd0 = sdAt(uv) + jagPx(pn) * S;
    bool hangs = sd0 < 0.0 ? eF <= 0.0 : pieceE(k0, p) <= 0.0;
    vec4 base;
    if (hangs) {
        float rip0 = texture(uField, uv).r;
        bool torn = rip0 > 0.0 && rip0 <= ripped && abs(sd0) < (sd0 < 0.0 ? rimFlap : rimSheet);
        float kk = mod(float(k0 + 7), 7.0);
        float lo = kk / 7.0 + tearJag(k0, spn0), hi = (kk + 1.0) / 7.0 + tearJag(k0 + 1, spn0);
        float x0 = fract(ang0 - lo + 1.0), px0 = 6.2831853 * spn0 * S;
        bool side = sd0 >= 0.0 && ((x0 * px0 < rimSheet && pieceE(k0 - 1, p) > 0.0)
                                || ((hi - lo - x0) * px0 < rimSheet && pieceE(k0 + 1, p) > 0.0));
        base = (torn || side) ? vec4(PAPER * (0.9 + 0.1 * hash(floor(pn))), 1.0) : vec4(0.0);
    } else {
        base = pic(uv);
        // The cut-out's shadow on the new picture while it lifts.
        vec2 ss = flapSource(q - vec2(0.012, 0.02) * eF, sc, eF);
        base.rgb *= 1.0 - 0.45 * (1.0 - smoothstep(-6.0 * S, 6.0 * S, sdAt(ss))) * eF * (1.0 - smoothstep(0.55, 1.0, eF));
    }
    return top + base * (1.0 - top.a);
}

vec4 mechanics(vec2 uv) {
    S_ = sh / 1080.0;
    aspS_ = vec2(sw / max(sh, 1.0), 1.0);
    subjS_ = subject;
    vec2 pn = uv * vec2(sw, sh) / S_;
    if (style < 4.5) return wipeMech(uv, progress, S_, pn);
    if (style < 5.5) return contoursMech(uv, progress, S_, pn);
    if (style < 6.5) return dustMech(uv, progress, S_, pn);
    return tearMech(uv, progress, S_, pn);
}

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
//   4 wipe, 5 contours, 6 dust, 7 tear: bring their own rest (mechanics())
vec4 outline(vec2 uv) {
    if (style > 3.5) return mechanics(uv);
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
        // Each front ends past its wet edge (1.20 - depth > 0.14), or the deepest pixels stay ink-tinted.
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
