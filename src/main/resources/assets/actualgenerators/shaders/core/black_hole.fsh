#version 150

// One black hole over a copy of the finished frame. For every dot of the screen the way of its light is followed backwards, bent by the
// hole: into the ball, through the disc that glows round it, or past it to another place of the frame.
// All lengths are counted in radii of the ball once the light is near it, and from the middle of the hole.

uniform sampler2D Frame;
uniform sampler2D FrameDepth;
uniform mat4 ToWorld;
uniform mat4 ToScreen;
uniform vec3 Middle;
uniform float Ball;
uniform float DiscEnd;
uniform float Bends;
uniform float Clock;
uniform vec3 Beyond;

in vec2 place;

out vec4 fragColor;

// How the disc lies: nearly level, as HoleLook.AXIS.
const vec3 AXIS = normalize(vec3(0.16, 1.0, -0.05));
const float DISC_BEGINS = 2.9;
const int STEPS = 260;

float grain(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float cloud(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(grain(i), grain(i + vec3(1, 0, 0)), f.x), mix(grain(i + vec3(0, 1, 0)), grain(i + vec3(1, 1, 0)), f.x), f.y),
            mix(mix(grain(i + vec3(0, 0, 1)), grain(i + vec3(1, 0, 1)), f.x), mix(grain(i + vec3(0, 1, 1)), grain(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

vec3 heat(float t) {
    return vec3(1.0, clamp(t * 0.72, 0.0, 1.0), clamp(t * t * 0.5, 0.0, 1.3)) * t;
}

// What the disc adds where the light goes through it, and how much it covers.
vec4 disc(vec3 at, vec3 way) {
    float r = length(at);
    float covers = smoothstep(DISC_BEGINS, DISC_BEGINS + 0.4, r) * (1.0 - smoothstep(DiscEnd * 0.5, DiscEnd, r));
    if (covers <= 0.0) {
        return vec4(0.0);
    }
    vec3 across = normalize(cross(AXIS, vec3(0, 0, 1)));
    vec3 along = cross(AXIS, across);
    float turned = atan(dot(at, along), dot(at, across));
    float pace = 3.2 * pow(r, -1.5);
    // Two pictures of the same clouds, each torn for six seconds and then begun again while the other one is seen.
    float n = 0.0;
    for (int k = 0; k < 2; k++) {
        float age = mod(Clock + float(k) * 6.0, 12.0);
        float seen = 1.0 - abs(age / 6.0 - 1.0);
        float turn = turned - pace * age * 1.6;
        vec3 s = vec3(cos(turn) * r * 1.1, sin(turn) * r * 1.1, r * 3.4 + float(k) * 9.0);
        n += seen * (0.6 * cloud(s) + 0.4 * cloud(s * 2.7));
    }
    // What comes towards the eye is brighter and bluer.
    vec3 flow = normalize(cross(AXIS, at)) * sqrt(0.5 / max(r - 1.0, 0.6));
    float shift = sqrt(max(0.0, 1.0 - 1.5 / r)) / max(0.15, 1.0 + dot(flow, way));
    float hot = 1.22 * pow(3.0 / r, 0.7) * pow(shift, 0.8);
    float bright = pow(shift, 2.6) * (0.16 + 1.9 * n * n);
    return vec4(heat(hot) * bright * 2.1, covers * clamp(0.35 + 1.1 * n, 0.0, 1.0));
}

vec3 worldAt(vec2 screen, float depth) {
    vec4 there = ToWorld * vec4(screen * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return there.xyz / there.w;
}

// What is seen in that direction, turned back into the frame where it lies outside of it.
vec3 frameTowards(vec3 there, vec3 unbent) {
    vec4 clip = ToScreen * vec4(there, 1.0);
    if (clip.w <= 0.05) {
        return Beyond;
    }
    vec2 at = clip.xy / clip.w * 0.5 + 0.5;
    vec2 turned = 1.0 - abs(1.0 - mod(at, 2.0));
    vec2 outside = max(abs(at - 0.5) - 0.5, 0.0);
    vec3 seen = texture(Frame, turned).rgb;
    return mix(seen, Beyond, smoothstep(0.0, 1.0, max(outside.x, outside.y)));
}

void main() {
    vec4 lens = ToWorld * vec4(0.0, 0.0, 1.0, 0.0);
    vec3 camera = lens.xyz / lens.w;
    vec3 eye = camera - Middle;
    vec3 way = normalize(worldAt(place, 0.9) - camera);
    float depth = texture(FrameDepth, place).r;
    float scene = depth >= 1.0 ? 1.0e5 : length(worldAt(place, depth) - camera);

    // Where the light passes nearest to the middle, and whether it is bent at all.
    float nearest = dot(-eye, way);
    float passes = dot(eye, eye) - nearest * nearest;
    if (passes > Bends * Bends || nearest + Bends < 0.0 || scene < nearest - DiscEnd * Ball * 0.9 && scene < length(eye)) {
        discard;
    }
    float half_ = sqrt(Bends * Bends - passes);
    float begins = max(0.0, nearest - half_);
    vec3 x = (eye + way * begins) / Ball;
    vec3 v = way;
    vec3 turns = cross(x, v);
    float h2 = dot(turns, turns);
    vec3 glow = vec3(0.0);
    float through = 1.0;
    float path = begins;
    float solid = -1.0;
    bool fallen = false;
    for (int i = 0; i < STEPS; i++) {
        float r = length(x);
        if (r < 1.0) {
            fallen = true;
            break;
        }
        if (r > Bends / Ball + 0.2 && dot(x, v) > 0.0) {
            break;
        }
        float stride = clamp(0.07 * r, 0.02, 0.5);
        float before = dot(x, AXIS);
        v += -1.5 * h2 * x / pow(r, 5.0) * stride;
        vec3 y = x + v * stride;
        path += stride * Ball;
        float after = dot(y, AXIS);
        if (before * after < 0.0) {
            vec4 hit = disc(mix(x, y, before / (before - after)), normalize(v));
            if (path < scene || scene > length(eye)) {
                glow += through * hit.rgb * hit.a;
                through *= 1.0 - hit.a * 0.82;
                if (solid < 0.0 && hit.a > 0.45) {
                    solid = path;
                }
            }
        }
        // A thin veil over and under the disc.
        float out_ = length(y);
        if (out_ > 2.6 && out_ < DiscEnd) {
            float over = abs(after) / (0.05 * out_ + 0.05);
            glow += through * vec3(1.0, 0.55, 0.25) * exp(-over * over) * 0.054 * stride * smoothstep(DiscEnd, 3.0, out_);
        }
        x = y;
        if (through < 0.02) {
            break;
        }
    }
    if (scene < path && scene < length(eye) - Ball) {
        // Something stands before the ball here; only what glows in front of it counts.
        fallen = false;
    }
    vec3 plain = texture(Frame, place).rgb;
    vec3 behind = vec3(0.0);
    if (!fallen) {
        vec3 leaves = normalize(v);
        vec3 there = Middle + x * Ball + leaves * 24.0;
        behind = frameTowards(there, plain);
        vec4 clip = ToScreen * vec4(there, 1.0);
        // What stands before the hole is not behind it: light that has passed the hole can not come from there.
        vec2 at = clip.xy / max(clip.w, 0.05) * 0.5 + 0.5;
        float stands = texture(FrameDepth, clamp(at, 0.0, 1.0)).r;
        if (clip.w > 0.05 && stands < 1.0 && length(worldAt(clamp(at, 0.0, 1.0), stands) - camera) < length(eye) - 4.0 * Ball) {
            behind = plain;
        }
        behind = mix(plain, behind, smoothstep(Bends, Bends * 0.8, sqrt(passes)));
    } else if (solid < 0.0) {
        solid = path;
    }
    fragColor = vec4(1.0 - exp(-glow * 1.25) + through * behind, 1.0);

    // Where the ball or the disc is, it has a place in the world for the water and the glass that are drawn after it.
    gl_FragDepth = depth;
    if (solid > 0.0) {
        vec4 clip = ToScreen * vec4(camera + way * solid, 1.0);
        gl_FragDepth = min(depth, clip.z / clip.w * 0.5 + 0.5);
    }
}
