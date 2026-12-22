#version 330

// Beams of light through haze: the picture holds only what shines, with everything that stands in front of it in
// black; here the light is dragged away from its source. Red and green: the source; blue: how much of the source's
// own face is left free of them, so it keeps its detail. The strength is the corners' alpha.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const int TAPS = 28;
const float REACH = 0.9;

void main() {
    vec2 source = vertexColor.rg * 1.5 - 0.25;
    vec2 way = (source - texCoord0) * REACH;
    // Every pixel starts a little further on, so the taps do not show as steps.
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 sum = vec3(0.0);
    float weight = 1.0;
    float weights = 0.0;
    for (int i = 0; i < TAPS; i++) {
        vec2 at = texCoord0 + way * (float(i) + start) / float(TAPS);
        sum += texture(Sampler0, at).rgb * weight;
        weights += weight;
        weight *= 0.955;
    }
    vec3 beam = max(vec3(0.0), sum / weights - texture(Sampler0, texCoord0).rgb * vertexColor.b);
    fragColor = vec4(beam * vertexColor.a, 1.0);
}
