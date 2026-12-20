#version 300 es
// The ASCII changes after Velumeron's slot.frag modes 7-12, by `mode`: 0 recompute 1 decode 2 type 3 flap 4 ripple 5 crumble.
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uOld;
uniform sampler2D uNew;
uniform sampler2D uCells;   // AsciiCells.sheet
uniform sampler2D uAtlas;   // AsciiAtlas: every glyph, one row per level
uniform float mode;
uniform float progress;     // linear; every mode times itself in ms of its fixed length
uniform vec2  dev;          // the surface, px
uniform vec4  lv0;          // each level's cell width, cell height, columns, rows, coarse to fine
uniform vec4  lv1;
uniform vec4  lv2;
uniform vec4  lv3;
uniform vec4  lv4;
uniform vec2  center;       // ripple: the subject's centre, uv

float hash(vec2 q) { return fract(sin(dot(q, vec2(127.1, 311.7))) * 43758.5453); }
float ease(float x) { x = clamp(x, 0.0, 1.0); return x * x * (3.0 - 2.0 * x); }
vec4 pic(vec2 uv) { return texture(uNew, uv); }
vec4 oldAt(vec2 uv) { return texture(uOld, clamp(uv, 0.0, 1.0)); }

const float STEP = 750.0;
const float LOCK_IN = 3750.0;
const float ASCII_END = 4500.0;
const float ENTER = 0.5;       // share of a step over which its cells start, subject first
const float SPIN = 0.25;       // every cell whirls at least this share of a step
const float SPREAD = 0.2;      // ... and settles within this share after that
const float RAMP_LEN = 29.0;   // AsciiGrid.RAMP; its line glyphs follow it in the atlas

vec4 lv(int i) { return i == 0 ? lv0 : i == 1 ? lv1 : i == 2 ? lv2 : i == 3 ? lv3 : lv4; }
float sheetBase(int i) { float b = 0.0; for (int j = 0; j < 4; j++) if (j < i) b += 3.0 * lv(j).w; return b; }
float atlasBase(int i) { float b = 0.0; for (int j = 0; j < 4; j++) if (j < i) b += lv(j).y; return b; }
// Clamped like a sampler would: a pushed ripple can reach past the sheet's edge.
vec3 sheet(float x, float y) {
    ivec2 last = textureSize(uCells, 0) - 1;
    return texelFetch(uCells, clamp(ivec2(floor(vec2(x, y) + 0.5)), ivec2(0), last), 0).rgb;
}
float atlasInk(float x, float y) {
    ivec2 last = textureSize(uAtlas, 0) - 1;
    return texelFetch(uAtlas, clamp(ivec2(floor(vec2(x, y) + 0.5)), ivec2(0), last), 0).r;
}
float tintOf(int i) { return 0.45 - 0.09 * float(i); }
float spanOf(int i) { return i == 0 ? 4.0 : i < 3 ? 3.0 : 2.0; }

// Step i at px `p`: false while its cell has not started, else its colour in `col`.
bool asciiStep(int i, vec2 p, float t, out vec3 col) {
    vec4 g = lv(i);
    vec2 cell = min(floor(p / g.xy), g.zw - 1.0);
    vec2 inCell = floor(p - cell * g.xy);
    float rb = sheetBase(i);
    vec3 glyphRow = sheet(cell.x, rb + g.w + cell.y);
    float start = STEP * float(i) + glyphRow.g * ENTER * STEP;
    col = vec3(0.0);
    if (t < start) return false;
    float lock = start + SPIN * STEP + hash(cell + vec2(3.3, 1.1)) * SPREAD * STEP;
    float own = floor(glyphRow.r * 255.0 + 0.5);
    vec3 colour = sheet(cell.x, rb + cell.y);
    vec3 raw = sheet(cell.x, rb + 2.0 * g.w + cell.y);
    float n = own;
    if (t < lock) {
        float tick = floor(t / 55.0 + hash(cell) * 4.0);
        float jitter = floor((hash(cell + vec2(tick * 1.7, -tick * 0.9)) - 0.5) * 2.0 * spanOf(i) + 0.5);
        float base = own < 0.5 ? 1.0 + floor(hash(cell) * 6.0) : min(own, RAMP_LEN - 1.0);
        n = clamp(base + jitter, 1.0, RAMP_LEN - 1.0);
        if (own < 0.5) colour = vec3(60.0 / 255.0);
        colour *= 0.75 + 0.25 * hash(cell + vec2(-tick * 2.3, tick));
    }
    float ink = n < 0.5 ? 0.0 : atlasInk(n * g.x + inCell.x, atlasBase(i) + inCell.y);
    col = colour * ink + raw * tintOf(i) * (1.0 - ink);
    return true;
}
vec4 asciiChange(vec2 uv) {
    float t = progress * ASCII_END;
    vec2 p = uv * dev;
    vec3 col;
    if (t >= LOCK_IN) {
        vec2 cell = min(floor(p / lv4.xy), lv4.zw - 1.0);
        float order = sheet(cell.x, sheetBase(4) + lv4.w + cell.y).g;
        float snap = LOCK_IN + (order * 0.7 + hash(cell + vec2(5.1, 2.7)) * 0.3) * STEP * 0.9;
        bool flick = t >= snap - 120.0 && t < snap && mod(floor((t - snap) / 40.0), 2.0) < 0.5;
        if (t >= snap || flick) return pic(uv);
        asciiStep(4, p, t, col);
        return vec4(col, 1.0);
    }
    for (int k = 0; k < 5; k++)
        if (asciiStep(4 - k, p, t, col)) return vec4(col, 1.0);
    // Before the first glyphs: the old picture, darkening away.
    return vec4(0.0, 0.0, 0.0, ease(t / 650.0));
}

