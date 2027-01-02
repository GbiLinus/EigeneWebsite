#version 330

// Evens out what rushes past, see BoxSmear: every pixel knows only a few moments of it, and its neighbours others. The
// mean of three by three pixels knows more of them, and done again with pixels that are three apart it knows them all.
// A pixel's fourth number says how fast it is: 1 stands still.
// x and y: the way from one of the nine pixels to the next. z: what is slower than this stays as it is. w: 1 in the end.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec3 here = texture(Sampler0, texCoord0).rgb;
    vec3 mean = vec3(0.0);
    float still = 1.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec4 there = texture(Sampler0, texCoord0 + vec2(float(x), float(y)) * Numbers.xy);
            mean += there.rgb;
            still = min(still, there.a);
        }
    }
    fragColor = vec4(still < Numbers.z ? mean / 9.0 : here, max(still, Numbers.w));
}
