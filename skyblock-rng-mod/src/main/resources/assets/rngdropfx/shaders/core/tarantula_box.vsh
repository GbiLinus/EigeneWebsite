#version 330

// One of the boxes the Tarantula film is made of. Corner and Side are those of a cube from -1 to 1; everything else
// belongs to the box: its middle and its three half axes, its colour and how much it shines, and of its own what it is
// made of and a random number.

#moj_import <rngdropfx:tarantula_cave.glsl>

in vec3 Corner;
in vec3 Side;
in vec3 Middle;
in vec3 AxisX;
in vec3 AxisY;
in vec3 AxisZ;
in vec4 Tint;
in vec2 Own;

out vec3 local;
out vec3 world;
flat out vec3 reach;
flat out vec3 facing;
flat out vec3 wayX;
flat out vec3 wayY;
flat out vec3 wayZ;
flat out vec4 tint;
flat out vec2 own;
#ifdef RUSHING
// A box that rushes past is there several times, see BoxSmear: from where to where the pixels go that show this one. And
// how fast it is: 1 stands still, 0 has as many copies as there can be.
flat out vec3 share;
#endif

void main() {
    reach = max(vec3(length(AxisX), length(AxisY), length(AxisZ)), vec3(1e-6));
    local = Corner;
    facing = Side;
    wayX = AxisX / reach.x;
    wayY = AxisY / reach.y;
    wayZ = AxisZ / reach.z;
    tint = Tint;
    own = Own;
#ifdef RUSHING
    float copy = floor(Own.x / 8192.0);
    own.x -= copy * 8192.0;
    float many = max(1.0, floor(copy / 32.0));
    share = vec3((mod(copy, 32.0) + vec2(0.0, 1.0)) / many, 1.0 - many / 32.0);
#endif
    world = Middle + AxisX * Corner.x + AxisY * Corner.y + AxisZ * Corner.z;
    gl_Position = Camera * vec4(world, 1.0);
}
