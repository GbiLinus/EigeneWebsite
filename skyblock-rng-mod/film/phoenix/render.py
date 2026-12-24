"""A small copy of the mod's film studio, for drafts outside the game: the same shaders where the mod has them already
(singularity, fire aura, beams, streak, wave, laboratory), and new ones for boxes with a depth buffer."""
import os
import numpy as np
import moderngl

CORE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/rngdropfx/shaders/core/")

QUAD_VS = """#version 330
in vec2 at;
uniform vec4 u_hole; uniform vec4 u_power; uniform float u_seconds; uniform vec2 u_ray; uniform vec2 u_shift; uniform float u_roll;
out vec2 ray; flat out vec4 hole; flat out vec4 power; flat out float seconds; out vec2 texCoord0; out vec4 vertexColor;
void main() {
    gl_Position = vec4(at, 0.0, 1.0);
    texCoord0 = at * 0.5 + 0.5;
    vec2 q = at * u_ray + u_shift; float c = cos(u_roll), s = sin(u_roll);
    ray = u_ray.x > 0.0 ? vec2(q.x * c - q.y * s, q.x * s + q.y * c) : texCoord0;      // the camera may be tilted
    hole = u_hole; power = u_power; seconds = u_seconds; vertexColor = u_power;
}"""

BOX_VS = """#version 330
in vec3 corner; in vec3 side;
in vec3 middle; in vec3 ax; in vec3 ay; in vec3 az; in vec2 heat; in float kind; in float seed; in float order;
uniform mat4 model; uniform mat4 view; uniform mat4 proj; uniform float grow; uniform float melt; uniform float seconds; uniform vec3 heart; uniform float scatter;
out vec3 local; out vec3 reach; out vec3 world; flat out vec3 normal; flat out vec2 warm; flat out float what; flat out float dice; flat out vec3 which;
flat out float fresh;
out float dist;

float hash(float n) { return fract(sin(n * 127.1 + 311.7) * 43758.5453); }
mat3 spin(vec3 a, float r) {
    a = normalize(a); float c = cos(r), s = sin(r); vec3 t = (1.0 - c) * a;
    return mat3(c + t.x * a.x, t.x * a.y + s * a.z, t.x * a.z - s * a.y, t.y * a.x - s * a.z, c + t.y * a.y, t.y * a.z + s * a.x,
                t.z * a.x + s * a.y, t.z * a.y - s * a.x, c + t.z * a.z);
}
void main() {
    reach = vec3(length(ax), length(ay), length(az));
    local = corner * reach;
    vec3 m = middle;
    vec3 off = ax * corner.x + ay * corner.y + az * corner.z;
    vec3 n = side.x * ax / reach.x + side.y * ay / reach.y + side.z * az / reach.z;
    fresh = 0.0;
    if (grow < 1.5) {
        // It builds itself from the heart to the tips: every box flies in, spins and snaps into its place.
        float p = clamp((grow - order * 0.92) / 0.16, 0.0, 1.0);
        float q = 1.0 - pow(1.0 - p, 3.0);
        vec3 d = normalize(vec3(hash(seed + 1.3), hash(seed + 2.7), hash(seed + 4.1)) - 0.5 + 0.001);
        vec3 from = heart + (m - heart) * 0.45 + d * scatter * (0.30 + 0.70 * hash(seed + 9.0));
        float swirl = (1.0 - q) * 2.6;
        vec3 way = from - heart;
        way = spin(vec3(0.2, 0.1, 1.0), swirl) * way;
        m = mix(heart + way, m, q);
        mat3 turn = spin(d, (1.0 - q) * 5.0);
        float size = p <= 0.0 ? 0.0 : mix(0.30, 1.0, q) * (1.0 + 0.35 * sin(min(1.0, p) * 3.14159) * step(0.5, p));
        off = turn * off * size;
        n = turn * n;
        fresh = (1.0 - q) + 0.8 * exp(-max(0.0, grow - order * 0.92 - 0.16) * 14.0) * step(1.0, p);
    }
    vec4 w = model * vec4(m + off, 1.0);
    world = w.xyz;
    normal = normalize(mat3(model) * n);
    warm = heat; what = kind; dice = seed; which = abs(side);
    vec4 v = view * w;
    dist = -v.z;
    gl_Position = proj * v;
}"""

