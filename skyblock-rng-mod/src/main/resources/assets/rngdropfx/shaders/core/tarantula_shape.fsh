#version 330

// Where the boxes of the Tarantula film are and how they lie: the way a face looks, and how far from the camera it is.
// Where nothing is, it says 60.

#moj_import <rngdropfx:tarantula_cave.glsl>

in vec3 local;
in vec3 world;
flat in vec3 reach;
flat in vec3 facing;
flat in vec3 wayX;
flat in vec3 wayY;
flat in vec3 wayZ;
flat in vec4 tint;
flat in vec2 own;

out vec4 fragColor;

void main() {
    // The outer layer of the player's skin is full of holes.
    if (own.x > 999.5 && tint.a > 0.5) {
        discard;
    }
    fragColor = vec4(normalize(facing.x * wayX + facing.y * wayY + facing.z * wayZ), length(world - Eye.xyz));
}
