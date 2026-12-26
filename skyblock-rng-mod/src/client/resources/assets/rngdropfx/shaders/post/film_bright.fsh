#version 330

// Keeps the bright parts of the picture for the bloom, with a soft knee so the glow fades in.

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BrightConfig {
    float Threshold;
    float Knee;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 color = texture(InSampler, texCoord).rgb;
    float brightness = max(color.r, max(color.g, color.b));
    float soft = clamp(brightness - Threshold + Knee, 0.0, 2.0 * Knee);
    soft = soft * soft / (4.0 * Knee + 0.0001);
    float weight = max(soft, brightness - Threshold) / max(brightness, 0.0001);
    fragColor = vec4(color * weight, 1.0);
}
