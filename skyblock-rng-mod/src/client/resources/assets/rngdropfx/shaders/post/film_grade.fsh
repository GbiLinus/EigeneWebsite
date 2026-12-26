#version 330

// The film look: lens fringes towards the edges, a contrast curve, cool shadows and warm
// highlights, a vignette and moving grain.

#moj_import <minecraft:globals.glsl>

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform GradeConfig {
    vec4 Shadows;
    vec4 Highlights;
    float Contrast;
    float Saturation;
    float Vignette;
    float Grain;
    float Fringe;
};

in vec2 texCoord;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec2 centred = texCoord - 0.5;
    // The lens: red and blue drift apart towards the edges.
    vec2 shift = centred * dot(centred, centred) * Fringe * 8.0 / InSize;
    vec3 color;
    color.r = texture(InSampler, texCoord + shift).r;
    color.g = texture(InSampler, texCoord).g;
    color.b = texture(InSampler, texCoord - shift).b;

    float luma = dot(color, LUMA);
    color = mix(vec3(luma), color, Saturation);
    // An S-curve around the middle grey.
    color = clamp((color - 0.5) * Contrast + 0.5, 0.0, 1.0);
    color = color * color * (3.0 - 2.0 * color) * 0.35 + color * 0.65;
    // Split toning: cool shadows, warm highlights.
    luma = dot(color, LUMA);
    color *= mix(Shadows.rgb, Highlights.rgb, smoothstep(0.05, 0.85, luma));

    float edge = length(centred * vec2(1.0, 0.82));
    color *= 1.0 - Vignette * smoothstep(0.25, 0.78, edge);
    // Even the darkest pillar keeps a breath of light: the film has no holes.
    float toe = 1.0 - clamp(dot(color, LUMA) * 2.5, 0.0, 1.0);
    color += vec3(0.055, 0.040, 0.095) * toe * toe;

    float noise = hash(texCoord * InSize + vec2(GameTime * 7919.0, GameTime * 4241.0)) - 0.5;
    color += noise * Grain * (1.2 - luma);

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
