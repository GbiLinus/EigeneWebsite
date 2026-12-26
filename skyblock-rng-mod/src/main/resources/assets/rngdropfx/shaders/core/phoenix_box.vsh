#version 330

// One of the boxes the phoenix is made of. Corner and Side are those of a cube from -1 to 1; everything else belongs to
// the box: its middle and its three half axes, the heat at both ends of its first axis, and of its own what it is, a
// random number and its place in the order in which the phoenix is built.

layout(std140) uniform PhoenixNumbers {
    mat4 Camera;
    mat4 Model;
    // The eye, and the seconds of the film.
    vec4 Eye;
    // The black hole hides what is behind it: its middle and its radius.
    vec4 Shadow;
    // How much of the phoenix is built (2: all of it), how far away its boxes start, how white hot it is, the size of a pixel.
    vec4 Build;
    // How much it glows from inside, how strongly flames run through its feathers.
    vec4 Burn;
    vec4 KeyWay;
    vec4 KeyColor;
    vec4 RimWay;
    vec4 RimColor;
    vec4 LowColor;
    vec4 HeadColor;
};

in vec3 Corner;
in vec3 Side;
in vec3 Middle;
in vec3 AxisX;
in vec3 AxisY;
in vec3 AxisZ;
in vec2 Heat;
in vec3 Own;

out vec3 local;
out vec3 reach;
out vec3 world;
flat out vec3 normal;
flat out vec2 warm;
flat out vec2 kind;
flat out vec3 facing;
flat out float fresh;

const vec3 HEART = vec3(0.05, 0.0, 0.0);

float hash(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453);
}

mat3 spin(vec3 a, float r) {
    a = normalize(a);
    float c = cos(r);
    float s = sin(r);
    vec3 t = (1.0 - c) * a;
    return mat3(c + t.x * a.x, t.x * a.y + s * a.z, t.x * a.z - s * a.y,
            t.y * a.x - s * a.z, c + t.y * a.y, t.y * a.z + s * a.x,
            t.z * a.x + s * a.y, t.z * a.y - s * a.x, c + t.z * a.z);
}

void main() {
    reach = vec3(length(AxisX), length(AxisY), length(AxisZ));
    local = Corner * reach;
    vec3 middle = Middle;
    vec3 off = AxisX * Corner.x + AxisY * Corner.y + AxisZ * Corner.z;
    vec3 n = Side.x * AxisX / reach.x + Side.y * AxisY / reach.y + Side.z * AxisZ / reach.z;
    fresh = 0.0;
    if (Build.x < 1.5) {
        // It builds itself from the heart to the tips: every box flies in, spins and snaps into its place.
        float seed = Own.y;
        float late = Build.x - Own.z * 0.92;
        float p = clamp(late / 0.16, 0.0, 1.0);
        float q = 1.0 - pow(1.0 - p, 3.0);
        vec3 d = normalize(vec3(hash(seed + 1.3), hash(seed + 2.7), hash(seed + 4.1)) - 0.499);
        vec3 way = (middle - HEART) * 0.45 + d * Build.y * (0.30 + 0.70 * hash(seed + 9.0));
        way = spin(vec3(0.2, 0.1, 1.0), (1.0 - q) * 2.6) * way;
        middle = mix(HEART + way, middle, q);
        mat3 turn = spin(d, (1.0 - q) * 5.0);
        float size = p <= 0.0 ? 0.0 : mix(0.30, 1.0, q) * (1.0 + 0.35 * sin(p * 3.14159) * step(0.5, p));
        off = turn * off * size;
        n = turn * n;
        fresh = (1.0 - q) + 0.8 * exp(-max(0.0, late - 0.16) * 14.0) * step(1.0, p);
    }
    vec4 at = Model * vec4(middle + off, 1.0);
    world = at.xyz;
    normal = normalize(mat3(Model) * n);
    warm = Heat;
    kind = Own.xy;
    facing = abs(Side);
    gl_Position = Camera * at;
}
