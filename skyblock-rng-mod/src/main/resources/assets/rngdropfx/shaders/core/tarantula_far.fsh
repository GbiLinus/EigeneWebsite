#version 330

// How far away a light sees something.

in float far;
in vec2 half_;

out vec4 fragColor;

void main() {
    if (half_.x < -0.03 || half_.y > 0.999) {
        discard;
    }
    fragColor = vec4(far, 0.0, 0.0, 1.0);
}
