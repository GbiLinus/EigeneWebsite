#version 330

// The boxes of the Tarantula film as the lamp above the cave sees them.

#moj_import <rngdropfx:tarantula_cave.glsl>

in vec3 Corner;
in vec3 Side;
in vec3 Middle;
in vec3 AxisX;
in vec3 AxisY;
in vec3 AxisZ;
in vec4 Tint;
in vec2 Own;

out float far;
out vec2 half_;

void main() {
    vec3 world = Middle + AxisX * Corner.x + AxisY * Corner.y + AxisZ * Corner.z;
    far = dot(world - Lamp.xyz, LampWay.xyz);
    half_ = vec2(0.0);
    gl_Position = Camera * vec4(world, 1.0);
}
