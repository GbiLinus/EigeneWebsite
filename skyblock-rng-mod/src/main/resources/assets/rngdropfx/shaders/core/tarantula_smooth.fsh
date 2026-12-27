#version 330

// Evens out what rushes past, see BoxSmear: every pixel knows only a few moments of it, and its neighbours others. The
// mean of three by three pixels knows them all. A pixel's fourth number says how much of it stands still; where all of
// it does, nothing is touched. x and y: the size of a pixel.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 here = texture(Sampler0, texCoord0);
    vec3 mean = vec3(0.0);
    float weights = 0.0;
    float still = 1.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec4 there = texture(Sampler0, texCoord0 + vec2(float(x), float(y)) * Numbers.xy);
            // One glaring pixel among dark ones must not become a glaring square.
            float weight = 1.0 / (1.0 + max(there.r, max(there.g, there.b)));
            mean += there.rgb * weight;
            weights += weight;
            still = min(still, there.a);
        }
    }
    fragColor = vec4(still < 0.99 ? mean / weights : here.rgb, 1.0);
}
