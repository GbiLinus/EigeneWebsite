#version 330

// The boxes of the Tarantula film as the light in the cocoon sees them: everything before it on the left half of the
// picture, everything behind it on the right one. Each half of the world becomes a disc.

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
    vec3 way = Middle + AxisX * Corner.x + AxisY * Corner.y + AxisZ * Corner.z - Heart.xyz;
    far = length(way);
    way /= max(far, 1e-4);
    // Eye.w says which half is drawn: -1 before the light, 1 behind it.
    float side = way.y * Eye.w;
    vec2 place = way.xz / max(0.02, 1.0 + side) * 0.98;
    half_ = vec2(side, max(abs(place.x), abs(place.y)));
    gl_Position = vec4(place.x * 0.5 + 0.5 * Eye.w, place.y, clamp(far / 40.0, 0.0, 1.0), 1.0);
}