const float RAIN_IN = 1200.0;
const float GLITCH_LEN = 650.0;
const float DECODE_GLYPHS_END = 4950.0;
float glitchAt(int k) { return 1600.0 + 900.0 * float(k); }
float randomGlyph(float j) { return 1.0 + floor(j * 31.0); }
vec2 cellOf(int i, vec2 p) { vec4 g = lv(i); return min(floor(p / g.xy), g.zw - 1.0); }
float glyphInk(int i, float n, vec2 inCell) { return n < 0.5 ? 0.0 : atlasInk(n * lv(i).x + inCell.x, atlasBase(i) + inCell.y); }
void decodeGlyph(int i, vec2 cell, out float n, out vec3 col) {
    float rb = sheetBase(i);
    n = floor(sheet(cell.x, rb + lv(i).w + cell.y).r * 255.0 + 0.5);
    col = sheet(cell.x, rb + cell.y);
}
float subjectOrder(int i, vec2 cell) { return sheet(cell.x, sheetBase(i) + lv(i).w + cell.y).g; }
// The order is an even rank (AsciiCells.sharpenOrder), so each quarter is a quarter of the picture.
float quarterOrder(int i, vec2 cell) { return clamp(subjectOrder(i, cell), 0.0, 0.999); }
float quarterOf(int i, vec2 cell) { return floor(quarterOrder(i, cell) * 4.0); }

