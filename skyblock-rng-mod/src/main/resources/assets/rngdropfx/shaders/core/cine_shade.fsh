#version 330

// The shadow or the reflection of an actor: its outline, softened. The corners' colour is the shadow's; with a
// colour that is not black the actor itself shines through, as in a polished floor.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 px = vec2(size.y / size.x, 1.0) / 1080.0 * 5.0;
    vec4 sum = texture(Sampler0, texCoord0) * 2.0;
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.78539816;
        sum += texture(Sampler0, texCoord0 + vec2(cos(a), sin(a)) * px * (i % 2 == 0 ? 1.0 : 1.9));
    }
    sum *= 0.1;
    fragColor = vec4(sum.rgb * vertexColor.rgb, sum.a) * vertexColor.a;
}
