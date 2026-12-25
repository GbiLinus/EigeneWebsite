#version 330

// An impact frame: for a moment the picture is only ink and paper. x: how much of it; y: where ink ends
// and paper begins; z above a half: the other way round.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float luma(vec2 at) {
    return dot(texture(Sampler0, at).rgb, LUMA);
}

void main() {
    vec2 px = max(1.0, float(textureSize(Sampler0, 0).y) / 480.0) / vec2(textureSize(Sampler0, 0));
    vec3 color = texture(Sampler0, texCoord0).rgb;
    float l = dot(color, LUMA);
    float edge = length(vec2(luma(texCoord0 + vec2(px.x, 0.0)) - luma(texCoord0 - vec2(px.x, 0.0)),
            luma(texCoord0 + vec2(0.0, px.y)) - luma(texCoord0 - vec2(0.0, px.y))));
    float paper = smoothstep(Numbers.y - 0.02, Numbers.y + 0.02, l);
    float middle = smoothstep(Numbers.y * 0.45, Numbers.y * 0.5, l) * (1.0 - paper);
    float line = smoothstep(0.16, 0.24, edge);
    if (Numbers.z > 0.5) {
        paper = 1.0 - paper;
    }
    paper = mix(paper, 1.0 - paper, line);
    vec3 two = mix(vec3(0.03, 0.0, 0.07), vec3(1.0, 0.97, 1.0), paper);
    two = mix(two, vec3(0.78, 0.13, 0.98), middle * (1.0 - line) * 0.85);
    fragColor = vec4(mix(color, two, Numbers.x), 1.0);
}
