#version 330

// The soft lights behind everything in the Phoenix film, on black.

layout(std140) uniform GlowNumbers {
    // Of each light its place on the picture, how wide and how high it is in heights of the picture.
    vec4 Spots[6];
    // And its colour.
    vec4 Tints[6];
    // How much wider than high the picture is.
    vec4 Picture;
};

in vec2 texCoord0;

out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

void main() {
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 6; i++) {
        vec2 d = (texCoord0 - Spots[i].xy) * vec2(Picture.x, 1.0) / max(Spots[i].zw, vec2(0.0001));
        float r = min(1.0, length(d));
        sum += Tints[i].rgb * (1.0 - r) * (1.0 - r) * (1.0 + 2.0 * r);
    }
    // A slide this long would show its steps.
    float dither = (hash(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = vec4(max(sum + dither * step(0.0001, sum.r), 0.0), 1.0);
}
