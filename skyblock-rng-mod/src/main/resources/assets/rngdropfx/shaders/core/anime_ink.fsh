#version 330

// Only the outline of a picture, filled with one colour: silhouettes and afterimages.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float a = texture(Sampler0, texCoord0).a * vertexColor.a;
    if (a < 0.004) {
        discard;
    }
    fragColor = vec4(vertexColor.rgb * a, a);
}
