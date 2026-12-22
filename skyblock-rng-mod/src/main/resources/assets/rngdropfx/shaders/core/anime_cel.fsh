#version 330

// The actors as animation cels: a few flat tones, shadows that turn violet, a line of ink around them and
// along their inner edges, and light on the side that faces it. The corner colour is the light's colour, its
// alpha how strong the light is. The picture's colours are multiplied with their alpha, here and in the result.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const vec3 INK = vec3(0.035, 0.008, 0.07);

float value(vec4 c) {
    return max(max(c.r, c.g), c.b) / max(c.a, 0.02);
}

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 px = 1.0 / size;
    float unit = max(1.0, size.y / 480.0);
    vec4 c = texture(Sampler0, texCoord0);

    // Ink around: how solid the picture is within a line's width.
    float around = 0.0;
    for (int i = 0; i < 12; i++) {
        float a = 6.2831853 * float(i) / 12.0;
        around = max(around, texture(Sampler0, texCoord0 + vec2(cos(a), sin(a)) * px * 1.35 * unit).a);
    }
    float ink = smoothstep(0.35, 0.65, around) * (1.0 - c.a);
    if (c.a < 0.004 && ink < 0.004) {
        discard;
    }

    vec3 base = c.rgb / max(c.a, 0.02);
    float v = max(max(base.r, base.g), base.b);

    // Inner lines where the brightness jumps.
    vec2 d = px * 0.75 * unit;
    vec4 l = texture(Sampler0, texCoord0 - vec2(d.x, 0.0));
    vec4 r = texture(Sampler0, texCoord0 + vec2(d.x, 0.0));
    vec4 b = texture(Sampler0, texCoord0 - vec2(0.0, d.y));
    vec4 t = texture(Sampler0, texCoord0 + vec2(0.0, d.y));
    float solid = l.a * r.a * b.a * t.a;
    float jump = length(vec2(value(r) - value(l), value(t) - value(b)));
    float line = smoothstep(0.22, 0.42, jump) * solid * (1.0 - smoothstep(0.75, 0.95, v));

    // Four tones.
    float tone = v * 4.0;
    float stepped = (floor(tone) + smoothstep(0.42, 0.58, fract(tone)) + 0.18) / 4.0;
    vec3 color = base / max(v, 0.02) * min(stepped, 1.0);
    float lit = smoothstep(0.34, 0.46, v);
    color = mix(color * vec3(0.66, 0.56, 1.0) + vec3(0.03, 0.0, 0.07), color * vec3(1.14, 1.08, 1.08), lit);

    // Light from behind: a hard rim on the side where the picture ends towards the light, and a thin one opposite.
    vec2 toLight = normalize(vec2(0.75, 0.66));
    float open = 1.0 - texture(Sampler0, texCoord0 + toLight * px * 3.2 * unit).a;
    float back = 1.0 - texture(Sampler0, texCoord0 - toLight * px * 1.7 * unit).a;
    float rim = max(smoothstep(0.4, 0.6, open), 0.3 * smoothstep(0.4, 0.6, back)) * vertexColor.a;
    color = mix(color, INK, line * 0.7);
    color = mix(color, vertexColor.rgb, rim);

    fragColor = vec4(clamp(color, 0.0, 1.0) * c.a + INK * ink, max(c.a, ink));
}
