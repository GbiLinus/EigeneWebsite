#version 330

// A finished film on the screen: its own colours and nothing else. Only how much of it is there, the alpha of the
// corners, is taken from them, never their colour.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    fragColor = vec4(texture(Sampler0, texCoord0).rgb, vertexColor.a);
}
