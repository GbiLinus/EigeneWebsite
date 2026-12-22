#version 330

// Wet paint: the baked picture holds how light falls on it (red, already multiplied with its cover), its gloss (green)
// and its cover (alpha). The colour of the paint comes with the corners; the gloss stays white over any of them.

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 paint = texture(Sampler0, texCoord0);
    if (paint.a == 0.0) {
        discard;
    }
    // Paint in the shade is not greyer but deeper in its colour.
    vec3 color = vertexColor.rgb * mix(vertexColor.rgb / max(vertexColor.a, 0.004), vec3(1.0), 0.45 + 0.55 * paint.r / paint.a);
    vec3 lit = min(color * paint.r + vertexColor.a * paint.g, vec3(vertexColor.a));
    fragColor = vec4(lit, vertexColor.a * paint.a) * ColorModulator;
}
