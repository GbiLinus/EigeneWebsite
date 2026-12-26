#version 330

// Takes the grain out of a picture that was worked out with chance: the mean of the four by four pixels around, but
// only of those that lie as far away as this one. x and y: the size of a pixel.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    float far = texture(Sampler1, texCoord0).w;
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int y = -2; y < 2; y++) {
        for (int x = -2; x < 2; x++) {
            vec2 uv = texCoord0 + (vec2(float(x), float(y)) + 0.5) * Numbers.xy;
            float weight = 1.0 / (0.02 + abs(texture(Sampler1, uv).w - far) / max(0.5, far) * Numbers.z);
            sum += texture(Sampler0, uv).rgb * weight;
            weights += weight;
        }
    }
    fragColor = vec4(sum / weights, 1.0);
}
