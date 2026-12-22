#version 330

// A wave of pressure that runs through the air: the picture behind it bends like behind a lens. Red and green: its
// middle; blue: its radius; alpha: its strength.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 aspect = vec2(size.x / size.y, 1.0);
    vec2 from = (texCoord0 - vertexColor.rg) * aspect;
    float far = length(from);
    float radius = vertexColor.b * 1.6;
    float width = 0.05 + 0.10 * vertexColor.b;
    float x = (far - radius) / width;
    float wave = exp(-x * x) * vertexColor.a;
    vec2 push = from / max(far, 0.0001) / aspect * wave * 0.055;
    vec3 color = vec3(texture(Sampler0, texCoord0 - push * 0.86).r, texture(Sampler0, texCoord0 - push).g, texture(Sampler0, texCoord0 - push * 1.14).b);
    // The front of the wave catches the light.
    color += vec3(0.80, 0.66, 1.0) * exp(-(x - 0.7) * (x - 0.7) * 5.0) * vertexColor.a * 0.10;
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
