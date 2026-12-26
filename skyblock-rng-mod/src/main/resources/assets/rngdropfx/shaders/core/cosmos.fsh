#version 330

// The singularity of the Phoenix film in a black nothing: the ring of fire that circles it, the beams along its axis,
// and the cloud of the explosion it ends in. Every ray of the picture is followed through the bent space, so the ring's
// far side stands up over the shadow by itself. Around the hole each pixel is the mean of four rays: its edges and the
// threads of the ring stay sharp and calm.

in vec2 ray;
// The hole's radius; how far the camera looks down on the ring; how far it has gone around it (radians); the
// radius of the explosion's cloud.
flat in vec4 hole;
// How bright the ring, how white, how bright the beams, how bright the cloud.
flat in vec4 power;
// Seconds, plus a thousand for each step of quality: 0 for slow graphics cards, 1 with a ray for each pixel, 2 with four.
flat in float seconds;

out vec4 fragColor;

const float FAR = 20.0;

float time = 0.0;
bool cheap = false;
bool fine = false;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 o = vec2(0.0, 1.0);
    vec4 low = vec4(hash(i), hash(i + o.yxx), hash(i + o.xyx), hash(i + o.yyx));
    vec4 high = vec4(hash(i + o.xxy), hash(i + o.yxy), hash(i + o.xyy), hash(i + o.yyy));
    vec4 all = mix(low, high, f.z);
    vec2 row = mix(all.xz, all.yw, f.x);
    return mix(row.x, row.y, f.y);
}

float clouds(vec3 p, int octaves) {
    float sum = 0.0;
    float weight = 0.5;
    for (int i = 0; i < octaves; i++) {
        sum += weight * noise(p);
        p = p * 2.03 + vec3(17.1, 9.2, 4.7);
        weight *= 0.5;
    }
    return sum / (1.0 - weight * 2.0);
}

vec3 fire(float heat) {
    // From the last glow to white: the colours of a flame.
    vec3 c = mix(vec3(0.42, 0.030, 0.012), vec3(1.0, 0.20, 0.025), smoothstep(0.0, 0.34, heat));
    c = mix(c, vec3(1.0, 0.52, 0.10), smoothstep(0.26, 0.60, heat));
    c = mix(c, vec3(1.0, 0.82, 0.42), smoothstep(0.52, 0.86, heat));
    return mix(c, vec3(1.0, 0.97, 0.90), smoothstep(0.80, 1.15, heat));
}

// One picture of the ring's flames that has been wound up for some seconds.
float strands(float r, float angle, float wound, float seed) {
    float a = angle + wound * 2.6 / pow(r, 1.5);
    float s = a * 1.0 + 2.4 * log(r);
    vec3 p = vec3(r * 2.1 + seed, cos(s) * 1.9, sin(s) * 1.9);
    float wide = clouds(p, cheap ? 3 : 5);
    vec2 around = vec2(cos(a), sin(a));
    float thin = noise(vec3(r * 13.0 + 3.0 * wide, around.x * 3.2 + seed, around.y * 3.2));
    float wisps = noise(vec3(r * 30.0 + 5.0 * wide, around.x * 5.0 - seed, around.y * 5.0));
    float sum = wide * 0.95 + (thin - 0.5) * 0.40 + (wisps - 0.5) * 0.26;
    if (!cheap) {
        // Hairs of fire, bent by the same currents.
        float hairs = noise(vec3(r * 71.0 + 9.0 * wide, around * 7.0 + seed));
        float dust = noise(vec3(r * 150.0 + 14.0 * wide, around * 11.0 - seed));
        sum += (hairs - 0.5) * 0.22 + (dust - 0.5) * 0.12;
    }
    return sum;
}

// The ring where a ray goes through its plane: its light, and how much it hides.
vec4 ring(vec3 at, vec3 along, float size) {
    float r = length(at.xz) / size;
    float x = (r - 2.35) / 5.9;
    if (x <= 0.0 || x >= 1.0) {
        return vec4(0.0);
    }
    float angle = atan(at.z, at.x);
    // Its inside turns faster, so the flames would be wound up without end: two pictures take turns.
    float cycle = time * 0.16;
    float one = fract(cycle);
    float two = fract(cycle + 0.5);
    float flames = mix(strands(r, angle, one * 6.25, floor(cycle) * 5.3), strands(r, angle, two * 6.25, floor(cycle + 0.5) * 5.3 + 40.0), abs(1.0 - 2.0 * one));
    float edge = smoothstep(0.0, 0.05, x) * (1.0 - smoothstep(0.25, 1.0, x + 0.55 * (flames - 0.5)));
    float body = edge * smoothstep(0.30, 0.78, flames + 0.24 * (1.0 - x));
    // What comes towards the eye is brighter than what flees from it.
    vec3 way = normalize(vec3(-at.z, 0.0, at.x));
    float speed = 0.42 / sqrt(r / 2.35);
    float beam = 1.0 / (1.0 + speed * dot(way, normalize(along)));
    beam *= beam;
    float heat = (1.04 - 0.98 * pow(x, 0.55)) * (0.46 + 0.72 * flames) * (0.72 + 0.28 * beam) + 0.24 * power.g;
    // Dark lanes between the threads, however hot it gets.
    float lanes = mix(1.0, smoothstep(0.22, 0.80, flames), 0.72);
    vec3 light = fire(heat) * (0.30 + 1.6 * pow(max(heat, 0.0), 2.2)) * beam * lanes;
    float there = power.r;
    return vec4(light * body * there * 1.35, min(1.0, body * 0.92 * there));
}

