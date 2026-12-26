#version 330

// What is nearer or farther than the thing the camera looks at gets soft, as behind a big lens. x: how far away it is
// sharp; y: how big a point gets that is infinitely far away, as a share of the picture's height; z: how much wider
// than high the picture is; w: how deep around that it stays sharp.
//
// It is worked out at half the size and laid over the sharp picture: the last number of the result says how much of it is
// to be seen there.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 texCoord0;

out vec4 fragColor;

float blur(float far) {
    float off = max(0.0, abs(far - Numbers.x) - Numbers.w) / far;
    return min(0.012, off * Numbers.y);
}

void main() {
    float own = texture(Sampler1, texCoord0).w;
    float size = blur(own);
    vec3 sum = texture(Sampler0, texCoord0).rgb;
    float weights = 1.0;
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
    for (int i = 0; i < 30; i++) {
        float r = sqrt((float(i) + 0.5) / 30.0) * 0.012;
        float a = float(i) * 2.39996323 + start;
        vec2 uv = texCoord0 + vec2(cos(a) / Numbers.z, sin(a)) * r;
        float far = texture(Sampler1, uv).w;
        float other = blur(far);
        // Something sharp does not run into what lies behind it.
        float reach = far > own + 0.3 ? min(other, size) : other;
        float weight = smoothstep(r - 0.0012, r + 0.0004, reach);
        sum += texture(Sampler0, uv).rgb * weight;
        weights += weight;
    }
    // Where it is sharp itself, something soft may still reach over it.
    float soft = max(smoothstep(0.0008, 0.0026, size), clamp((weights - 1.0) / 5.0, 0.0, 1.0));
    fragColor = vec4(sum / weights, soft);
}