float rainStream(float column, float row, float t, float k, out float headDist) {
    float speed = 40.0 + hash(vec2(column, k * 3.1)) * 50.0;
    float period = lv4.w * (1.1 + hash(vec2(column, k * 7.7)) * 0.9);
    float tail = 8.0 + hash(vec2(column, k * 5.3)) * 22.0;
    float head = mod(t / 1000.0 * speed + hash(vec2(column, k)) * period, period);
    headDist = head - row;
    if (headDist < 0.0 || headDist > tail) return 0.0;
    return 1.0 - headDist / tail;
}
// Premultiplied, over the old picture: alpha is how far that has faded under the rain.
vec4 decodeRain(vec2 p, float t) {
    vec2 cell = cellOf(4, p);
    vec2 inCell = floor(p - cell * lv4.xy);
    float fade = ease(t / RAIN_IN);
    float amount = ease(t / 500.0);
    float rain = 0.0; bool head = false;
    for (int i = 0; i < 3; i++) {
        float d; float r = rainStream(cell.x, cell.y, t, float(i), d);
        if (r > rain) { rain = r; head = d < 1.0; }
    }
    float tick = floor(t / 70.0 + hash(cell) * 5.0);
    float glyph = randomGlyph(hash(cell + vec2(tick * 1.3, tick * 0.7)));
    vec2 hc = cellOf(1, p);
    vec3 c1 = sheet(hc.x, sheetBase(1) + hc.y);
    vec3 hue = c1 / max(max(max(c1.r, c1.g), c1.b), 0.001) * 0.9;
    vec3 stream = head && amount > 0.2 ? mix(hue, vec3(1.0), 0.6) : hue * rain * amount;
    vec3 col = max(stream * step(0.001, rain), hue * 0.13 * fade * amount);
    return vec4(col * glyphInk(4, glyph, inCell), fade);
}
vec4 decodeChange(vec2 uv) {
    float t = progress * (DECODE_GLYPHS_END + STEP);
    vec2 p = uv * dev;
    if (t >= DECODE_GLYPHS_END) {
        vec2 cell = cellOf(4, p);
        float snap = DECODE_GLYPHS_END + (subjectOrder(4, cell) * 0.7 + hash(cell + vec2(5.1, 2.7)) * 0.3) * STEP * 0.9;
        bool flick = t >= snap - 120.0 && t < snap && mod(floor((t - snap) / 40.0), 2.0) < 0.5;
        if (t >= snap || flick) return pic(uv);
        float n; vec3 col;
        decodeGlyph(4, cell, n, col);
        return vec4(col * glyphInk(4, n, floor(p - cell * lv4.xy)), 1.0);
    }
    // A glitch's first 200 ms tear thin bands of its level's cell rows sideways by whole cells.
    for (int g = 0; g < 4; g++) {
        float frame = floor((t - glitchAt(g)) / 50.0);
        if (t >= glitchAt(g) && frame < 4.0) {
            vec4 gv = lv(g + 1);
            float band = floor(p.y / gv.y / (1.0 + floor(hash(vec2(float(g), 5.0)) * 2.0)));
            if (hash(vec2(band, float(g) + 1.0 + frame * 0.37)) < 0.22) {
                float far = (hash(vec2(band, float(g) + 7.0)) - 0.5) * 24.0 * lv4.x;
                p.x = mod(p.x - floor(far * (1.0 - frame / 4.0) / gv.x) * gv.x, dev.x);
            }
        }
    }
    int k = -1;
    for (int i = 0; i < 4; i++) if (t >= glitchAt(i)) k = i;
    if (k < 0) return decodeRain(p, t);
    int l = k + 1;
    vec2 cell = cellOf(l, p);
    vec2 inCell = floor(p - cell * lv(l).xy);
    float part = quarterOf(l, cell);
    if (part > float(k)) {
        // A pixel the coarser level already placed keeps that glyph instead of falling back to rain.
        if (k == 0) return decodeRain(p, t);
        vec2 pc = cellOf(l - 1, p);
        if (quarterOf(l - 1, pc) > float(k - 1)) return decodeRain(p, t);
        float pn; vec3 pcol;
        decodeGlyph(l - 1, pc, pn, pcol);
        return vec4(pcol * glyphInk(l - 1, pn, floor(p - pc * lv(l - 1).xy)), 1.0);
    }
    float n; vec3 col;
    decodeGlyph(l, cell, n, col);
    float since = t - glitchAt(k);
    float u = since / GLITCH_LEN;
    float tick = floor(since / 55.0);
    float jitter = hash(cell + vec2(tick * 1.7, tick * 0.3) + float(l));
    if (part == float(k)) {
        float settle = 0.2 + 0.6 * fract(quarterOrder(l, cell) * 4.0) + 0.12 * hash(cell + 9.1);
        if (u < settle && n > 0.5) {
            float near = ease((u - (settle - 0.25)) / 0.25);
            float r = n < RAMP_LEN
                ? clamp(floor(mix(randomGlyph(jitter), n + (jitter - 0.5) * 6.0, near) + 0.5), 1.0, RAMP_LEN - 1.0)
                : (near > 0.85 ? n : randomGlyph(jitter));
            return vec4(col * (0.55 + 0.45 * near) * glyphInk(l, r, inCell), 1.0);
        }
        return vec4(col * glyphInk(l, n, inCell), 1.0);
    }
    float settle = 0.1 + 0.6 * subjectOrder(l, cell) + 0.1 * hash(cell + 3.3);
    if (u >= settle) return vec4(col * glyphInk(l, n, inCell), 1.0);
    if (u >= settle - 0.1) return vec4(col * glyphInk(l, randomGlyph(jitter), inCell), 1.0);
    int pl = l - 1;
    vec2 pc = cellOf(pl, p);
    if (quarterOf(pl, pc) > float(k - 1)) return vec4(col * 0.55 * glyphInk(l, randomGlyph(jitter), inCell), 1.0);
    float pn; vec3 pcol;
    decodeGlyph(pl, pc, pn, pcol);
    return vec4(pcol * glyphInk(pl, pn, floor(p - pc * lv(pl).xy)), 1.0);
}

