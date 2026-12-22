#version 330

// The stroke that cuts space: along a line through the picture's middle the two halves slip apart, and what shows
// between them bends as at the edge of broken glass. Red: the line's angle (0 to 1 is -90 to 90 degrees); green: how
// far they have slid; blue: how bright the cut glows; alpha: how far the stroke has run along the line.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 aspect = vec2(size.x / size.y, 1.0);
    float angle = (vertexColor.r - 0.5) * 3.14159265;
    vec2 along = vec2(cos(angle), sin(angle));
    vec2 across = vec2(-along.y, along.x);
    vec2 p = (texCoord0 - 0.5) * aspect;
    float side = dot(p, across);
    float run = dot(p, along);
    float slide = vertexColor.g * 0.22;
    float way = side >= 0.0 ? 1.0 : -1.0;
    float d = abs(side);
    // Near the cut the picture is pulled along, and its colours come apart.
    float bend = exp(-d * 26.0) * vertexColor.g;
    vec2 q = p - along * slide * way + across * way * bend * 0.10;
    vec2 at = q / aspect + 0.5;
    vec2 drift = along * way * bend * 0.020 / aspect;
    // The picture goes on mirrored where the sliding would uncover its border.
    vec3 color = vec3(texture(Sampler0, 1.0 - abs(1.0 - abs(at + drift))).r, texture(Sampler0, 1.0 - abs(1.0 - abs(at))).g,
            texture(Sampler0, 1.0 - abs(1.0 - abs(at - drift))).b);
    // One half lies a little deeper than the other.
    color *= 1.0 - 0.30 * vertexColor.g * step(side, 0.0) - 0.35 * exp(-d * 60.0) * vertexColor.g;
    // The line itself: a hair of white light, thinner towards its ends, with a violet haze.
    float reach = mix(-1.05, 1.05, vertexColor.a);
    float drawn = smoothstep(reach + 0.02, reach - 0.02, run);
    float thin = 1.0 - 0.75 * smoothstep(0.2, 1.0, abs(run));
    float core = exp(-pow(d / (0.0022 * thin + 0.0004), 2.0));
    float glow = exp(-d * 60.0) * 0.55 + exp(-d * 14.0) * 0.16;
    color += (vec3(1.0, 0.97, 1.0) * core + vec3(0.62, 0.34, 1.0) * glow * thin) * vertexColor.b * drawn;
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
