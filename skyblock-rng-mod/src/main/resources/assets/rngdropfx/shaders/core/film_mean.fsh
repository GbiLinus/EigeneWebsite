#version 330

// A share of a picture together with how much of it is there, to add up the mean of several. x: the share.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    fragColor = texture(Sampler0, texCoord0) * Numbers.x;
}