BOX_FS = """#version 330
in vec3 local; in vec3 reach; in vec3 world; flat in vec3 normal; flat in vec2 warm; flat in float what; flat in float dice; flat in vec3 which;
flat in float fresh;
in float dist;
uniform vec3 eye; uniform float pixel; uniform float seconds; uniform float glow; uniform vec3 keyDir; uniform vec3 keyColor;
uniform vec3 rimDir; uniform vec3 rimColor; uniform vec3 lowColor; uniform vec3 headColor; uniform int stage; uniform float flow; uniform float alpha; uniform float white;
uniform vec4 shadow;   // the black hole: whatever lies behind it is hidden
out vec4 fragColor;

float hash(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }
float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); vec2 o = vec2(0.0, 1.0);
    return mix(mix(mix(hash(i), hash(i + o.yxx), f.x), mix(hash(i + o.xyx), hash(i + o.yyx), f.x), f.y),
               mix(mix(hash(i + o.xxy), hash(i + o.yxy), f.x), mix(hash(i + o.xyy), hash(i + o.yyy), f.x), f.y), f.z);
}
const vec3 RAMP[9] = vec3[9](vec3(1.0, 0.980, 0.880), vec3(1.0, 0.925, 0.660), vec3(1.0, 0.835, 0.370), vec3(1.0, 0.690, 0.200), vec3(1.0, 0.520, 0.105),
                             vec3(0.960, 0.345, 0.085), vec3(0.850, 0.205, 0.090), vec3(0.660, 0.105, 0.115), vec3(0.430, 0.045, 0.110));
vec3 ramp(float heat) {
    float x = clamp(heat, 0.0, 1.0) * 8.0; int i = int(min(7.0, floor(x)));
    return mix(RAMP[i], RAMP[i + 1], x - float(i));
}
void main() {
    if (shadow.w > 0.0) {
        vec3 d = normalize(world - eye);
        float along = dot(shadow.xyz - eye, d);
        float miss = length(shadow.xyz - eye - d * along);
        if (miss < shadow.w && length(world - eye) > along) discard;
    }
    // The two ways across this face, from the middle of the box.
    vec2 at = which.x > 0.5 ? local.yz : which.y > 0.5 ? local.xz : local.xy;
    vec2 half_ = which.x > 0.5 ? reach.yz : which.y > 0.5 ? reach.xz : reach.xy;
    // Whole pixels on every face, like a texture that was made for it.
    vec2 count = max(vec2(1.0), floor(half_ * 2.0 / pixel + 0.5));
    vec2 cell = floor(clamp((at / half_ * 0.5 + 0.5), 0.0, 0.9999) * count);
    float dot_ = hash(vec3(cell, dice * 97.0 + dot(which, vec3(1.0, 2.0, 3.0))));
    float along = which.x > 0.5 ? (local.x > 0.0 ? 1.0 : 0.0) : (cell.x + 0.5) / count.x;
    float heat = mix(warm.x, warm.y, along);
    vec3 n = normal;
    vec3 back = normalize(eye - world);
    if (stage == 0) {
        // The raw model: grey blocks in one light.
        float light = 0.30 + 0.62 * max(0.0, dot(n, normalize(vec3(-0.35, -0.6, 0.75)))) + 0.10 * max(0.0, -n.z);
        vec2 px = fwidth(at) + 1e-6; vec2 far = (half_ - abs(at)) / px;
        float line = 1.0 - smoothstep(0.6, 1.6, min(far.x, far.y));
        fragColor = vec4(mix(vec3(0.74, 0.72, 0.76) * light, vec3(1.0, 0.62, 0.22), line * 0.75), 1.0) * alpha;
        return;
    }
    vec3 color;
    float light = 0.0;
    if (what > 0.5 && what < 1.5) {
        color = mix(vec3(0.16, 0.020, 0.015), vec3(0.34, 0.05, 0.02), dot_);
        heat = 1.0;
    } else if (what > 1.5 && what < 2.5) {
        fragColor = vec4(1.0, 0.98, 0.90, 1.0) * alpha;
        return;
    } else if (what > 2.5 && what < 3.5) {
        color = mix(vec3(1.0, 0.86, 0.42), vec3(0.86, 0.50, 0.10), heat + (dot_ - 0.5) * 0.25);
    } else if (what > 3.5) {
        // The pet's head as a stand-in, drawn for this draft: the game shows the real one.
        ivec2 c8 = ivec2(clamp((at / half_ * 0.5 + 0.5) * 8.0, 0.0, 7.99));
        const int FACE[64] = int[64](3,2,2,2,2,2,2,3, 2,2,1,1,1,1,2,2, 2,1,1,5,5,1,1,2, 7,6,1,5,5,1,6,7, 7,7,0,0,0,0,7,7, 2,1,0,0,0,0,1,2, 3,2,1,1,1,1,2,3, 4,3,2,3,3,2,3,4);
        const int SIDE[64] = int[64](4,3,3,3,3,3,3,4, 3,3,2,2,2,2,3,3, 3,2,2,1,1,2,2,3, 3,2,1,1,1,1,2,3, 3,2,1,0,0,1,2,3, 3,2,2,1,1,2,2,3, 4,3,2,2,2,2,3,4, 4,4,3,3,3,3,4,4);
        bool face = which.y > 0.5 && local.y < 0.0;
        int k = face ? FACE[c8.y * 8 + c8.x] : SIDE[c8.y * 8 + c8.x];
        heat = k == 0 ? 0.04 : k == 1 ? 0.24 : k == 2 ? 0.46 : k == 3 ? 0.68 : 0.88;
        heat += (hash(vec3(c8, dice + dot(which, vec3(1.0, 2.0, 3.0)))) - 0.5) * 0.10;
        color = k == 5 ? vec3(1.0, 0.62, 0.10) : k == 6 ? vec3(1.0, 0.98, 0.90) : k == 7 ? vec3(0.22, 0.03, 0.02) : ramp(heat);
    } else {
        // Flames run through the feathers from the root to the tip, pixel by pixel.
        float run = noise(vec3(dice * 57.0 + along * 1.6 - seconds * 1.5, dice * 31.0 + cell.y * 0.35, seconds * 0.7));
        heat += (dot_ - 0.5) * 0.11 - flow * smoothstep(0.56, 0.86, run) * 0.24 * smoothstep(0.12, 0.45, heat);
        // Steps of colour instead of a slide.
        heat = floor(clamp(heat, 0.0, 1.0) * 14.0 + 0.5) / 14.0;
        color = ramp(heat);
        light = flow * smoothstep(0.55, 0.9, run) * 0.25;
    }
    // A lamp, the fire behind it, the glow from below, and the light that burns inside. Shade turns yellow into
    // orange and orange into red: yellow that only gets darker looks green.
    float key = max(0.0, dot(n, keyDir));
    float rim = max(0.0, dot(n, rimDir));
    float hot = 1.0 - clamp(heat, 0.0, 1.0);
    vec3 lamp = (0.34 + 0.12 * n.z + 0.06 * abs(n.y)) * headColor + key * keyColor + lowColor * max(0.0, -n.z);
    float much = dot(lamp, vec3(0.35, 0.40, 0.25));
    much = mix(much, 1.0, glow * (0.12 + 0.36 * hot * hot));
    vec3 tone = pow(vec3(clamp(much, 0.02, 1.0)), vec3(0.50, 1.22, 2.50));
    vec3 lit = color * tone * mix(vec3(1.0), lamp / max(0.02, dot(lamp, vec3(0.333))), 0.35);
    lit += rim * rimColor * (0.25 + 0.75 * color);
    float edgeOn = pow(1.0 - max(0.0, dot(n, back)), 3.0);
    lit += rimColor * edgeOn * 0.14 + color * light;
    // Every block has an edge that catches the light.
    vec2 far = (half_ - abs(at));
    float thick = pixel * 0.55;
    vec2 px = fwidth(at) + 1e-6;
    float edge = 1.0 - smoothstep(thick - px.x, thick + px.x, min(far.x, far.y));
    float fade = clamp(1.6 - max(px.x, px.y) / pixel * 1.8, 0.0, 1.0);
    lit *= 1.0 + edge * fade * mix(-0.16, 0.26, step(0.0, n.z + 0.35 * dot(n, keyDir)));
    lit = mix(lit, vec3(1.0, 0.94, 0.74), clamp(fresh, 0.0, 1.0) * 0.85);
    lit = mix(lit, mix(lit, vec3(1.0, 0.80, 0.42), 0.35) * 1.5 + vec3(0.16, 0.08, 0.02), white);
    lit = lit / (1.0 + 0.10 * lit);
    fragColor = vec4(min(lit, 1.0), 1.0) * alpha;
}"""

