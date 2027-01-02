#version 330

// An ember of the Phoenix film, a little darker from below. The black hole hides what is behind it.

layout(std140) uniform PhoenixNumbers {
    mat4 Camera;
    mat4 Model;
    vec4 Eye;
    vec4 Shadow;
};

in vec3 world;
flat in vec3 normal;
flat in vec4 color;

out vec4 fragColor;

void main() {
    if (Shadow.w > 0.0) {
        vec3 d = normalize(world - Eye.xyz);
        float along = dot(Shadow.xyz - Eye.xyz, d);
        if (length(Shadow.xyz - Eye.xyz - d * along) < Shadow.w && length(world - Eye.xyz) > along) {
            discard;
        }
    }
    float face = 0.66 + 0.30 * normal.z + 0.14 * abs(normal.x);
    vec3 tone = pow(vec3(clamp(face, 0.02, 1.1)), vec3(0.6, 1.15, 1.8));
    fragColor = vec4(min(color.rgb * tone * 1.05, 1.0), 1.0) * color.a;
}
