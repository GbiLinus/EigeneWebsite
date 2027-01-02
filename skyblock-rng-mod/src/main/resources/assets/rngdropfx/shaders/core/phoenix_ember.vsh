#version 330

// A glowing ember of the Phoenix film: a cube that tumbles, drawn out along the way it went while the shutter was open.
// Spot is its place and half its size, Turn the axis and the angle it is turned by, Pull that way.

layout(std140) uniform PhoenixNumbers {
    mat4 Camera;
    mat4 Model;
    vec4 Eye;
    vec4 Shadow;
};

in vec3 Corner;
in vec3 Side;
in vec4 Spot;
in vec4 Turn;
in vec3 Pull;
in vec4 Tint;

out vec3 world;
flat out vec3 normal;
flat out vec4 color;

void main() {
    vec3 a = normalize(Turn.xyz + 1e-5);
    float c = cos(Turn.w);
    float s = sin(Turn.w);
    vec3 t = (1.0 - c) * a;
    mat3 turned = mat3(c + t.x * a.x, t.x * a.y + s * a.z, t.x * a.z - s * a.y,
            t.y * a.x - s * a.z, c + t.y * a.y, t.y * a.z + s * a.x,
            t.z * a.x + s * a.y, t.z * a.y - s * a.x, c + t.z * a.z);
    vec3 off = turned * Corner * Spot.w;
    world = Spot.xyz + off - Pull * step(dot(off, Pull), 0.0);
    normal = turned * Side;
    color = Tint;
    gl_Position = Camera * vec4(world, 1.0);
}