EMBER_VS = """#version 330
in vec3 corner; in vec3 side;
in vec4 spot; in vec4 turn; in vec4 tint; in vec3 pull;
uniform mat4 view; uniform mat4 proj;
out vec3 world; flat out vec3 normal; flat out vec4 color; out vec3 at;
void main() {
    vec3 a = normalize(turn.xyz + 1e-5); float c = cos(turn.w), s = sin(turn.w); vec3 t = (1.0 - c) * a;
    mat3 r = mat3(c + t.x * a.x, t.x * a.y + s * a.z, t.x * a.z - s * a.y, t.y * a.x - s * a.z, c + t.y * a.y, t.y * a.z + s * a.x,
                  t.z * a.x + s * a.y, t.z * a.y - s * a.x, c + t.z * a.z);
    vec3 o = r * corner * spot.w;
    vec3 w = spot.xyz + o - pull * step(dot(o, pull), 0.0);
    world = w; normal = r * side; color = tint; at = corner;
    gl_Position = proj * view * vec4(w, 1.0);
}"""

EMBER_FS = """#version 330
in vec3 world; flat in vec3 normal; flat in vec4 color; in vec3 at;
uniform vec3 eye; uniform vec4 shadow; uniform float alpha; uniform float raw;
out vec4 fragColor;
void main() {
    if (shadow.w > 0.0) {
        vec3 d = normalize(world - eye);
        float along = dot(shadow.xyz - eye, d);
        if (length(shadow.xyz - eye - d * along) < shadow.w && length(world - eye) > along) discard;
    }
    float face = 0.66 + 0.30 * normal.z + 0.14 * abs(normal.x);
    if (raw > 0.5) { fragColor = vec4(vec3(0.62, 0.60, 0.64) * (0.45 + 0.4 * max(0.0, normal.z) + 0.25 * abs(normal.x)), 1.0) * step(0.05, color.a); return; }
    vec3 tone = pow(vec3(clamp(face, 0.02, 1.1)), vec3(0.6, 1.15, 1.8));
    fragColor = vec4(min(color.rgb * tone * 1.05, 1.0), 1.0) * color.a * alpha;
}"""

