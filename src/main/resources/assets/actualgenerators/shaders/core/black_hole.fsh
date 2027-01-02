#version 150

// One black hole over a copy of the frame, in which water, glass and clouds behind the hole are drawn already. For every dot of the screen the way
// of its light is followed backwards, bent by the hole: into the ball, through the disc that glows round it, or past it to the place of the frame
// where it meets something, by the depth of the copy.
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
uniform float Plane;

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

vec4 clipAt(vec3 there) {
    return ToScreen * vec4(there, 1.0);
}

// How deep a place of the frame lies before the eye, in blocks; the sky lies behind everything.
float deep(vec2 at, float depth) {
    return depth >= 1.0 ? 1.0e5 : 1.0 / dot(vec4(ToWorld[0][3], ToWorld[1][3], ToWorld[2][3], ToWorld[3][3]), vec4(at * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0));
}

float deepAt(vec2 at) {
    at = clamp(at, 0.0, 1.0);
    return deep(at, textureLod(FrameDepth, at, 0.0).r);
}

vec2 onScreen(vec4 clip) {
    return clip.xy / clip.w * 0.5 + 0.5;
}

// What is seen at a place of the frame, turned back into it where it lies outside.
vec3 seenAt(vec2 at) {
    vec2 outside = max(abs(at - 0.5) - 0.5, 0.0);
    return mix(textureLod(Frame, 1.0 - abs(1.0 - mod(at, 2.0)), 0.0).rgb, Beyond, smoothstep(0.0, 1.0, max(outside.x, outside.y)));
}

// How deep the middle of the hole lies, and how wide one dot is, a block before the eye.
float middle;
float dotWide;

// The light on its way through the frame: the last place where it was seen to run before everything, and how far before it.
vec3 clear;
float ahead;
// Something that stands nearer may hide it: where that begins and how deep that is, the last place known to be hidden, and the dot beside it.
bool hidden = false;
vec3 hides;
float hidesAt;
vec3 lost;
vec2 beside;
// The dot where it was met.
vec2 met;

// What nobody can see is taken for what lies beside it, turned over the edge: so there are no stripes, and no jump at the edge.
vec2 turnedOver(vec2 edge, vec4 within) {
    vec2 over = edge - onScreen(within);
    vec2 at = edge + over * 0.03 / (0.03 + length(over));
    return within.w > 0.05 && deepAt(at) > hidesAt ? at : edge;
}

// How much deeper the scene is than a place of the light.
float gapAt(vec3 there) {
    vec4 clip = clipAt(there);
    return deepAt(onScreen(clip)) - clip.w;
}

// Goes on to the next place of the light. True where it met the scene on the way there: the dot is in met.
bool meets(vec3 there) {
    vec4 clip = clipAt(there);
    if (clip.w < 0.05) {
        return false;
    }
    float scene = deepAt(onScreen(clip));
    if (scene > clip.w) {
        clear = there;
        ahead = scene - clip.w;
        hidden = false;
        return false;
    }
    vec3 from = clear;
    vec3 to = there;
    if (hidden) {
        if (scene <= hidesAt) {
            lost = there;
            return false;
        }
        // It comes out from behind that, and is within something by now that it met on the way, where nobody could see.
        from = lost;
        for (int k = 0; k < 5; k++) {
            vec3 halfway = 0.5 * (from + to);
            if (deepAt(onScreen(clipAt(halfway))) > hidesAt) {
                to = halfway;
            } else {
                from = halfway;
            }
        }
        clip = clipAt(to);
        vec2 edge = onScreen(clip);
        met = turnedOver(edge, clipAt(mix(hides, to, clamp((deepAt(edge) - hidesAt) / (clip.w - hidesAt), 0.0, 1.0))));
        return true;
    }
    float before = ahead;
    float after = scene - clip.w;
    for (int k = 0; k < 6; k++) {
        vec3 halfway = 0.5 * (from + to);
        float gap = gapAt(halfway);
        if (gap > 0.0) {
            from = halfway;
            before = gap;
        } else {
            to = halfway;
            after = gap;
        }
    }
    vec4 at = clipAt(mix(from, to, before / (before - after)));
    // A surface is met where the two come together. At the edge of something that stands far before the light the one jumps past the other.
    if (before - after < 0.2 + 0.03 * at.w + at.w * at.w * dotWide) {
        met = onScreen(at);
        return true;
    }
    clip = clipAt(to);
    float cut = deepAt(onScreen(clip)) - middle;
    if (cut > -0.01 && cut < 0.2 + clip.w * clip.w * dotWide) {
        // Water or glass that is cut off at the plane, and goes on before it: the light was under it all the way.
        met = place;
        return true;
    }
    hidden = true;
    hides = to;
    hidesAt = clip.w;
    lost = there;
    beside = onScreen(clipAt(from));
    return false;
}