// The cloud of the explosion: a torn shell, hot on its inside, its rim the last dark glow.
vec3 cloud(vec3 from, vec3 along, float radius, float light, inout float clear) {
    float middle = -dot(from, along);
    vec3 nearest = from + along * middle;
    float b2 = dot(nearest, nearest);
    float outer = radius * 1.18;
    if (b2 > outer * outer) {
        return vec3(0.0);
    }
    float half_ = sqrt(outer * outer - b2);
    int steps = cheap ? 18 : fine ? 76 : 44;
    float jitter = hash(vec3(gl_FragCoord.xy, fract(time) * 61.0));
    float start = max(0.0, middle - half_);
    float stride = (middle + half_ - start) / float(steps);
    vec3 sum = vec3(0.0);
    for (int i = 0; i < steps; i++) {
        vec3 q = (from + along * (start + stride * (float(i) + jitter))) / radius;
        float r = length(q);
        vec3 d = q / max(r, 0.001);
        float bulge = noise(d * 1.9 + 5.0) - 0.5;
        float at = r - 0.42 * bulge;
        float off = (at - 0.78) / 0.15;
        float shell = exp(-off * off);
        if (shell < 0.01 && r > 0.6) {
            continue;
        }
        // Threads of gas: sheets that fold where the noise passes its middle.
        vec3 bent = q * 3.1 + 1.3 * vec3(noise(q * 2.3 + 9.0), noise(q * 2.3 + 31.0), noise(q * 2.3 + 57.0)) + vec3(0.0, time * 0.03, 0.0);
        float one = 1.0 - abs(2.0 * noise(bent) - 1.0);
        float two = 1.0 - abs(2.0 * noise(bent * 2.7 + 13.0) - 1.0);
        float threads = one * one * one * (0.35 + 0.65 * two) + 0.55 * two * two * two * two * two * one;
        if (!cheap) {
            float three = 1.0 - abs(2.0 * noise(bent * 6.9 + 41.0) - 1.0);
            threads *= 0.55 + 0.80 * three * three;
        }
        float core = exp(-r * r * 7.0);
        float gas = shell * (0.05 + 2.3 * threads * threads) + core * (0.05 + 0.75 * threads);
        // It cools as its light fades.
        float heat = 1.05 - 0.95 * smoothstep(0.10, 0.92, at) + 0.30 * threads - 1.05 * (1.0 - light);
        vec3 tint = fire(heat);
        tint = mix(tint, vec3(0.30, 0.020, 0.010), smoothstep(0.86, 1.04, at) * 0.8);
        float much = gas * stride / radius;
        sum += tint * much * clear;
        clear *= exp(-much * 1.6);
    }
    vec3 glow = sum * light * 6.2;
    // White fire that is thin would look like grey smoke: only the bright core may be white.
    return glow * mix(vec3(1.0, 0.42, 0.10), vec3(1.0), smoothstep(0.35, 1.5, glow.r));
}

// The error function: how much of a bell curve lies on one side.
float hill(float x) {
    float s = x * x;
    return sign(x) * sqrt(max(0.0, 1.0 - exp(-s * (1.27324 + 0.147 * s) / (1.0 + 0.147 * s))));
}