BLUR_FS = """#version 330
uniform sampler2D Sampler0; uniform vec2 step_; in vec2 texCoord0; out vec4 fragColor;
void main() {
    vec4 sum = vec4(0.0); float w = 0.0;
    for (int i = -6; i <= 6; i++) { float k = exp(-float(i * i) / 14.0); sum += texture(Sampler0, texCoord0 + step_ * float(i)) * k; w += k; }
    fragColor = sum / w;
}"""

BRIGHT_FS = """#version 330
uniform sampler2D Sampler0; uniform float low; in vec2 texCoord0; out vec4 fragColor;
void main() {
    vec2 px = 1.0 / vec2(textureSize(Sampler0, 0));
    vec3 c = vec3(0.0);
    for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) c += texture(Sampler0, texCoord0 + (vec2(x, y) * 2.0 - 1.0) * px).rgb * 0.25;
    float m = max(c.r, max(c.g, c.b));
    fragColor = vec4(c * smoothstep(low, 1.0, m), 1.0);
}"""

COPY_FS = """#version 330
uniform sampler2D Sampler0; uniform vec4 tint; in vec2 texCoord0; out vec4 fragColor;
void main() { fragColor = texture(Sampler0, texCoord0) * tint; }"""

GLOW_FS = """#version 330
// Soft light at a place, squashed or not.
uniform vec4 spot; uniform vec4 tint; uniform float aspect; in vec2 texCoord0; out vec4 fragColor;
float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
void main() {
    vec2 d = (texCoord0 - spot.xy) * vec2(aspect, 1.0) / vec2(spot.z, spot.w);
    float r = length(d);
    float g = r < 1.0 ? (1.0 - r) * (1.0 - r) * (1.0 + 2.0 * r) : 0.0;
    fragColor = vec4(tint.rgb * tint.a * g + (hash(gl_FragCoord.xy) - 0.5) / 255.0, 0.0);
}"""


def patch(name, source):
    """What the final film will change in the mod's own shaders."""
    if name == "cosmos.fsh":
        here = os.path.dirname(os.path.abspath(__file__))
        i = source.index("        if (power.b > 0.004) {"); j = source.index("        p = q;\n", i)
        source = source[:i] + open(here + "/cosmos_beam.txt").read() + source[j:]
        source = source.replace("// What one ray brings to the eye.\n", open(here + "/cosmos_hill.txt").read())
    if name == "cine_shock.fsh":
        # The front of the wave in the colour of the fire.
        a = source
        source = source.replace("vec3(0.80, 0.66, 1.0)", "vec3(1.0, 0.42, 0.10)")
        b = source
        # Its fringes are red outside and never blue.
        source = source.replace("push * 0.86", "push * 1.12").replace("push * 1.14", "push")
        assert a != b != source
    if name == "cine_grade.fsh":
        # A third film stock for fire (alpha 0): its shadows are neutral, and yellow that gets darker turns into orange
        # instead of olive.
        a = source
        source = source.replace("    color *= mix(cold, warm, smoothstep(0.08, 0.80, luma));\n", """    float fire = clamp(1.0 - vertexColor.a * 2.0, 0.0, 1.0);
    cold = mix(cold, vec3(0.99, 0.96, 0.99), fire);
    color *= mix(cold, warm, smoothstep(0.08, 0.80, luma));
    float yellow = smoothstep(0.12, 0.50, (color.g - color.b) / max(color.g, 0.001));
    float most = color.r * mix(0.46, GOLD, smoothstep(0.28, 0.97, color.r));
    color.g = mix(color.g, min(color.g, most), yellow * fire);
    color.g = mix(color.g, min(color.g, color.r), fire);      // the fringes of the lens stay in the colours of fire
    color.b = mix(color.b, min(color.b, color.g), fire);
""")
        source = source.replace("vec3(0.018, 0.013, 0.036), violet) * toe * toe;", "vec3(0.018, 0.013, 0.036), violet) * toe * toe * (1.0 - fire) + vec3(0.013, 0.010, 0.013) * fire * toe * toe;")
        assert source.count("fire") >= 5
        # Grain without rows: the old one repeats every fifty pixels.
        i = source.index("    p = fract(p * vec2(123.34, 456.21));"); j = source.index("}", i)
        source = source[:i] + "    vec3 q = fract(vec3(p.xyx) * 0.1031);\n    q += dot(q, q.yzx + 33.33);\n    return fract((q.x + q.y) * q.z);\n" + source[j:]
        source = source.replace("GOLD", "0.86")
    return source


