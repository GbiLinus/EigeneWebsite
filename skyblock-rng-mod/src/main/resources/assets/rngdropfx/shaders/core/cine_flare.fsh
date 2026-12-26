#version 330

// The streak of an anamorphic lens: bright points draw a thin line of blue violet light across the picture. x: how
// strong; y: 1 for the golden light of a warm lens.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec3 sum = vec3(0.0);
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    for (int i = -14; i <= 14; i++) {
        float d = (float(i) + start) / 14.0;
        vec3 tap = texture(Sampler0, texCoord0 + vec2(d * abs(d) * 0.34, 0.0)).rgb;
        float bright = min(tap.r, min(tap.g, tap.b));
        sum += tap * smoothstep(0.72, 1.0, bright) * (1.0 - abs(d));
    }
    fragColor = vec4(sum / 14.0 * mix(vec3(0.52, 0.42, 1.0), vec3(1.0, 0.50, 0.16), Numbers.y) * Numbers.x * 1.6, 1.0);
}
