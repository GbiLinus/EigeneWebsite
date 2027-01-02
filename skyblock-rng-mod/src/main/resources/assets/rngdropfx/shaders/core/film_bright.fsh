#version 330

// Only what shines in a picture, on black. x: from how bright on.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec3 color = texture(Sampler0, texCoord0).rgb;
    float most = max(color.r, max(color.g, color.b));
    fragColor = vec4(color * smoothstep(Numbers.x, 1.0, most), 1.0);
}