def unit(v):
    v = np.asarray(v, float)
    return v / max(1e-9, np.linalg.norm(v))


def look_at(eye, target, up=(0, 0, 1), roll=0.0):
    eye, target = np.asarray(eye, float), np.asarray(target, float)
    b = unit(eye - target)
    r = unit(np.cross(up, b))
    u = np.cross(b, r)
    if roll:
        r, u = r * np.cos(roll) + u * np.sin(roll), u * np.cos(roll) - r * np.sin(roll)
    m = np.eye(4)
    m[0, :3], m[1, :3], m[2, :3] = r, u, b
    m[:3, 3] = -m[:3, :3] @ eye
    return m


def perspective(fov, aspect, near=0.02, far=200.0):
    f = 1 / np.tan(np.radians(fov) / 2)
    m = np.zeros((4, 4))
    m[0, 0], m[1, 1] = f / aspect, f
    m[2, 2], m[2, 3], m[3, 2] = (far + near) / (near - far), 2 * far * near / (near - far), -1
    return m


def gl(m):
    return np.asarray(m, np.float32).T.tobytes()


class Look:
    """What the camera and the laboratory do with a moment; the same numbers as the mod's CinemaStage.Look."""

    def __init__(self, **k):
        self.key = ((0.35, -0.50, 0.80), (0.60, 0.56, 0.50))
        self.rim = ((0.2, 0.9, 0.35), (0.55, 0.22, 0.06))
        self.low = (0.32, 0.05, 0.02)
        self.head = (0.95, 0.92, 0.95)
        self.glow = 0.62
        self.flow = 1.0
        self.aura = 1.0
        self.aura_dir = None        # angle on the picture, radians against the clock from the right
        self.aura_reach = 0.30
        self.hole = None            # (radius, power ring, white, beams)
        self.cloud = (0.0, 0.0)     # radius, light
        self.spin = 0.0
        self.glows = []             # (x, y, w, h, r, g, b, a) soft lights on the picture, behind everything
        self.bloom = 0.36
        self.shafts = 0.0
        self.shaft_at = (0.5, 0.5)
        self.shaft_clear = 0.85
        self.flare = 0.35
        self.shock = None           # x, y, radius, strength
        self.exposure = 0.0
        self.colour = 1.0
        self.bars = 0.0
        self.white = 0.0
        self.black = 0.0
        self.scatter = 0.65
        self.heat = 0.0             # 1: white hot
        self.stage = 4              # how far it is rendered: 0 blocks, 1 colours, 2 light, 3 fire, 4 done
        self.__dict__.update(k)