void main() {
    vec4 lens = ToWorld * vec4(0.0, 0.0, 1.0, 0.0);
    vec3 camera = lens.xyz / lens.w;
    vec3 eye = camera - Middle;
    vec3 way = normalize(worldAt(place, 0.9) - camera);
    float depth = textureLod(FrameDepth, place, 0.0).r;
    float scene = depth >= 1.0 ? 1.0e5 : length(worldAt(place, depth) - camera);

    // Where the light passes nearest to the middle, and whether it is bent at all.
    float nearest = dot(-eye, way);
    float passes = dot(eye, eye) - nearest * nearest;
    float begins = max(0.0, nearest - sqrt(max(0.0, Bends * Bends - passes)));
    if (passes > Bends * Bends || nearest + Bends < 0.0 || scene < begins) {
        discard;
    }
    // Less and less towards the edge, and not at all there: what is seen outside goes on inside.
    float bends = 1.0 - smoothstep(0.5, 1.0, sqrt(passes) / Bends);
    vec3 x = (eye + way * begins) / Ball;
    vec3 v = way;
    vec3 turns = cross(x, v);
    float pull = -1.5 * bends * dot(turns, turns);
    vec3 glow = vec3(0.0);
    float through = 1.0;
    float path = begins;
    float solid = -1.0;
    bool fallen = false;
    bool found = false;
    dotWide = 2.0 / (float(textureSize(Frame, 0).y) * length(vec3(ToScreen[0][1], ToScreen[1][1], ToScreen[2][1])));
    // Before the plane through the middle everything is seen straight, as the water and the glass are that the game draws there after this: the light is not
    // half a block off by then. Behind the plane it goes on from that place, and comes to where it ought to be little by little.
    vec3 deeper = vec3(ToScreen[0][3], ToScreen[1][3], ToScreen[2][3]);
    float along = dot(deeper, way);
    middle = clipAt(Middle).w;
    float stands = deep(place, depth);
    bool passed = false;
    vec3 off = vec3(0.0);
    float since = 0.0;
    float r = length(x);
    for (int i = 0; i < STEPS; i++) {
        if (r < 1.0) {
            fallen = true;
            break;
        }
        if (r > Bends / Ball + 0.2 && dot(x, v) > 0.0) {
            break;
        }
        float stride = clamp(0.085 * r, 0.02, 1.2);
        float before = dot(x, AXIS);
        v += pull * stride / (r * r * r * r * r) * x;
        vec3 y = x + v * stride;
        path += stride * Ball;
        float after = dot(y, AXIS);
        if (before * after < 0.0) {
            vec4 hit = disc(mix(x, y, before / (before - after)), normalize(v));
            glow += through * hit.rgb * hit.a;
            through *= 1.0 - hit.a * 0.82;
            if (solid < 0.0 && hit.a > 0.45) {
                solid = path;
            }
        }
        // A thin veil over and under the disc.
        r = length(y);
        if (r > 2.6 && r < DiscEnd) {
            float over = abs(after) / (0.05 * r + 0.05);
            glow += through * vec3(1.0, 0.55, 0.25) * exp(-over * over) * 0.054 * stride * smoothstep(DiscEnd, 3.0, r);
        }
        x = y;
        vec3 there = Middle + x * Ball;
        float far = dot(deeper, there) + ToScreen[3][3];
        if (!passed) {
            if (far >= stands) {
                met = place;
                found = true;
                break;
            }
            if (far >= middle) {
                passed = true;
                clear = camera + way * (far / along);
                ahead = stands - far;
                off = clear - there;
            }
        } else {
            since += stride * Ball;
            if ((i & 1) == 1 && meets(there + off * max(0.0, 1.0 - since / Bends))) {
                found = true;
                break;
            }
        }
        if (through < 0.02) {
            break;
        }
    }
    vec3 behind = vec3(0.0);
    if (!fallen) {
        vec3 leaves = normalize(v);
        vec3 there = Middle + x * Ball;
        float stride = 0.6;
        for (int i = 0; i < 18 && !found; i++) {
            there += leaves * stride;
            since += stride;
            stride *= 1.35;
            found = meets(there + off * max(0.0, 1.0 - since / Bends));
        }
        if (!found) {
            // Nothing is there: the sky in that direction. Or it is hidden to the end.
            vec4 clip = ToScreen * vec4(leaves, 0.0);
            if (hidden) {
                met = turnedOver(beside, clipAt(hides) + clip * max(0.0, deepAt(beside) - hidesAt) / max(clip.w, 0.01));
            } else {
                met = clip.w < 0.05 ? vec2(-9.0) : onScreen(clip);
            }
        }
        behind = seenAt(met);
    } else if (solid < 0.0) {
        solid = path;
    }
    fragColor = vec4(1.0 - exp(-glow * 1.25) + through * behind, 1.0);

    // What is drawn after it lies before the plane through its middle, or it is in the picture already. The ball and the disc have a place of their own.
    gl_FragDepth = min(depth, Plane);
    if (solid > 0.0) {
        vec4 clip = clipAt(camera + way * solid);
        gl_FragDepth = min(gl_FragDepth, clip.z / clip.w * 0.5 + 0.5);
    }
}