// What one ray brings to the eye.
vec3 follow(vec2 towards) {
    float size = hole.x;
    float down = hole.y;
    float around = hole.z;
    vec3 back = vec3(cos(down) * sin(around), sin(down), cos(down) * cos(around));
    vec3 right = vec3(cos(around), 0.0, -sin(around));
    vec3 up = cross(back, right);
    vec3 p = back * FAR;
    vec3 v = normalize(right * towards.x + up * towards.y - back);
    vec3 turn = cross(p, v);
    float momentum = dot(turn, turn);
    // Nothing burns that far out.
    float reach = 11.0 * size;
    if (momentum > reach * reach) {
        return vec3(0.0);
    }
    vec3 light = vec3(0.0);
    float clear = 1.0;
    float beams = 0.0;
    float pull = -1.5 * size * momentum;
    int limit = cheap ? 52 : 150;
    float pace = cheap ? 0.17 : 0.085;
    for (int i = 0; i < limit; i++) {
        float r = length(p);
        if (r < size || clear < 0.004) {
            break;
        }
        if (r > 12.5 * size && dot(p, v) > 0.0) {
            break;
        }
        float stride = max(pace * r, 0.02 * size);
        // The empty way to the ring is one step.
        stride = max(stride, r - 12.0 * size);
        v += pull * p / (r * r * r * r * r) * stride;
        vec3 q = p + v * stride;
        if (p.y * q.y < 0.0) {
            vec3 at = mix(p, q, p.y / (p.y - q.y));
            vec4 flame = ring(at, v, size);
            light += clear * flame.rgb;
            clear *= 1.0 - flame.a;
        }
        // The haze over the ring, and the beams along the axis.
        float flat_ = length(q.xz) / size;
        float haze = exp(-abs(q.y) / size * 2.4) * smoothstep(1.9, 3.2, flat_) * (1.0 - smoothstep(3.0, 9.5, flat_));
        light += clear * fire(0.50 - 0.05 * flat_) * haze * stride / size * 0.022 * power.r;
        if (power.b > 0.004) {
            // How much of the beam this step crosses, worked out instead of sampled: samples would leave a chain of beads.
            vec2 from2 = p.xz / size;
            vec2 way2 = q.xz / size - from2;
            float across = max(length(way2), 0.0001);
            float nearest = -dot(from2, way2) / across;
            float miss = length(from2 + way2 / across * nearest);
            vec3 c = mix(p, q, clamp(nearest / across, 0.0, 1.0));
            float high = abs(c.y) / size;
            float thick = 0.105 + 0.020 * high;
            if (miss < 3.2 * thick) {
                float share = 0.5 * (hill((across - nearest) / thick) - hill(-nearest / thick));
                float core = 0.5 * (hill((across - nearest) / (thick * 0.36)) - hill(-nearest / (thick * 0.36)));
                float sheer = length(q - p) / size / across;
                // Threads that rush outwards, twisted around the axis.
                float turn = atan(c.z, c.x) + high * 1.1 - time * 7.0;
                float flow = noise(vec3(cos(turn) * 1.6, high * 0.55 - time * 6.0, sin(turn) * 1.6));
                float fine_ = noise(vec3(cos(turn) * 3.4, high * 1.7 - time * 12.0, sin(turn) * 3.4));
                float gas = 0.50 + 0.95 * flow * (0.55 + 0.9 * fine_);
                float fade = exp(-high * 0.085) * smoothstep(0.9, 1.7, high);
                beams += clear * fade * sheer * (exp(-miss * miss / (thick * thick)) * share * gas * 0.30
                        + exp(-miss * miss / (thick * thick * 0.13)) * core * (0.30 + 0.35 * flow) * 0.85);
            }
        }
        p = q;
    }
    return light + beams * power.b * mix(vec3(1.0, 0.36, 0.06), vec3(1.0, 0.86, 0.55), smoothstep(0.15, 1.1, beams)) * 2.4;
}

void main() {
    float quality = floor(seconds / 1000.0);
    time = seconds - 1000.0 * quality;
    cheap = quality < 0.5;
    fine = quality > 1.5;
    vec3 color = vec3(0.0);
    if (hole.x > 0.004) {
        if (fine) {
            vec2 dx = dFdx(ray);
            vec2 dy = dFdy(ray);
            // Each ray through the film's shoulder by itself, or one bright thread would leave stairs.
            for (int i = 0; i < 4; i++) {
                vec2 at = i == 0 ? vec2(-0.125, -0.375) : i == 1 ? vec2(0.375, -0.125) : i == 2 ? vec2(0.125, 0.375) : vec2(-0.375, 0.125);
                color += 0.25 * (1.0 - exp(-follow(ray + dx * at.x + dy * at.y) * 1.15));
            }
            color = -log(max(1.0 - color, 0.0004)) / 1.15;
        } else {
            color = follow(ray);
        }
    }
    if (power.a > 0.002 && hole.w > 0.01) {
        float down = hole.y;
        float around = hole.z;
        vec3 back = vec3(cos(down) * sin(around), sin(down), cos(down) * cos(around));
        vec3 right = vec3(cos(around), 0.0, -sin(around));
        vec3 from = back * FAR;
        vec3 along = normalize(right * ray.x + cross(back, right) * ray.y - back);
        float left = 1.0;
        vec3 gas = cloud(from, along, hole.w, power.a, left);
        color = color * mix(1.0, left, power.a) + gas;
        // What is left of the bang in the middle.
        float close = length(cross(from, along)) / hole.w;
        color += vec3(1.0, 0.66, 0.34) * power.a * power.a * (0.42 * exp(-close * close * 30.0) + 0.06 * exp(-close * 3.2));
    }
    // The shoulder of a film: light runs into white instead of being cut off.
    color = 1.0 - exp(-color * 1.15);
    fragColor = vec4(pow(color, vec3(0.90)), 1.0);
}