class Studio:
    def __init__(self, width, height, samples=4, cosmos=0, scale=1.0):
        self.c = moderngl.create_standalone_context(backend="egl", require=330)
        self.w, self.h, self.samples, self.cosmos_quality, self.cosmos_scale = width, height, samples, cosmos, scale
        c = self.c
        read = lambda n: patch(n, open(CORE + n).read().replace("#moj_import <minecraft:globals.glsl>", "uniform float GameTime;"))
        self.quad = c.buffer(np.array([-1, -1, 1, -1, -1, 1, 1, 1], np.float32).tobytes())
        self.programs = {}
        for name, source in {"cosmos": read("cosmos.fsh"), "aura": read("fire_aura.fsh"), "grade": read("cine_grade.fsh"), "flare": read("cine_flare.fsh"),
                             "shafts": read("cine_shafts.fsh"), "shock": read("cine_shock.fsh"), "blur": BLUR_FS, "bright": BRIGHT_FS, "copy": COPY_FS,
                             "glow": GLOW_FS}.items():
            p = c.program(vertex_shader=QUAD_VS, fragment_shader=source)
            self.programs[name] = (p, c.vertex_array(p, [(self.quad, "2f", "at")]))
        self.box = c.program(vertex_shader=BOX_VS, fragment_shader=BOX_FS)
        self.ember = c.program(vertex_shader=EMBER_VS, fragment_shader=EMBER_FS)
        v = []
        for axis in range(3):
            for s in (-1, 1):
                n = np.zeros(3); n[axis] = s
                a = np.zeros(3); a[(axis + 1) % 3] = 1
                b = np.zeros(3); b[(axis + 2) % 3] = 1
                quad = [n - a - b, n + a - b, n + a + b, n - a + b]
                if s < 0:
                    quad = quad[::-1]
                for i in (0, 1, 2, 0, 2, 3):
                    v += [*quad[i], *n]
        self.cube = c.buffer(np.array(v, np.float32).tobytes())
        self.t = {}

    def target(self, name, w=None, h=None, depth=False, samples=0, dtype="f1"):
        w, h = w or self.w, h or self.h
        key = (name, w, h)
        if key not in self.t:
            tex = self.c.texture((w, h), 4, dtype=dtype) if not samples else self.c.renderbuffer((w, h), 4, samples=samples, dtype=dtype)
            if not samples:
                tex.filter = (moderngl.LINEAR, moderngl.LINEAR)
                tex.repeat_x = tex.repeat_y = False
            d = self.c.depth_renderbuffer((w, h), samples=samples) if depth else None
            self.t[key] = (self.c.framebuffer([tex], d), tex)
        return self.t[key]

    def run(self, program, into, sources=(), blend=None, **uniforms):
        p, vao = self.programs[program]
        into.use()
        for i, s in enumerate(sources):
            s.use(i)
            if f"Sampler{i}" in p:
                p[f"Sampler{i}"] = i
        defaults = {"u_hole": (0, 0, 0, 0), "u_power": (0, 0, 0, 0), "u_seconds": 0.0, "u_ray": (0, 0), "u_shift": (0, 0), "u_roll": 0.0}
        for k, v in {**defaults, **uniforms}.items():
            if k in p:
                p[k] = v
        self.c.disable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)
        if blend:
            self.c.enable(moderngl.BLEND)
            self.c.blend_func = blend
        else:
            self.c.disable(moderngl.BLEND)
        vao.render(moderngl.TRIANGLE_STRIP)
        self.c.disable(moderngl.BLEND)

    ADD = (moderngl.ONE, moderngl.ONE)
    OVER = (moderngl.ONE, moderngl.ONE_MINUS_SRC_ALPHA)

    def draw_boxes(self, rows, model, view, proj, eye, look, seconds, pixel, grow, heart, stage, shadow=(0, 0, 0, 0), alpha=1.0):
        if not len(rows):
            return
        p = self.box
        data = self.c.buffer(np.ascontiguousarray(rows, np.float32).tobytes())
        vao = self.c.vertex_array(p, [(self.cube, "3f 3f", "corner", "side"),
                                      (data, "3f 3f 3f 3f 2f 1f 1f 1f /i", "middle", "ax", "ay", "az", "heat", "kind", "seed", "order")], skip_errors=True)
        values = {"model": gl(model), "view": gl(view), "proj": gl(proj)}
        for k, v in values.items():
            p[k].write(v)
        plain = {"white": look.heat, "scatter": look.scatter, "grow": grow, "melt": 0.0, "seconds": seconds, "heart": tuple(heart), "eye": tuple(eye), "pixel": pixel, "glow": look.glow, "flow": look.flow,
                 "keyDir": tuple(unit(look.key[0])), "keyColor": look.key[1], "rimDir": tuple(unit(look.rim[0])), "rimColor": look.rim[1], "lowColor": look.low,
                 "headColor": look.head, "stage": stage, "alpha": alpha, "shadow": tuple(shadow)}
        for k, v in plain.items():
            if k in p:
                p[k] = v
        vao.render(moderngl.TRIANGLES, instances=len(rows))
        vao.release()
        data.release()

    def draw_embers(self, rows, view, proj, eye, shadow=(0, 0, 0, 0), alpha=1.0, stage=4):
        if rows is None or not len(rows):
            return
        p = self.ember
        data = self.c.buffer(np.ascontiguousarray(rows, np.float32).tobytes())
        vao = self.c.vertex_array(p, [(self.cube, "3f 3f", "corner", "side"), (data, "4f 4f 4f 3f /i", "spot", "turn", "tint", "pull")], skip_errors=True)
        p["view"].write(gl(view))
        p["proj"].write(gl(proj))
        for k, v in {"eye": tuple(eye), "shadow": tuple(shadow), "alpha": alpha, "raw": 1.0 if stage == 0 else 0.0}.items():
            if k in p:
                p[k] = v
        vao.render(moderngl.TRIANGLES, instances=len(rows))
        vao.release()
        data.release()

    def shot(self, moments, look, seconds, pixel=0.0125):
        """One frame. moments: list of (camera, birds, embers) across the open shutter;
        camera = (eye, target, fov, roll); birds = list of (rows, model, grow, heart); embers = rows of 12 floats or None."""
        c = self.c
        aspect = self.w / self.h
        film, film_t = self.target("film", depth=True)
        # 1. The set: black, soft lights, the singularity.
        film.use()
        c.clear(0, 0, 0, 1)
        for x, y, w, h, r, g, b, a in (look.glows if look.stage >= 2 else []):
            self.run("glow", film, blend=self.ADD, spot=(x, y, w, h), tint=(r, g, b, a), aspect=aspect)
        cam = moments[-1][0]
        eye, target, fov, roll = cam
        shadow = (0, 0, 0, 0)
        if (look.hole or look.cloud[1] > 0.002) and look.stage >= 1:
            k = np.tan(np.radians(fov) / 2)
            e = np.asarray(eye, float)
            d = np.linalg.norm(e)
            down = np.arcsin(e[2] / d)
            around = np.arctan2(e[0], -e[1])
            size, ring, white, beams = look.hole or (0, 0, 0, 0)
            sw, sh = max(2, int(self.w * self.cosmos_scale)), max(2, int(self.h * self.cosmos_scale))
            cf, ct = self.target("cosmos", sw, sh)
            # The eye of the shader is 20 units away.
            self.run("cosmos", cf, u_hole=(size * 20 / d, down, around, look.cloud[0] * 20 / d), u_power=(ring, white, beams, look.cloud[1]),
                     u_seconds=(seconds % 900) + 1000.0 * self.cosmos_quality, u_ray=(k * aspect, k), u_shift=(0, 0), u_roll=roll)
            self.run("copy", film, [ct], blend=self.ADD, tint=(1, 1, 1, 1))
            if size > 0:
                shadow = (0, 0, 0, size * 2.45)
        # 2. The actors, averaged over the open shutter.
        n = len(moments)
        ms, _ = self.target("ms", depth=True, samples=self.samples)
        bird, bird_t = self.target("bird")
        layer, layer_t = self.target("layer", dtype="f2")
        layer.use()
        c.clear(0, 0, 0, 0)
        one, one_t = self.target("one")
        for (cam_, birds, embers, props) in moments:
            eye, target, fov, roll = cam_
            view, proj = look_at(eye, target, roll=roll), perspective(fov, aspect)
            ms.use()
            c.clear(0, 0, 0, 0, depth=1.0)
            c.enable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)
            for rows, model, grow, heart in birds:
                self.draw_boxes(rows, model, view, proj, eye, look, seconds, pixel, grow, heart, 0 if look.stage == 0 else 1)
            c.disable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)
            c.copy_framebuffer(bird, ms)
            one.use()
            c.clear(0, 0, 0, 0)
            if look.stage >= 3 and look.aura > 0.01 and birds:
                m = birds[0][1]
                at = proj @ view @ np.append((m @ np.array([0, 0, 0, 1]))[:3], 1)
                x, y = at[0] / at[3] * 0.5 + 0.5, at[1] / at[3] * 0.5 + 0.5
                size = max(0.05, np.linalg.norm(m[:3, 0]) / (2 * np.tan(np.radians(fov) / 2) * max(0.1, at[3])))
                angle = look.aura_dir if look.aura_dir is not None else np.pi / 2
                self.run("aura", one, [bird_t], blend=self.OVER, u_hole=(x, y, size, look.aura_reach), u_power=((angle / (2 * np.pi)) % 1.0, look.aura, 0.0, 1.0),
                         u_seconds=seconds)
            self.run("copy", one, [bird_t], blend=self.OVER, tint=(1, 1, 1, 1))
            if look.stage >= 3 and look.aura > 0.01 and birds:
                self.run("aura", one, [bird_t], blend=self.OVER, u_hole=(x, y, size, look.aura_reach), u_power=((angle / (2 * np.pi)) % 1.0, look.aura, 1.0, 1.0),
                         u_seconds=seconds)
            self.run("copy", layer, [one_t], blend=self.ADD, tint=(1 / n,) * 4)
            if props or (embers is not None and len(embers)):
                # The embers with the depth of the birds.
                ms.use()
                c.clear(0, 0, 0, 0, depth=1.0)
                c.enable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)
                for rows, model, grow, heart in birds:
                    self.draw_boxes(rows, model, view, proj, eye, look, seconds, pixel, grow, heart, 0, alpha=0.0)
                for rows, model, grow, heart in props:
                    self.draw_boxes(rows, model, view, proj, eye, look, seconds, pixel, grow, heart, 0 if look.stage == 0 else 1)
                self.draw_embers(embers, view, proj, eye, shadow, stage=look.stage)
                c.disable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)
                c.copy_framebuffer(bird, ms)
                self.run("copy", layer, [bird_t], blend=self.OVER if n == 1 else self.ADD, tint=(1 / n,) * 4)
        self.run("copy", film, [layer_t], blend=self.OVER, tint=(1, 1, 1, 1))
        if look.stage < 4:
            return film_t
        # 3. The beams.
        if look.shafts > 0.01:
            half, half_t = self.target("half", self.w // 2, self.h // 2)
            soft, soft_t = self.target("soft", self.w // 2, self.h // 2)
            self.run("bright", half, [film_t], low=0.55)
            self.run("shafts", soft, [half_t], u_power=((look.shaft_at[0] + 0.25) / 1.5, (look.shaft_at[1] + 0.25) / 1.5, look.shaft_clear, look.shafts))
            self.run("copy", film, [soft_t], blend=self.ADD, tint=(1, 1, 1, 1))
        # 4. The glass.
        if look.bloom > 0.01:
            sums = []
            source = film_t
            w, h = self.w, self.h
            for i in range(6):
                w, h = max(8, w // 2), max(8, h // 2)
                a, at_ = self.target(f"b{i}", w, h, dtype="f2")
                b, bt = self.target(f"c{i}", w, h, dtype="f2")
                if i == 0:
                    self.run("bright", a, [source], low=0.55)
                else:
                    self.run("copy", a, [source], tint=(1, 1, 1, 1))
                self.run("blur", b, [at_], step_=(1.0 / w, 0))
                self.run("blur", a, [bt], step_=(0, 1.0 / h))
                sums.append((a, at_))
                source = at_
            for i, (_, tex) in enumerate(sums):
                k = look.bloom * (0.20, 0.22, 0.22, 0.20, 0.17, 0.14)[i]
                self.run("copy", film, [tex], blend=self.ADD, tint=(k, k * 0.92, k * 0.86, 0))
        other, other_t = self.target("other")
        if look.flare > 0.01:
            half, half_t = self.target("half", self.w // 2, self.h // 2)
            self.run("flare", half, [film_t], u_power=(look.flare, 1.0, 0, 1))
            self.run("copy", film, [half_t], blend=self.ADD, tint=(1, 1, 1, 0))
        if look.shock and look.shock[3] > 0.01:
            x, y, r, s = look.shock
            self.run("shock", other, [film_t], u_power=(x, y, r / 1.6, s))
            self.run("copy", film, [other_t], tint=(1, 1, 1, 1))
        if look.white > 0.003 or look.black > 0.003:
            v = look.white
            self.run("glow", film, blend=self.ADD, spot=(0.5, 0.5, 9.0, 9.0), tint=(v, 0.95 * v ** 2.7, 0.85 * v ** 4.6, 1.0), aspect=aspect)
        self.run("grade", other, [film_t], u_power=(0.501960784 + look.exposure / 4, look.colour, look.bars * 4, 0.0), GameTime=(seconds * 0.05) % 1.0)
        if look.black > 0.003:
            k = 1 - look.black
            self.run("copy", film, [other_t], tint=(k, k, k, 1))
            return film_t
        return other_t

    def read(self, tex):
        fb = self.c.framebuffer([tex])
        data = np.frombuffer(fb.read(components=3), np.uint8).reshape(self.h, self.w, 3)[::-1]
        fb.release()
        return data


def frame(position, forward=(1, 0, 0), up=(0, 0, 1), scale=1.0, bank=0.0):
    """Puts the model somewhere: x along forward, z as close to up as it goes, rolled by bank."""
    f = unit(forward)
    l = unit(np.cross(up, f))
    u = np.cross(f, l)
    if bank:
        l, u = l * np.cos(bank) + u * np.sin(bank), u * np.cos(bank) - l * np.sin(bank)
    m = np.eye(4)
    m[:3, 0], m[:3, 1], m[:3, 2], m[:3, 3] = f * scale, l * scale, u * scale, position
    return m
