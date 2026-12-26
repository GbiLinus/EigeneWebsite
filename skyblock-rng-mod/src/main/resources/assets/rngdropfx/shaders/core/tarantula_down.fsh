#version 330

// Half as wide and half as high, for the glow around bright things. x and y: the size of a pixel of the bigger
// picture; z: from how bright on, 0 for everything.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

vec3 look(float x, float y) {
    vec3 c = texture(Sampler0, texCoord0 + vec2(x, y) * Numbers.xy).rgb;
    if (Numbers.z > 0.0) {
        float most = max(c.r, max(c.g, c.b));
        c *= max(0.0, most - Numbers.z) / max(most, 0.001);
        // A single very bright pixel must not flicker.
        c /= 1.0 + most * 0.08;
    }
    return c;
}

void main() {
    vec3 sum = look(0.0, 0.0) * 0.125;
    sum += (look(-1.0, -1.0) + look(1.0, -1.0) + look(-1.0, 1.0) + look(1.0, 1.0)) * 0.125;
    sum += (look(-2.0, 0.0) + look(2.0, 0.0) + look(0.0, -2.0) + look(0.0, 2.0)) * 0.0625;
    sum += (look(-2.0, -2.0) + look(2.0, -2.0) + look(-2.0, 2.0) + look(2.0, 2.0)) * 0.03125;
    fragColor = vec4(sum, 1.0);
}
