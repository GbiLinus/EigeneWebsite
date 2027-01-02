#version 330

// One triangle that covers the whole picture. It is made up here and read from no buffer: a step of a film has no
// corners, so nothing can be wrong with their colours.

out vec2 texCoord0;

void main() {
    vec2 uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
    texCoord0 = uv;
}
