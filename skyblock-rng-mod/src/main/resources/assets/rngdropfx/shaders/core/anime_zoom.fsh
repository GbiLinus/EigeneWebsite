#version 330

// Streaks away from a point, as if the camera rushed at it, and colours that drift apart. Red and green: the
// point; blue: how far the streaks reach; alpha: how far red and blue drift apart.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 way = vertexColor.rg - texCoord0;
    float reach = vertexColor.b * 0.35;
    float drift = vertexColor.a * 0.03;
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int i = 0; i < 12; i++) {
        float f = float(i) / 11.0;
        float w = 1.0 - 0.6 * f;
        vec2 at = texCoord0 + way * reach * f;
        sum += w * vec3(texture(Sampler0, at + way * drift).r, texture(Sampler0, at).g, texture(Sampler0, at - way * drift).b);
        weights += w;
    }
    fragColor = vec4(sum / weights, 1.0);
}
