#version 330

// What is nearer or farther than the thing the camera looks at gets soft, as behind a big lens. x: how far away it is
// sharp; y: how big a point gets that is infinitely far away, as a share of the picture's height; z: how much wider
// than high the picture is; w: how deep around that it stays sharp.
//
// It is worked out at half the size and laid over the sharp picture: the last number of the result says how much of that
// it hides, and its colour is already dimmed by as much. Each pixel looks at other places around it than its neighbours
// do; tarantula_calm.fsh takes them together afterwards, so that a speck of dust becomes a round spot and not a handful
// of dots.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 texCoord0;

out vec4 fragColor;

// So big a point gets at most, as a share of the picture's height.
const float WIDEST = 0.012;
const int LOOKS = 24;

float blur(float far) {
    float off = max(0.0, abs(far - Numbers.x) - Numbers.w) / far;
    return min(WIDEST, off * Numbers.y);
}

// How far away something is: never the mean of two things.
float depth(vec2 uv) {
    ivec2 size = textureSize(Sampler1, 0);
    return texelFetch(Sampler1, clamp(ivec2(uv * vec2(size)), ivec2(0), size - 1), 0).w;
}

void main() {
    float own = depth(texCoord0);
    float size = blur(own);
    // What gets less soft than the filter makes it stays as it is.
    float soft = smoothstep(0.9, 2.6, size * float(textureSize(Sampler1, 0).y));
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
    vec3 sum = textureLod(Sampler0, texCoord0, 0.0).rgb;
    float weights = 1.0;
    // What is nearer and out of focus reaches over everything behind it, like a veil.
    vec3 veil = vec3(0.0);
    float thick = 0.0;
    for (int i = 0; i < LOOKS; i++) {
        float r = sqrt((float(i) + 0.5) / float(LOOKS));
        float a = float(i) * 2.39996323 + start;
        vec2 way = vec2(cos(a) / Numbers.z, sin(a)) * r;
        if (soft > 0.0) {
            vec2 uv = texCoord0 + way * size;
            if (depth(uv) > own - 0.3) {
                sum += textureLod(Sampler0, uv, 0.0).rgb;
                weights += 1.0;
            }
        }
        vec2 uv = texCoord0 + way * WIDEST;
        float far = depth(uv);
        if (far < own - 0.3) {
            float other = blur(far);
            if (other > r * WIDEST) {
                float share = WIDEST * WIDEST / (other * other);
                veil += textureLod(Sampler0, uv, 0.0).rgb * share;
                thick += share;
            }
        }
    }
    float over = min(1.0, thick / float(LOOKS));
    fragColor = vec4(sum / weights * soft * (1.0 - over) + veil / max(thick, 0.0001) * over, 1.0 - (1.0 - soft) * (1.0 - over));
}