// type, flap, ripple, crumble: round k (0..3) builds level k + 1 over the round before, then one STEP of lock-in.
const float STYLE_GLYPHS_END = 5000.0;
float styleTime() { return progress * (STYLE_GLYPHS_END + STEP); }
bool inCellOf(int l, vec2 inCell) { vec4 g = lv(l); return inCell.x >= 0.0 && inCell.y >= 0.0 && inCell.x < g.x && inCell.y < g.y; }
float levelInk(int l, vec2 p, out vec3 col) {
    vec2 cell = cellOf(l, p);
    float n;
    decodeGlyph(l, cell, n, col);
    vec2 inCell = floor(p - cell * lv(l).xy);
    return inCellOf(l, inCell) ? glyphInk(l, n, inCell) : 0.0;
}
vec3 levelPix(int l, vec2 p) { vec3 col; float ink = levelInk(l, p, col); return col * ink; }
// Transparent for round 0: the old picture shows through.
vec4 roundUnder(int k, vec2 p) { return k == 0 ? vec4(0.0) : vec4(levelPix(k, p), 1.0); }
float oldGlyphInk(vec2 cell, vec2 inCell, out vec3 col) {
    vec3 c = oldAt((cell + 0.5) * lv1.xy / dev).rgb;
    float top = max(max(c.r, c.g), c.b);
    col = c / max(top, 0.001) * (0.35 + 0.65 * sqrt(top));
    float lum = dot(c, vec3(0.2126, 0.7152, 0.0722));
    if (lum < 0.14) return 0.0;
    float n = clamp(floor((lum - 0.14) / 0.6 * (RAMP_LEN - 1.0) + 0.5), 1.0, RAMP_LEN - 1.0);
    return inCellOf(1, inCell) ? glyphInk(1, n, inCell) : 0.0;
}
float oldInkAt(vec2 p, out vec3 col) { vec2 cell = cellOf(1, p); return oldGlyphInk(cell, floor(p - cell * lv1.xy), col); }

const float TW_ROUND = 1250.0;
const float TW_SPAN = 750.0;
const float TW_ROW = 450.0;
vec4 typewriterChange(vec2 uv) {
    float t = styleTime();
    vec2 p = uv * dev;
    if (t >= STYLE_GLYPHS_END) {
        vec2 cell = cellOf(4, p);
        float head = (t - STYLE_GLYPHS_END - cell.y / lv4.w * 0.6 * STEP) / (0.35 * STEP) * lv4.z;
        return cell.x < head ? pic(uv) : vec4(levelPix(4, p), 1.0);
    }
    int k = int(min(floor(t / TW_ROUND), 3.0));
    int l = k + 1;
    vec4 g = lv(l);
    vec2 cell = cellOf(l, p);
    float head = (t - float(k) * TW_ROUND - cell.y / g.w * TW_SPAN) / TW_ROW * g.z;
    if (head >= cell.x + 1.0) {
        float n; vec3 col;
        decodeGlyph(l, cell, n, col);
        float age = (head - cell.x - 1.0) / g.z * TW_ROW;
        vec2 inCell = floor(p - cell * g.xy);
        float ink = inCellOf(l, inCell) ? glyphInk(l, n, inCell) : 0.0;
        return vec4((age < 60.0 ? vec3(1.0) : col) * ink, 1.0);
    }
    if (head > cell.x && head < g.z) {
        vec2 inCell = floor(p - cell * g.xy);
        if (inCell.y >= 1.0 && inCell.y < g.y - 1.0) return vec4(0.95, 0.94, 0.9, 1.0);
    }
    return roundUnder(k, p);
}

