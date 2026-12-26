#version 330

// How open every place of the Tarantula film's cave is: in a corner, under the spider and where a foot stands on the
// ground less of the light arrives that comes from everywhere.

#moj_import <rngdropfx:tarantula_air.glsl>

// Which way everything looks and how far away it is, see tarantula_shape.fsh.
uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

const float REACH = 0.95;

vec3 place(vec2 uv, float far) {
    vec2 q = uv * 2.0 - 1.0;
    return normalize(Forward.xyz + Right.xyz * q.x + Up.xyz * q.y) * far;
}

void main() {
    vec4 shape = texture(Sampler0, texCoord0);
    if (shape.w <= 0.0) {
        fragColor = vec4(1.0);
        return;
    }
    vec3 at = place(texCoord0, shape.w) + shape.xyz * 0.02;
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    // How wide the reach is at this distance, as a share of the height of the picture.
    float wide = min(0.30, REACH / (shape.w * length(Up.xyz) * 2.0));
    vec2 aspect = vec2(Steps.y / Steps.x, 1.0);
    int looks = 14;
    float hidden = 0.0;
    for (int i = 0; i < looks; i++) {
        float r = (float(i) + 0.4) / float(looks);
        float a = (float(i) * 2.39996323) + start * 6.2831853;
        vec2 uv = texCoord0 + vec2(cos(a), sin(a)) * aspect * wide * r;
        vec4 other = texture(Sampler0, uv);
        if (other.w <= 0.0) {
            continue;
        }
        vec3 way = place(uv, other.w) - at;
        float far2 = dot(way, way);
        float weight = max(0.0, 1.0 - far2 / (REACH * REACH));
        hidden += weight * weight * max(0.0, dot(way, shape.xyz) / sqrt(far2 + 0.0004) - 0.12);
    }
    float open = max(0.0, 1.0 - hidden * 2.7 / float(looks));
    fragColor = vec4(vec3(open), 1.0);
}
