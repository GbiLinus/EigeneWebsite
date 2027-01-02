#version 330

// One colour over the whole picture: x, y and z are its red, green and blue, w how much of it.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

out vec4 fragColor;

void main() {
    fragColor = Numbers;
}
