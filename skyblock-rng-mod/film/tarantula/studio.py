"""A small renderer for drafts: lit boxes with a shadow, light shafts, glow. Boxes are rows of 18 numbers, see box()."""
import moderngl
import numpy as np

BOX_VS = """#version 330
in vec3 p; in vec3 n;
in vec3 c; in vec3 ax; in vec3 ay; in vec3 az; in vec3 col; in float emi; in float px; in float seed;
uniform mat4 u_view;
out vec3 P; out vec3 N; out vec3 L; flat out vec3 F; flat out vec3 C; flat out float E; flat out float X; flat out float S;
void main() {
    P = c + p.x * ax + p.y * ay + p.z * az;
    N = normalize(n.x * ax + n.y * ay + n.z * az);
    L = p * vec3(length(ax), length(ay), length(az)); F = n; C = col; E = emi; X = px; S = seed;
    gl_Position = u_view * vec4(P, 1.0);
}"""

LIGHT = """
uniform sampler2D u_shade; uniform mat4 u_sun; uniform vec3 u_lamp; uniform vec3 u_aim; uniform vec3 u_moon;
float moon(vec3 q) {
    vec4 s = u_sun * vec4(q, 1.0); vec3 k = s.xyz / s.w * 0.5 + 0.5;
    float open = (k.x < 0.0 || k.y < 0.0 || k.x > 1.0 || k.y > 1.0) ? 1.0 : step(k.z - 0.0006, texture(u_shade, k.xy).r);
    float a = dot(normalize(q - u_lamp), normalize(u_aim - u_lamp));
    return open * smoothstep(0.90, 0.965, a);
}
"""

BOX_FS = """#version 330
in vec3 P; in vec3 N; in vec3 L; flat in vec3 F; flat in vec3 C; flat in float E; flat in float X; flat in float S;
uniform vec3 u_eye; uniform vec3 u_core; uniform vec3 u_glow; uniform vec3 u_flash;
""" + LIGHT + """
out vec4 o;
float hash(vec3 q) { q = fract(q * vec3(0.1031, 0.1030, 0.0973)); q += dot(q, q.yxz + 33.33); return fract((q.x + q.y) * q.z); }
void main() {
    vec3 col = C;
    if (X > 0.0) {
        vec3 cell = floor(L * X + F * 0.01 + 100.0);
        col *= 0.74 + 0.46 * hash(cell + S * 91.0) + 0.14 * hash(floor(cell / 3.0) + S * 17.0);
    }
    vec3 l = normalize(u_lamp - P);
    vec3 light = u_moon * max(dot(N, l), 0.0) * moon(P + N * 0.02);
    vec3 d = u_core - P; float r = length(d);
    light += u_glow * (max(dot(N, d / r), 0.0) * 0.85 + 0.15) / (0.35 + r * r * 0.55);
    light += vec3(0.10, 0.12, 0.24) * pow(max(dot(N, normalize(vec3(0.5, 0.75, 0.45))), 0.0), 1.5);
    light += vec3(0.020, 0.018, 0.040) * (1.2 + 0.8 * N.z);
    light += u_flash * max(dot(N, normalize(u_eye - P)), 0.0);
    vec3 v = normalize(u_eye - P);
    light += (u_moon * 0.06 + u_glow * 0.10 / (1.0 + r * r)) * pow(1.0 - max(dot(N, v), 0.0), 3.0);
    vec3 c = col * light + C * E;
    float far = 1.0 - exp(-pow(length(P - u_eye) * 0.058, 2.0));
    o = vec4(mix(c, vec3(0.006, 0.005, 0.014), E > 0.5 ? far * 0.5 : far), 1.0);
}"""

SHADE_FS = "#version 330\nvoid main() {}"
FULL_VS = "#version 330\nout vec2 uv; void main() { uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2); gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0); }"

AIR_FS = """#version 330
in vec2 uv; out vec4 o; uniform sampler2D u_depth; uniform mat4 u_back; uniform vec3 u_eye; uniform vec3 u_core; uniform vec3 u_glow; uniform float u_t;
""" + LIGHT + """
void main() {
    vec4 q = u_back * vec4(uv * 2.0 - 1.0, texture(u_depth, uv).r * 2.0 - 1.0, 1.0); vec3 end = q.xyz / q.w;
    vec3 way = end - u_eye; float len = min(length(way), 24.0); way = normalize(way);
    float start = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
    float m = 0.0;
    for (int i = 0; i < 22; i++) m += moon(u_eye + way * len * (float(i) + start) / 22.0);
    vec3 c = u_moon * m / 22.0 * len * 0.0017;
    float b = dot(u_core - u_eye, way); float h = max(0.12, sqrt(max(0.0, dot(u_core - u_eye, u_core - u_eye) - b * b)));
    c += u_glow * 0.007 * (atan((len - b) / h) + atan(b / h)) / h;
    o = vec4(c, 1.0);
}"""

