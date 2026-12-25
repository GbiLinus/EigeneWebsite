#version 330

// A wave of pressure that runs through the air: the picture behind it bends like behind a lens. x and y: its
// middle; z: its radius as a share of the picture's height; w: its strength, below 0 for a wave of fire.

layout(std140) uniform FilmNumbers {
    vec4 Numbers;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 aspect = vec2(size.x / size.y, 1.0);
    vec2 from = (texCoord0 - Numbers.xy) * aspect;
    float far = length(from);
    float width = 0.05 + 0.0625 * Numbers.z;
    float x = (far - Numbers.z) / width;
    float strength = abs(Numbers.w);
    float fire = step(Numbers.w, 0.0);
    float wave = exp(-x * x) * strength;
    vec2 push = from / max(far, 0.0001) / aspect * wave * 0.055;
    // The fringes of a wave of fire are red outside and never blue.
    vec3 fringe = mix(vec3(0.86, 1.0, 1.14), vec3(1.12, 1.0, 1.0), fire);
    vec3 color = vec3(texture(Sampler0, texCoord0 - push * fringe.r).r, texture(Sampler0, texCoord0 - push).g, texture(Sampler0, texCoord0 - push * fringe.b).b);
    // The front of the wave catches the light.
    color += mix(vec3(0.80, 0.66, 1.0), vec3(1.0, 0.42, 0.10), fire) * exp(-(x - 0.7) * (x - 0.7) * 5.0) * strength * 0.10;
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
