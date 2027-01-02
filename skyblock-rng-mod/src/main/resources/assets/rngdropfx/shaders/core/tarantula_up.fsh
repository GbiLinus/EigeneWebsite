#version 330

// Twice as wide and twice as high again, softly. x and y: the size of a pixel of the smaller picture; z: how much of it.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

vec3 look(float x, float y) {
    return texture(Sampler0, texCoord0 + vec2(x, y) * Numbers.xy).rgb;
}

void main() {
    vec3 sum = look(0.0, 0.0) * 4.0;
    sum += (look(-1.0, 0.0) + look(1.0, 0.0) + look(0.0, -1.0) + look(0.0, 1.0)) * 2.0;
    sum += look(-1.0, -1.0) + look(1.0, -1.0) + look(-1.0, 1.0) + look(1.0, 1.0);
    fragColor = vec4(sum / 16.0 * Numbers.z, 1.0);
}
