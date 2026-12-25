#version 330

// A piece of the picture for the singularity (cosmos.fsh) and the burning air (fire_aura.fsh) of the Phoenix film. Their
// numbers are the same at every corner. They come as numbers and not as the colour of the corners, so they may be
// greater than 1 and nothing is lost of them.

layout(std140) uniform SkyNumbers {
    vec4 Hole;
    vec4 Power;
    // What the camera sees to the right of its middle and above it, as the tangents of the angles; how far it is tilted
    // (radians); the seconds. Without the first two a ray is the place on the picture.
    vec4 View;
    // The piece, as shares of the picture: left, bottom, right, top.
    vec4 Area;
};

out vec2 ray;
flat out vec4 hole;
flat out vec4 power;
flat out float seconds;

void main() {
    // Two triangles: the corners 0 1 2 and 2 1 3.
    int corner = gl_VertexID < 3 ? gl_VertexID : gl_VertexID == 3 ? 2 : gl_VertexID == 4 ? 1 : 3;
    vec2 at = mix(Area.xy, Area.zw, vec2(corner & 1, corner >> 1));
    gl_Position = vec4(at * 2.0 - 1.0, 0.0, 1.0);
    vec2 way = (at * 2.0 - 1.0) * View.xy;
    float c = cos(View.z);
    float s = sin(View.z);
    ray = View.x > 0.0 ? vec2(way.x * c - way.y * s, way.x * s + way.y * c) : at;
    hole = Hole;
    power = Power;
    seconds = View.w;
}
