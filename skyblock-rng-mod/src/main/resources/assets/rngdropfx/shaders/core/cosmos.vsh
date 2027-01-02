#version 330

// Passes a corner's place on the picture and the numbers of the scene, which are the same at all four corners.

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in float LineWidth;

out vec2 ray;
flat out vec4 hole;
flat out vec4 power;
flat out float seconds;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    ray = UV0;
    hole = vec4(ivec4(UV1, UV2)) / 2048.0;
    // Ring, white, beams and cloud.
    power = Color;
    seconds = LineWidth;
}