BRIGHT_FS = """#version 330
in vec2 uv; out vec4 o; uniform sampler2D a; void main() { vec3 c = texture(a, uv).rgb; float l = max(c.r, max(c.g, c.b)); o = vec4(c * smoothstep(0.9, 1.9, l), 1.0); }"""
BLUR_FS = """#version 330
in vec2 uv; out vec4 o; uniform sampler2D a; uniform vec2 d;
void main() { vec3 s = vec3(0.0); float w = 0.0; for (int i = -6; i <= 6; i++) { float k = exp(-float(i * i) / 14.0); s += k * texture(a, uv + d * float(i)).rgb; w += k; } o = vec4(s / w, 1.0); }"""
RAYS_FS = """#version 330
in vec2 uv; out vec4 o; uniform sampler2D a; uniform vec2 at;
void main() { vec3 s = vec3(0.0); float k = 1.0; float j = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
    for (int i = 0; i < 30; i++) { s += k * texture(a, mix(uv, at, (float(i) + j) / 30.0 * 0.92)).rgb; k *= 0.955; } o = vec4(s / 30.0, 1.0); }"""
END_FS = """#version 330
in vec2 uv; out vec4 o; uniform sampler2D pic; uniform sampler2D air; uniform sampler2D g1; uniform sampler2D g2; uniform sampler2D rays;
uniform float u_rays; uniform float u_white; uniform float u_fade; uniform float u_t;
float h(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233)) + u_t * 7.13) * 43758.5453); }
void main() {
    vec2 q = uv - 0.5; float split = 0.0025 * dot(q, q) * 4.0;
    vec3 c = vec3(texture(pic, uv + q * split).r, texture(pic, uv).g, texture(pic, uv - q * split).b);
    c += texture(air, uv).rgb + texture(g1, uv).rgb * 0.40 + texture(g2, uv).rgb * 0.45 + texture(rays, uv).rgb * u_rays;
    c *= 1.0 - 0.85 * dot(q, q);
    c = c * (2.51 * c + 0.03) / (c * (2.43 * c + 0.59) + 0.14);
    c = pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
    c += (h(gl_FragCoord.xy) - 0.5) * 0.030;
    o = vec4(mix(c, vec3(1.0, 0.97, 0.92), u_white) * u_fade, 1.0);
}"""


def unit(v):
    v = np.asarray(v, float); return v / max(1e-9, np.linalg.norm(v))


def look_at(eye, to, roll=0.0):
    f = unit(np.subtract(to, eye)); s = unit(np.cross(f, [np.sin(roll), 0, np.cos(roll)])); u = np.cross(s, f)
    m = np.eye(4); m[0, :3], m[1, :3], m[2, :3] = s, u, -f; m[:3, 3] = -m[:3, :3] @ np.asarray(eye, float); return m


def perspective(fov, aspect, near, far):
    k = 1 / np.tan(np.radians(fov) / 2); m = np.zeros((4, 4))
    m[0, 0], m[1, 1], m[2, 2], m[2, 3], m[3, 2] = k / aspect, k, (far + near) / (near - far), 2 * far * near / (near - far), -1; return m


def box(c, ax, ay, az, col, emi=0.0, px=8.0, seed=0.0):
    """Middle, three half axes, colour, how much it shines, pixels per block, a number for its pattern."""
    return np.concatenate([c, ax, ay, az, col, [emi, px, seed]])


