#version 330

// The picture is cut in two along a line through its middle and the halves slide apart. x: the line's angle
// in radians; y: how far they have slid; z: how bright the cut glows.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    float aspect = size.x / size.y;
    vec2 along = vec2(cos(Numbers.x), sin(Numbers.x));
    vec2 across = vec2(-along.y, along.x);
    vec2 p = (texCoord0 - 0.5) * vec2(aspect, 1.0);
    float side = dot(p, across);
    float slide = Numbers.y * 0.25;
    float way = side >= 0.0 ? 1.0 : -1.0;
    float gap = slide * 0.10;
    vec2 q = p - along * slide * way - across * gap * way;
    // What the sliding uncovers at the borders stays dark.
    vec2 at = q / vec2(aspect, 1.0) + 0.5;
    vec3 color = texture(Sampler0, clamp(at, 0.0, 1.0)).rgb;
    float outside = step(0.0, at.x) * step(at.x, 1.0) * step(0.0, at.y) * step(at.y, 1.0);
    color *= outside;
    float d = abs(side);
    float core = 1.0 - smoothstep(gap, gap + 0.004, d);
    float glow = exp(-max(d - gap, 0.0) * 42.0);
    color = mix(color, vec3(1.0), core * Numbers.z);
    color += vec3(0.75, 0.35, 1.0) * glow * Numbers.z * 0.7;
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
