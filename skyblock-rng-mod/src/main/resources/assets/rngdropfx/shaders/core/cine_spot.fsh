#version 330

// Keeps only what shines around one place of the picture, the moon for instance: the light the beams are made of.
// Red and green: the place; blue: how far around it, as a share of the picture's height.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec3 color = texture(Sampler0, texCoord0).rgb;
    float far = length((texCoord0 - vertexColor.rg) * vec2(size.x / size.y, 1.0)) / max(vertexColor.b, 0.001);
    float bright = dot(color, vec3(0.3, 0.5, 0.2));
    fragColor = vec4(color * smoothstep(0.30, 0.75, bright) * (1.0 - smoothstep(0.75, 1.0, far)), 1.0);
}