const float FL_ROUND = 1250.0;
const float FL_WAVE = 650.0;
const float FL_FLIP = 70.0;
const float FL_LOCK_FLIP = 120.0;
const float FL_PICTURE = 99.0;
vec4 cardFace(int l, vec2 cell, vec2 q, float n, vec3 col) {
    vec4 g = lv(l);
    vec2 inCell = floor(q - cell * g.xy);
    float gap = g.x >= 10.0 ? 1.0 : 0.0;
    if (inCell.x >= g.x - gap || inCell.y >= g.y - gap) return vec4(0.0, 0.0, 0.0, 1.0);
    if (inCell.y == floor(g.y * 0.5)) return vec4(0.0, 0.0, 0.0, 1.0);
    float ink = inCellOf(l, inCell) ? glyphInk(l, n, inCell) : 0.0;
    return vec4(mix(vec3(0.07, 0.075, 0.09), col, ink), 1.0);
}
// id: 0 what lies under, 1..m random cards, m + 1 the glyph, FL_PICTURE the picture.
vec4 flapCard(int k, int l, vec2 cell, float id, float m, vec2 q, bool moving) {
    if (id == FL_PICTURE) return pic(q / dev);
    float n; vec3 col;
    decodeGlyph(l, cell, n, col);
    if (id < 0.5) {
        if (k == 0) return moving ? vec4(0.07, 0.075, 0.09, 1.0) : vec4(0.0);
        vec2 under = cellOf(k, q);
        float un; vec3 ucol;
        decodeGlyph(k, under, un, ucol);
        return cardFace(k, under, q, un, ucol);
    }
    if (id > m + 0.5) return k < 3 ? cardFace(l, cell, q, n, col) : vec4(levelPix(l, q), 1.0);
    return cardFace(l, cell, q, randomGlyph(hash(cell + vec2(id * 3.7, float(l)))), col * 0.55);
}
vec4 flapFlip(int k, int l, vec2 cell, float a, float b, float m, float f, vec2 p) {
    float h = lv(l).y, mid = cell.y * h + 0.5 * h;
    if (p.y < mid) {
        if (f < 0.5) {
            float s = max(1.0 - 2.0 * f, 0.001);
            if (p.y >= mid - s * 0.5 * h) return flapCard(k, l, cell, a, m, vec2(p.x, mid - (mid - p.y) / s), true);
        }
        return flapCard(k, l, cell, b, m, p, false);
    }
    if (f >= 0.5) {
        float s = max(2.0 * f - 1.0, 0.001);
        if (p.y < mid + s * 0.5 * h) return flapCard(k, l, cell, b, m, vec2(p.x, mid + (p.y - mid) / s), true);
    }
    return flapCard(k, l, cell, a, m, p, false);
}
vec4 flapChange(vec2 uv) {
    float t = styleTime();
    vec2 p = uv * dev;
    if (t >= STYLE_GLYPHS_END) {
        vec2 cell = cellOf(4, p);
        float s = STYLE_GLYPHS_END + (cell.x / lv4.z * 0.6 + cell.y / lv4.w * 0.08 + hash(cell + 9.0) * 0.12) * STEP;
        if (t < s) return vec4(levelPix(4, p), 1.0);
        if (t >= s + FL_LOCK_FLIP) return pic(uv);
        return flapFlip(3, 4, cell, 1e3, FL_PICTURE, 0.0, (t - s) / FL_LOCK_FLIP, p);
    }
    int k = int(min(floor(t / FL_ROUND), 3.0));
    int l = k + 1;
    vec4 g = lv(l);
    vec2 cell = cellOf(l, p);
    float start = float(k) * FL_ROUND + cell.x / g.z * FL_WAVE + cell.y / g.w * 100.0 + hash(cell + float(l)) * 120.0;
    float m = 1.0 + floor(hash(cell.yx + float(l) * 3.0) * 3.0);
    if (t < start) return flapCard(k, l, cell, 0.0, m, p, false);
    float i = floor((t - start) / FL_FLIP);
    if (i > m) return flapCard(k, l, cell, m + 1.0, m, p, false);
    return flapFlip(k, l, cell, i, i + 1.0, m, fract((t - start) / FL_FLIP), p);
}

const float RP_ROUND = 1100.0;
const float RP_RING = 1500.0;
vec4 rippleChange(vec2 uv) {
    float t = styleTime();
    vec2 p = uv * dev;
    vec2 c = clamp(center, 0.0, 1.0) * dev;
    float d = length(p - c);
    vec2 dir = (p - c) / max(d, 1.0);
    float far = max(max(length(c), length(c - vec2(dev.x, 0.0))), max(length(c - vec2(0.0, dev.y)), length(c - dev)));
    float band = 0.07 * dev.y, push = 0.008 * dev.y;
    if (t >= STYLE_GLYPHS_END) {
        float r = ease((t - STYLE_GLYPHS_END) / (0.95 * STEP)) * (far + band);
        if (d < r - 0.25 * band) return pic(uv);
        vec3 col; float ink = levelInk(4, p, col);
        return vec4((d < r ? mix(col, vec3(1.0), 0.6) : col) * ink, 1.0);
    }
    for (int j = 3; j >= 0; j--) {
        float since = t - float(j) * RP_ROUND;
        if (since < 0.0) continue;
        float r = (1.0 - pow(1.0 - clamp(since / RP_RING, 0.0, 1.0), 1.6)) * (far + band);
        int l = j + 1;
        if (d < r) {
            vec3 col; float ink = levelInk(l, p, col);
            if (r - d < band && ink > 0.0) {
                vec2 cell = cellOf(l, p);
                float tick = floor(t / 50.0);
                ink = glyphInk(l, randomGlyph(hash(cell + vec2(tick * 1.7, tick * 0.3))), floor(p - cell * lv(l).xy));
            }
            return vec4(col * ink, 1.0);
        }
        if (d < r + band) {
            float f = sin(3.14159 * (d - r) / band);
            vec2 q = p - dir * f * push;
            vec3 col;
            float ink = j == 0 ? oldInkAt(q, col) : levelInk(j, q, col);
            return vec4(mix(col, vec3(1.0), 0.25 + 0.5 * f) * ink, 1.0);
        }
    }
    return vec4(0.0);
}

