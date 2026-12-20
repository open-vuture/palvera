#version 300 es
// Plain wallpaper changes by `mode`: 0 fade 1 slide 2 push 3 zoom 4 grow 5 outer 6 wipe 7 flicker 8 load.
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uOld;
uniform sampler2D uNew;
uniform float mode;
uniform float progress;
uniform float sw;        // the surface, px
uniform float sh;
uniform vec2 dir;        // slide / push: the new picture's starting offset, one surface per axis (uv, y down)
uniform float wipeDir;   // wipe: 0 from the left, 1 right, 2 top, 3 bottom
uniform vec2 center;     // grow / outer / load: 0..1 of the surface
uniform vec3 ink;        // load: the guide lines' colour

const float FEATHER = 0.12;    // grow / outer: soft edge, in units of the surface height
const float ZOOM_FROM = 0.72;  // zoom: the new picture's first scale

bool inside(vec2 uv) { return all(greaterThanEqual(uv, vec2(0.0))) && all(lessThanEqual(uv, vec2(1.0))); }
vec4 newAt(vec2 uv) { return inside(uv) ? texture(uNew, uv) : vec4(0.0); }
vec4 oldAt(vec2 uv) { return inside(uv) ? texture(uOld, uv) : vec4(0.0, 0.0, 0.0, 1.0); }
float ease(float x) { x = clamp(x, 0.0, 1.0); return x * x * (3.0 - 2.0 * x); }

float circle(vec2 uv, bool closing) {
    vec2 scale = vec2(sw / max(sh, 1.0), 1.0);
    float dist = length((uv - center) * scale);
    // The farthest corner plus the feather, so progress 1 covers the whole screen.
    float maxRadius = length(max(center, 1.0 - center) * scale) + FEATHER;
    if (!closing) {
        float radius = progress * maxRadius;
        return 1.0 - smoothstep(radius - FEATHER, radius, dist);
    }
    float radius = (1.0 - progress) * maxRadius;
    return smoothstep(radius - FEATHER, radius, dist);
}

float wipe(vec2 uv) {
    // Pixel-exact: the edge stands on whole pixels.
    float edgeX = floor(progress * sw + 0.5), edgeY = floor(progress * sh + 0.5);
    vec2 px = uv * vec2(sw, sh);
    if (wipeDir < 0.5) return px.x < edgeX ? 1.0 : 0.0;
    if (wipeDir < 1.5) return px.x >= sw - edgeX ? 1.0 : 0.0;
    if (wipeDir < 2.5) return px.y < edgeY ? 1.0 : 0.0;
    return px.y >= sh - edgeY ? 1.0 : 0.0;
}

// A tube changing channel: three hard on/off beats, then it stays.
float flicker() {
    if (progress >= 0.55) return 1.0;
    return mod(floor(progress * 8.0), 2.0) < 0.5 ? 1.0 : 0.0;
}

// An old game's loading screen: guide lines close in on a frame at `center`, which then grows out.
vec4 loadScreen(vec2 uv) {
    float t = progress;
    vec2 size = vec2(sw, sh);
    vec2 px = uv * size;
    vec2 c = center * size;
    vec2 half0 = vec2(max(4.0, sh * 0.008));
    vec2 lo0 = c - half0, hi0 = c + half0;
    vec2 lo1 = vec2(-16.0), hi1 = size + 16.0;
    float gather = ease(t / 0.25);
    float grow = ease((t - 0.25) / 0.75);
    vec2 lo = t < 0.25 ? mix(lo1, lo0, gather) : mix(lo0, lo1, grow);
    vec2 hi = t < 0.25 ? mix(hi1, hi0, gather) : mix(hi0, hi1, grow);

    // Inside the frame: the picture, in blocks of 32, 16, 8, 4, 2 and finally 1 px.
    float within = (t >= 0.25 && px.x >= lo.x && px.x <= hi.x && px.y >= lo.y && px.y <= hi.y) ? 1.0 : 0.0;
    float level = floor(5.0 * (1.0 - smoothstep(0.27, 0.9, t)) + 0.5);
    float block = exp2(level);
    vec2 q = (floor(px / block) + 0.5) * block / size;
    vec4 col = texture(uNew, clamp(q, vec2(0.0), vec2(1.0))) * within * smoothstep(0.25, 0.33, t);

    // Each edge of the frame drawn across the whole screen, a hairline with a fainter twin outside it.
    float w = 0.75;
    float d1 = min(min(abs(px.x - lo.x), abs(px.x - hi.x)), min(abs(px.y - lo.y), abs(px.y - hi.y)));
    float d2 = min(min(abs(px.x - (lo.x - 5.0)), abs(px.x - (hi.x + 5.0))),
                   min(abs(px.y - (lo.y - 5.0)), abs(px.y - (hi.y + 5.0))));
    float line = max(1.0 - smoothstep(w, w + 1.0, d1), 0.4 * (1.0 - smoothstep(w, w + 1.0, d2)));
    line *= smoothstep(0.0, 0.08, t) * (1.0 - smoothstep(0.86, 1.0, t)) * 0.85;
    return vec4(ink, 1.0) * line + col * (1.0 - line);
}

void main() {
    vec2 uv = vUv;
    vec4 under = texture(uOld, uv);
    vec4 top;
    if (mode < 0.5) {
        top = texture(uNew, uv) * progress;
    } else if (mode < 1.5) {
        top = newAt(uv - dir * (1.0 - progress));
    } else if (mode < 2.5) {
        top = newAt(uv - dir * (1.0 - progress));
        under = oldAt(uv + dir * progress);
    } else if (mode < 3.5) {
        float scale = mix(ZOOM_FROM, 1.0, progress);
        top = newAt(0.5 + (uv - 0.5) / scale) * progress;
    } else if (mode < 4.5) {
        top = texture(uNew, uv) * circle(uv, false);
    } else if (mode < 5.5) {
        top = texture(uNew, uv) * circle(uv, true);
    } else if (mode < 6.5) {
        top = texture(uNew, uv) * wipe(uv);
    } else if (mode < 7.5) {
        top = texture(uNew, uv) * flicker();
    } else {
        top = loadScreen(uv);
    }
    // Premultiplied: the new picture over the old one.
    fragColor = vec4(top.rgb + under.rgb * (1.0 - top.a), 1.0);
}
