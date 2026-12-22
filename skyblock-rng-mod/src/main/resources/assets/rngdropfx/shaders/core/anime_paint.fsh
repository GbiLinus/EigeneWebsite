#version 330

// The set as a painted background: every pixel takes the calmest of the areas around it (a Kuwahara
// filter), so textures melt into flat strokes while edges stay sharp. Then a few tones and stronger colours.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const int RADIUS = 3;

void quarter(vec2 px, vec2 way, out vec3 mean, out float spread) {
    vec3 sum = vec3(0.0);
    vec3 squares = vec3(0.0);
    for (int x = 0; x <= RADIUS; x++) {
        for (int y = 0; y <= RADIUS; y++) {
            vec3 c = texture(Sampler0, texCoord0 + vec2(x, y) * way * px).rgb;
            sum += c;
            squares += c * c;
        }
    }
    float n = float((RADIUS + 1) * (RADIUS + 1));
    mean = sum / n;
    vec3 v = abs(squares / n - mean * mean);
    spread = v.r + v.g + v.b;
}

void main() {
    vec2 px = 1.0 / vec2(textureSize(Sampler0, 0));
    vec3 color = vec3(0.0);
    float weights = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 way = vec2((i & 1) == 0 ? 1.0 : -1.0, (i & 2) == 0 ? 1.0 : -1.0);
        vec3 mean;
        float spread;
        quarter(px, way, mean, spread);
        float w = 1.0 / (1.0 + pow(spread * 900.0, 4.0));
        color += mean * (w + 0.0001);
        weights += w + 0.0001;
    }
    color /= weights;

    float luma = dot(color, LUMA);
    // Seven tones with soft steps between them.
    float tone = luma * 7.0;
    float stepped = (floor(tone) + smoothstep(0.32, 0.68, fract(tone))) / 7.0;
    color *= mix(1.0, stepped / max(luma, 0.004), 0.75);
    luma = dot(color, LUMA);
    color = mix(vec3(luma), color, 1.0 + 0.45 * vertexColor.r);
    // Dusk: the darker a place, the more violet.
    color *= mix(vec3(0.78, 0.66, 1.22), vec3(1.0, 0.92, 1.04), smoothstep(0.1, 0.75, luma));
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
