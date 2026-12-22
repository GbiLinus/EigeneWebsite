#version 330

// Out of focus like behind a lens: every point becomes a small disc, and bright points stay bright, so lamps
// turn into discs of light. Red: how big the discs are; green: the height in the picture that is in focus (0 is
// below); blue: how far around it stays sharp, 0 for the same blur everywhere. Alpha: 1 to lay the result over the
// sharp picture, where it is clear in focus; 0 to keep the picture's own outline.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const int TAPS = 24;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    float radius = vertexColor.r * 0.03;
    if (vertexColor.b > 0.004) {
        radius *= smoothstep(0.0, 1.0, abs(texCoord0.y - vertexColor.g) / vertexColor.b);
    }
    vec2 reach = vec2(radius * size.y / size.x, radius);
    vec4 sum = vec4(0.0);
    float weights = 0.0;
    // A sunflower: the taps cover the disc evenly.
    for (int i = 0; i < TAPS; i++) {
        float r = sqrt((float(i) + 0.5) / float(TAPS));
        float a = float(i) * 2.39996323;
        vec4 tap = texture(Sampler0, texCoord0 + vec2(cos(a), sin(a)) * r * reach);
        float bright = max(tap.r, max(tap.g, tap.b));
        float weight = 1.0 + 5.0 * bright * bright * bright;
        sum += tap * weight;
        weights += weight;
    }
    sum /= weights;
    fragColor = vertexColor.a > 0.5 ? vec4(sum.rgb, 1.0) * smoothstep(0.0, 0.006, radius) : sum;
}
