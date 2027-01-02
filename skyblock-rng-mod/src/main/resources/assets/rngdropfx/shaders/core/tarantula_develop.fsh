#version 330

// Makes a picture out of the light of the Tarantula film: the glow around what is bright, the soft shoulder of film
// stock, cold shadows, a little less light towards the corners, and grain.

layout(std140) uniform DevelopNumbers {
    // How bright, how much glow, how much of the picture is white, how much of it is there.
    vec4 Light;
    // The colour of the white, and the seconds of the film.
    vec4 White;
    // How much wider than high it is, the corners, how much colour, the grain.
    vec4 Look;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 texCoord0;

out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

void main() {
    vec2 q = texCoord0 - 0.5;
    vec2 split = q * dot(q, q) * 0.0050;
    vec3 c = vec3(texture(Sampler0, texCoord0 + split).r, texture(Sampler0, texCoord0).g, texture(Sampler0, texCoord0 - split).b);
    c += texture(Sampler1, texCoord0).rgb * Light.y;
    c *= Light.x;
    vec2 far = q * vec2(min(1.0, Look.x / 1.7778), 1.0);
    c *= 1.0 - Look.y * smoothstep(0.10, 0.62, dot(far, far) * 1.6);
    // Very bright light bleaches its colour a little.
    float most = max(c.r, max(c.g, c.b));
    c = mix(c, vec3(most), 0.10 * smoothstep(1.0, 9.0, most));
    c = c * (2.51 * c + 0.03) / (c * (2.43 * c + 0.59) + 0.14);
    c = pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2));
    float grey = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(grey), c, Look.z);
    // Even the darkest corner keeps a breath of light: the film has no holes.
    c += vec3(0.013, 0.010, 0.026) * (1.0 - grey) * (1.0 - grey);
    // A dark yellow would look green: what gets darker turns red first.
    float yellow = smoothstep(0.02, 0.20, min(c.r, c.g) - c.b) * (1.0 - smoothstep(0.45, 0.80, c.r));
    c.g = mix(c.g, min(c.g, c.r * 0.66 + c.b * 0.34), yellow);
    c = mix(c, White.rgb, Light.z);
    c += (hash(gl_FragCoord.xy + fract(White.w * 7.13) * 311.0) - 0.5) * Look.w * (1.1 - grey);
    fragColor = vec4(clamp(c, 0.0, 1.0) * Light.w, 1.0);
}