class Studio:
    def __init__(self, w, h):
        self.w, self.h = w, h
        g = self.g = moderngl.create_standalone_context(backend="egl")
        faces = []
        for k in range(3):
            for s in (-1, 1):
                a, b = [(1, 2), (2, 0), (0, 1)][k]
                quad = []
                for u, v in ((-1, -1), (1, -1), (1, 1), (-1, -1), (1, 1), (-1, 1)):
                    p = [0, 0, 0]; p[k], p[a], p[b] = s, u * s, v; n = [0, 0, 0]; n[k] = s; quad.append(p + n)
                faces += quad
        self.cube = g.buffer(np.array(faces, "f4").tobytes())
        self.many = g.buffer(reserve=18 * 4 * 24000, dynamic=True)
        self.box = g.program(vertex_shader=BOX_VS, fragment_shader=BOX_FS)
        self.shade = g.program(vertex_shader=BOX_VS, fragment_shader=SHADE_FS)
        layout = (self.many, "3f 3f 3f 3f 3f 1f 1f 1f/i", "c", "ax", "ay", "az", "col", "emi", "px", "seed")
        self.box_vao = g.vertex_array(self.box, [(self.cube, "3f 3f", "p", "n"), layout])
        self.shade_vao = g.vertex_array(self.shade, [(self.cube, "3f 3x4", "p"), (self.many, "3f 3f 3f 3f 6x4/i", "c", "ax", "ay", "az")])
        full = lambda fs: (lambda p: (p, g.vertex_array(p, [])))(g.program(vertex_shader=FULL_VS, fragment_shader=fs))
        self.air, self.bright, self.blur, self.rays, self.end = map(full, (AIR_FS, BRIGHT_FS, BLUR_FS, RAYS_FS, END_FS))
        def tex(w, h, t="f2"):
            x = g.texture((w, h), 4 if t == "f2" else 3, dtype=t); x.repeat_x = x.repeat_y = False; return x
        self.depth = g.depth_texture((w, h)); self.depth.compare_func = ""; self.shadow = g.depth_texture((1024, 1024)); self.shadow.compare_func = ""
        self.depth.filter = self.shadow.filter = (moderngl.NEAREST, moderngl.NEAREST)
        self.pic = tex(w, h); self.f_pic = g.framebuffer([self.pic], self.depth); self.f_shade = g.framebuffer(depth_attachment=self.shadow)
        half, small = (w // 2, h // 2), (w // 4, h // 4)
        self.t = {k: tex(*s) for k, s in dict(air=half, b=half, r=half, a1=small, a2=small, c1=(w // 12, h // 12), c2=(w // 12, h // 12)).items()}
        self.f = {k: g.framebuffer([v]) for k, v in self.t.items()}
        self.out = tex(w, h, "f1"); self.f_out = g.framebuffer([self.out])

    def set(self, prog, **values):
        for k, v in values.items():
            if k in prog:
                prog[k].value = tuple(np.asarray(v, "f4").T.ravel()) if np.ndim(v) == 2 else (tuple(map(float, v)) if np.ndim(v) else v)

    def full(self, pair, to, textures, **values):
        prog, vao = pair; to.use()
        for i, (name, t) in enumerate(textures.items()):
            t.use(i); self.set(prog, **{name: i})
        self.set(prog, **values); vao.render(moderngl.TRIANGLES, 3)

    def draw(self, boxes, eye, to, fov, roll, t, lamp, aim, moon, core, glow, flash, rays, white, fade):
        g = self.g; self.many.orphan(); self.many.write(boxes.astype("f4").tobytes()); n = len(boxes)
        view = perspective(fov, self.w / self.h, 0.1, 60) @ look_at(eye, to, roll)
        sun = perspective(46, 1, 2.0, 24) @ look_at(lamp, np.add(aim, [0.001, 0.01, 0]))
        g.enable(moderngl.DEPTH_TEST); g.disable(moderngl.BLEND)
        self.f_shade.use(); self.f_shade.clear(depth=1.0); self.set(self.shade, u_view=sun); self.shade_vao.render(moderngl.TRIANGLES, 36, instances=n)
        self.f_pic.use(); self.f_pic.clear(0.006, 0.005, 0.014, 1, 1.0); self.shadow.use(0)
        common = dict(u_sun=sun, u_lamp=lamp, u_aim=aim, u_moon=moon, u_eye=eye, u_core=core, u_glow=glow)
        self.set(self.box, u_view=view, u_shade=0, u_flash=flash, **common); self.box_vao.render(moderngl.TRIANGLES, 36, instances=n)
        g.disable(moderngl.DEPTH_TEST); T, F = self.t, self.f
        self.full(self.air, F["air"], dict(u_depth=self.depth, u_shade=self.shadow), u_back=np.linalg.inv(view), u_t=t, **common)
        self.full(self.bright, F["b"], dict(a=self.pic))
        for src, a, b in (("b", "a1", "a2"), ("a1", "c1", "c2")):
            w, h = T[a].size; self.full(self.blur, F[b], dict(a=T[src]), d=(1 / w, 0)); self.full(self.blur, F[a], dict(a=T[b]), d=(0, 1 / h))
        at = view @ np.append(core, 1); at = at[:2] / at[3] * 0.5 + 0.5
        self.full(self.rays, F["r"], dict(a=T["b"]), at=at)
        self.full(self.end, self.f_out, dict(pic=self.pic, air=T["air"], g1=T["a1"], g2=T["c1"], rays=T["r"]), u_rays=rays, u_white=white, u_fade=fade, u_t=t % 10)
        return np.frombuffer(self.out.read(), np.uint8).reshape(self.h, self.w, 3)[::-1]
