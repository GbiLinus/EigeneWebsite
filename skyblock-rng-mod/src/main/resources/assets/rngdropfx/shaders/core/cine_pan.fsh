#version 330

// The smear of a moving camera while the shutter is open. x and y: how far the picture moved, as shares of it.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 16; i++) {
        sum += texture(Sampler0, texCoord0 + Numbers.xy * (float(i) / 15.0 - 0.5));
    }
    fragColor = sum / 16.0;
}
