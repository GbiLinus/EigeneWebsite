#version 330

// The burning air around the phoenix. Sampler0 is the phoenix alone on a clear picture; from every point of the picture
// the shader looks back against the way the flames go, and where it finds feathers it lets tongues of fire lick off
// them. They are cut out by noise that travels with the flames, so they are sharp at every size.

uniform sampler2D Sampler0;

// The place on the picture.
in vec2 ray;
// The middle of the phoenix on the picture; its size and how far the flames reach, in heights of the picture.
flat in vec4 hole;
// Which way the flames go (a full turn, against the clock from the right); how strong; 1 for the licks before the body.
flat in vec4 power;
flat in float seconds;

out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float flames(vec2 p) {
    float sum = 0.0;
    float weight = 0.5;
    mat2 turn = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 5; i++) {
        sum += weight * noise(p);
        p = turn * p * 2.07 + 19.7;
        weight *= 0.52;
    }
    return sum;
}

vec3 fire(float heat) {
    vec3 c = mix(vec3(0.0), vec3(0.62, 0.050, 0.008), smoothstep(0.0, 0.22, heat));
    c = mix(c, vec3(1.0, 0.26, 0.025), smoothstep(0.14, 0.46, heat));
    c = mix(c, vec3(1.0, 0.60, 0.13), smoothstep(0.40, 0.72, heat));
    return mix(c, vec3(1.0, 0.90, 0.58), smoothstep(0.66, 1.0, heat));
}

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 round_ = vec2(size.y / size.x, 1.0);
    float angle = power.r * 6.2831853;
    vec2 flow = vec2(cos(angle), sin(angle));
    vec2 across = vec2(-flow.y, flow.x);
    float unit = hole.z;
    float reach = hole.w;
    float t = mod(seconds, 1000.0);
    // Along the flames and across them, in sizes of the phoenix.
    vec2 away = (ray - hole.xy) / round_ / unit;
    vec2 q = vec2(dot(away, flow), dot(away, across));

    // The currents bend the flames, more the farther they are from the feathers.
    float bend = noise(vec2(q.x * 1.7 - t * 2.1, q.y * 2.6)) - 0.5 + 0.55 * (noise(vec2(q.x * 4.3 - t * 4.0, q.y * 5.5 + 7.0)) - 0.5);
    float curl = noise(vec2(q.x * 9.0 - t * 6.5, q.y * 11.0 + 3.0)) - 0.5;
    float near = 0.0;
    float mass = 0.0;
    float sum = 0.0;
    const int TAPS = 44;
    // Every pixel starts a little further on, or the taps would show as steps.
    float start = 0.25 + 0.5 * hash(gl_FragCoord.xy + fract(t) * 57.0);
    for (int i = 0; i < TAPS; i++) {
        float s = (float(i) + start) / float(TAPS);
        float way = reach * s * s;
        float swirl = noise(vec2((q.x - way / unit) * 3.6 - t * 3.0, q.y * 4.2 + 11.0)) - 0.5;
        vec2 from = -flow * way + across * ((bend * 0.80 + swirl * 0.95) * way + curl * 0.10 * reach * s);
        float there = texture(Sampler0, ray + from * round_).a;
        float weight = 1.0 - s;
        near = max(near, there * weight);
        mass += there * weight;
        sum += weight;
    }
    mass /= sum;
    float body = texture(Sampler0, ray).a;
    float fuel = 0.55 * near + 0.75 * mass;

    // Tongues: noise drawn out along the flames that runs away with them.
    vec2 f = vec2(q.x * 2.3 - t * 3.4, q.y * 6.2 + bend * 1.5);
    float tongue = flames(f + vec2(0.0, 0.6 * curl));
    float fine = flames(vec2(q.x * 6.0 - t * 6.2, q.y * 17.0 + bend * 4.0) + 31.0);
    float cut = tongue * 0.78 + fine * 0.34;
    float heat = fuel * 1.32 - cut * 0.98 + 0.08;
    float seen = smoothstep(0.0, 0.10, heat);
    float strength = power.g;
    vec3 color;
    float cover;
    if (power.b > 0.5) {
        // Licks over the feathers: only the hottest threads.
        float lick = smoothstep(0.64, 0.86, tongue * 0.6 + fine * 0.62) * body * smoothstep(0.15, 0.7, mass);
        color = fire(0.35 + 0.6 * lick) * lick * 0.14;
        cover = 0.0;
    } else {
        color = fire(min(heat * 1.15, 0.80)) * seen * (0.60 + 0.50 * heat);
        // A breath of glowing air beyond the tongues.
        color += vec3(0.50, 0.075, 0.012) * mass * 0.35;
        cover = seen * 0.30;
    }
    float grain = (hash(gl_FragCoord.xy + fract(t) * 91.0) - 0.5) / 255.0;
    fragColor = vec4(max(color * strength + grain, 0.0), cover * strength);
}
