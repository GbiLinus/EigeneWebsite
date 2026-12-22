#version 330

// The smear of a moving camera while the shutter is open. Red and green: how far the picture moved, 0.5 for not at
// all, the ends for a quarter of the picture.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 way = (vertexColor.rg * 255.0 - 128.0) / 127.0 * 0.25;
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 16; i++) {
        sum += texture(Sampler0, texCoord0 + way * (float(i) / 15.0 - 0.5));
    }
    fragColor = sum / 16.0;
}
