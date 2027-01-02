#version 330

// The finished frame made smaller for a clip: the average of the pixels each pixel of the clip covers.

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // How much of the frame one pixel of the clip covers.
    vec2 covered = abs(vec2(dFdx(texCoord0.x), dFdy(texCoord0.y)));
    // One look between the pixels already mixes two of them each way.
    vec2 looks = clamp(ceil(covered * vec2(textureSize(Sampler0, 0)) * 0.5 - 0.01), vec2(1.0), vec2(4.0));
    vec3 sum = vec3(0.0);
    for (float y = 0.5; y < looks.y; y += 1.0) {
        for (float x = 0.5; x < looks.x; x += 1.0) {
            sum += texture(Sampler0, texCoord0 + (vec2(x, y) / looks - 0.5) * covered).rgb;
        }
    }
    fragColor = vec4(sum / (looks.x * looks.y), 1.0);
}
