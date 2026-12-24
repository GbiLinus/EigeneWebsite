#version 330

// The laboratory: exposure, the soft shoulder and deep toe of film stock, cold shadows against warm lights,
// halation around bright edges, a vignette, a trace of lens fringes and moving grain. Red: exposure, 0.5 as it was
// shot, 1 four times as bright; green: how much colour is left, 1 for all; blue: height of the wide-screen bars,
// 1 for a quarter of the picture; alpha: the film stock, 0.5 with the blue shadows of a night on earth, 1 with violet.

#moj_import <minecraft:globals.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

vec3 film(vec3 x) {
    return clamp(x * (2.51 * x + 0.03) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    float bar = vertexColor.b * 0.25;
    float edge = min(texCoord0.y, 1.0 - texCoord0.y);
    float seen = smoothstep(bar - 0.5 / size.y, bar + 0.5 / size.y, edge);
    if (bar > 0.0 && seen <= 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec2 centred = texCoord0 - 0.5;
    vec2 shift = centred * dot(centred, centred) * 0.0058;
    vec3 color = vec3(texture(Sampler0, texCoord0 + shift).r, texture(Sampler0, texCoord0).g, texture(Sampler0, texCoord0 - shift).b);
    // Halation: light that went through the film and came back red around bright edges.
    float around = 0.0;
    vec2 px = vec2(size.y / size.x, 1.0) / 1080.0 * 7.0;
    for (int i = 0; i < 6; i++) {
        float a = float(i) * 1.04719755;
        vec3 tap = texture(Sampler0, texCoord0 + vec2(cos(a), sin(a)) * px).rgb;
        around += smoothstep(0.72, 1.0, dot(tap, LUMA));
    }
    color += vec3(0.16, 0.030, 0.055) * around / 6.0;

    color = pow(color, vec3(2.2)) * exp2((vertexColor.r - 0.501960784) * 4.0);
    color = film(color * 0.86);
    color = pow(color, vec3(1.0 / 2.2));
    float luma = dot(color, LUMA);
    color = mix(vec3(luma), color, vertexColor.g * 1.12);
    float violet = clamp(vertexColor.a * 2.0 - 1.0, 0.0, 1.0);
    vec3 cold = mix(vec3(0.90, 0.98, 1.08), vec3(0.90, 0.92, 1.14), violet);
    vec3 warm = mix(vec3(1.05, 1.0, 0.93), vec3(1.05, 0.995, 0.955), violet);
    color *= mix(cold, warm, smoothstep(0.08, 0.80, luma));
    // Even the darkest corner keeps a breath of light: the film has no holes.
    float toe = 1.0 - luma;
    color += mix(vec3(0.010, 0.014, 0.026), vec3(0.018, 0.013, 0.036), violet) * toe * toe;

    color *= 1.0 - 0.30 * smoothstep(0.30, 0.82, length(centred * vec2(1.0, 0.80)));
    float noise = hash(texCoord0 * size + vec2(GameTime * 7919.0, GameTime * 4241.0)) - 0.5;
    color += noise * 0.034 * (1.15 - luma);
    fragColor = vec4(clamp(color, 0.0, 1.0) * seen, 1.0);
}
