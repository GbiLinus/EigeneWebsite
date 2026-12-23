#version 330

// Puts the actors into the light of the scene. The game draws them evenly lit; here they get a lamp behind them:
// a soft bright edge where the light grazes them, a dark side, and the dusk of the place everywhere else.
// Red: where the lamp is (a full turn, 0 to the right, against the clock); green: how strong it is; blue: how dark
// the side towards the camera is; alpha: its colour, a quarter each from the void's moonlight over its fire to the red
// of Ferocity, then to the moonlight of a cold night and to a lantern.

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.004) {
        discard;
    }
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 px = vec2(size.y / size.x, 1.0) / 1080.0;
    float angle = vertexColor.r * 6.2831853;
    vec2 lamp = vec2(cos(angle), sin(angle));
    // How soon the figure ends on the way to the lamp, and on the way away from it.
    float open = 0.0;
    float closed = 0.0;
    float weights = 0.0;
    for (int i = 1; i <= 7; i++) {
        float d = float(i) * float(i) * 0.42 + 1.0;
        float w = 1.0 / float(i);
        open += w * (1.0 - texture(Sampler0, texCoord0 + lamp * d * px).a);
        closed += w * (1.0 - texture(Sampler0, texCoord0 - lamp * d * px * 2.2).a);
        weights += w;
    }
    open /= weights;
    closed /= weights;
    // The edges to both sides of the lamp catch a little of it too.
    vec2 across = vec2(-lamp.y, lamp.x) * 5.0 * px;
    float grazing = 1.0 - 0.5 * (texture(Sampler0, texCoord0 + across).a + texture(Sampler0, texCoord0 - across).a);

    vec3 body = color.rgb / color.a;
    vec3 moon = vec3(0.90, 0.80, 1.0);
    vec3 fire = vec3(1.0, 0.62, 0.98);
    vec3 blood = vec3(1.0, 0.25, 0.30);
    vec3 frost = vec3(0.62, 0.82, 1.0);
    vec3 lantern = vec3(1.0, 0.70, 0.36);
    float at = vertexColor.a * 4.0;
    vec3 light = at < 2.0 ? mix(mix(moon, fire, min(at, 1.0)), blood, max(at - 1.0, 0.0))
            : mix(mix(blood, frost, min(at - 2.0, 1.0)), lantern, max(at - 3.0, 0.0));
    // The void is violet, a graveyard is not.
    float earth = smoothstep(2.2, 2.8, at);
    // Dusk: less light, more of it blue. The darkest tones are lifted so black skin keeps its shape.
    float dark = vertexColor.b;
    vec3 dusk = mix(mix(vec3(0.92, 0.88, 1.0), vec3(0.96, 0.96, 0.98), earth), mix(vec3(0.20, 0.15, 0.30), vec3(0.15, 0.20, 0.27), earth), dark);
    vec3 lit = body * dusk * (1.0 - 0.45 * closed) + mix(vec3(0.016, 0.008, 0.036), vec3(0.008, 0.014, 0.020), earth) * (1.0 - 0.6 * dark);
    float rim = smoothstep(0.10, 0.95, open) + 0.30 * grazing;
    vec3 edge = light * (0.30 + 0.85 * body) * rim * vertexColor.g * 1.7;
    lit = lit + edge;
    // What glows on its own keeps glowing.
    float own = smoothstep(0.55, 0.9, max(body.r, body.b) - body.g);
    lit = mix(lit, max(lit, body * 1.15), own);
    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0) * color.a;
}
