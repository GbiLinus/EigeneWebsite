#version 330

// The light of a picture, to be added to another one. x: how much of it.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    fragColor = vec4(texture(Sampler0, texCoord0).rgb * Numbers.x, 1.0);
}
