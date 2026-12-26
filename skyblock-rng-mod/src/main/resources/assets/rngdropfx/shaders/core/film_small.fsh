#version 330

// A picture made very small, each point the mean of what it covers. x and y: the size of one point as a share of the
// picture.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec3 sum = vec3(0.0);
    for (int x = 0; x < 6; x++) {
        for (int y = 0; y < 6; y++) {
            sum += texture(Sampler0, texCoord0 + ((vec2(x, y) + 0.5) / 6.0 - 0.5) * Numbers.xy).rgb;
        }
    }
    fragColor = vec4(sum / 36.0, 1.0);
}
