#version 330

// The finish of the anime look: a thin veil of light over bright parts, colours from cold shadows to pink
// lights, a little more contrast and a soft vignette. No grain and no lens faults: it is drawn, not filmed.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

void main() {
    vec3 color = texture(Sampler0, texCoord0).rgb;
    float luma = dot(color, LUMA);
    color = mix(vec3(luma), color, 1.16);
    color = mix(color, color * color * (3.0 - 2.0 * color), 0.4);
    // Cold above, warm magenta below, only in the darker tones.
    vec3 wash = mix(vec3(0.34, 0.05, 0.36), vec3(0.05, 0.09, 0.36), smoothstep(0.1, 0.9, texCoord0.y));
    color += wash * 0.20 * (1.0 - smoothstep(0.0, 0.55, luma));
    color *= mix(vec3(0.97, 0.96, 1.06), vec3(1.05, 1.0, 1.03), smoothstep(0.1, 0.8, luma));
    vec2 centred = (texCoord0 - 0.5) * vec2(1.0, 0.85);
    color *= 1.0 - 0.34 * smoothstep(0.32, 0.75, length(centred));
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