const float CR_ROUND = 1250.0;
const float CR_TURN = 350.0;
// Lower rows let go first, which keeps the search below valid.
float crRelease(int k, vec4 g, float column, float row) {
    return float(k) * CR_ROUND + 100.0 + hash(vec2(column, 9.0 + float(k))) * 200.0 + (g.w - 1.0 - row) / g.w * 250.0;
}
float crFall(float dt) { return dt > 0.0 ? dev.y * (dt * dt / (650.0 * 650.0) + 0.05 * dt / 1000.0) : 0.0; }
float crTop(int k, vec4 g, float column, float row, float t) { return row * g.y + crFall(t - crRelease(k, g, column, row)); }
vec4 crumbleChange(vec2 uv) {
    float t = styleTime();
    vec2 p = uv * dev;
    if (t >= STYLE_GLYPHS_END) {
        vec2 cell = cellOf(4, p);
        float s = STYLE_GLYPHS_END + ((lv4.w - 1.0 - cell.y) / lv4.w * 0.75 + hash(cell + 4.0) * 0.1) * STEP;
        if (t >= s) return pic(uv);
        vec3 col; float ink = levelInk(4, p, col);
        return vec4((t > s - 90.0 ? vec3(1.0) : col) * ink, 1.0);
    }
    int k = int(min(floor(t / CR_ROUND), 3.0));
    int l = k + 1;
    int fl = k == 0 ? 1 : k;
    vec4 g = lv(fl);
    vec2 cell = cellOf(fl, p);
    vec4 under;
    float since = t - crRelease(k, g, cell.x, cell.y);
    if (since > 0.0) under = vec4(levelPix(l, p) * clamp(since / 400.0, 0.0, 1.0), 1.0);
    else if (k == 0) { vec3 oc; float oi = oldInkAt(p, oc); float a = clamp(t / CR_TURN, 0.0, 1.0); under = vec4(oc * oi * a, a); }
    else under = vec4(levelPix(k, p), 1.0);
    if (crTop(k, g, cell.x, 0.0, t) > p.y) return under;
    float lo = 0.0, hi = cell.y;
    for (int s = 0; s < 10; s++) {
        if (hi - lo < 0.5) break;
        float mid = floor((lo + hi + 1.0) * 0.5);
        if (crTop(k, g, cell.x, mid, t) <= p.y) lo = mid; else hi = mid - 1.0;
    }
    float dt = t - crRelease(k, g, cell.x, lo);
    float top = crTop(k, g, cell.x, lo, t);
    if (dt <= 0.0 || p.y >= top + g.y) return under;
    vec2 src = vec2(cell.x, lo);
    float drift = (hash(src + 3.0) - 0.5) * 0.8 * g.x * clamp(dt / 600.0, 0.0, 1.0);
    vec2 inCell = floor(vec2(p.x - cell.x * g.x - drift, p.y - top));
    vec3 col; float ink;
    if (k == 0) ink = oldGlyphInk(src, inCell, col);
    else {
        float n;
        decodeGlyph(k, src, n, col);
        ink = inCellOf(k, inCell) ? glyphInk(k, n, inCell) : 0.0;
    }
    return vec4(col * ink + under.rgb * (1.0 - ink), ink + under.a * (1.0 - ink));
}

void main() {
    vec2 uv = vUv;
    vec4 top;
    if (mode < 0.5)      top = asciiChange(uv);
    else if (mode < 1.5) top = decodeChange(uv);
    else if (mode < 2.5) top = typewriterChange(uv);
    else if (mode < 3.5) top = flapChange(uv);
    else if (mode < 4.5) top = rippleChange(uv);
    else                 top = crumbleChange(uv);
    // Premultiplied: the new picture over the old one.
    fragColor = vec4(top.rgb + texture(uOld, uv).rgb * (1.0 - top.a), 1.0);
}
