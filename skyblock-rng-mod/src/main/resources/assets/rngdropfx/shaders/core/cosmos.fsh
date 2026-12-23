#version 330

// The deep sky of the Phoenix film, and what happens in it: a black hole that bends the light of the stars, the ring
// of fire that circles it, the beams along its axis, and the cloud of the explosion it ends in. Every ray of the
// picture is followed through the bent space, so the ring's far side stands up over the shadow by itself.

in vec2 ray;
// The hole's radius; how far the camera looks down on the ring; how far it has gone around it (radians); the
// radius of the explosion's cloud.
flat in vec4 hole;
// How bright the ring, how white, how bright the beams, how bright the cloud.
flat in vec4 power;
// Seconds; below zero for the cheap picture of a slow graphics card.
flat in float seconds;

out vec4 fragColor;

const float FAR = 20.0;
const float TURN = 6.2831853;

float time = 0.0;
bool cheap = false;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec3 hash3(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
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

vec3 stars(vec3 d, float grid, float share, float size) {
    vec3 p = d * grid;
    vec3 cell = floor(p);
    vec3 chance = hash3(cell + grid);
    if (chance.x > share) {
        return vec3(0.0);
    }
    vec3 at = hash3(cell + 71.7) * 0.5 + 0.25;
    float away = length(cross(p - cell - at, d));
    float bright = chance.x / share;
    float twinkle = 0.85 + 0.15 * sin(time * (2.0 + 5.0 * chance.y) + chance.z * TURN);
    float r = size * (0.6 + 0.8 * bright * bright);
    vec3 tint = mix(vec3(0.62, 0.76, 1.0), vec3(1.0, 0.80, 0.58), smoothstep(0.35, 0.95, chance.z));
    return tint * twinkle * (0.25 + 1.6 * bright * bright * bright) * (exp(-away * away / (r * r)) + 0.10 * r / (away + r) * exp(-away * 9.0));
}

vec3 sky(vec3 d) {
    vec3 color = vec3(0.010, 0.012, 0.030);
    // The band of a galaxy, with dust in it, and thin clouds of gas.
    float band = dot(d, normalize(vec3(0.34, 0.86, -0.22)));
    float near = exp(-band * band * 9.0);
    float gas = clouds(d * 2.6 + 3.1, cheap ? 3 : 5);
    float fine = clouds(d * 7.5 + 11.0, cheap ? 2 : 4);
    float lit = near * smoothstep(0.30, 0.85, gas) * (0.55 + 0.9 * fine);
    float dust = smoothstep(0.46, 0.72, clouds(d * 4.2 + 27.0, cheap ? 2 : 4)) * near;
    color += lit * mix(vec3(0.12, 0.17, 0.46), vec3(0.50, 0.24, 0.52), smoothstep(0.35, 0.75, fine)) * 1.05;
    color += pow(max(gas - 0.42, 0.0), 2.0) * vec3(0.30, 0.55, 1.05) * 1.1;
    color *= 1.0 - 0.72 * dust;
    color += (stars(d, 26.0, 0.20, 0.030) * 1.6 + stars(d, 58.0, 0.26, 0.052)) * (1.0 - 0.6 * dust);
    color += stars(d, 120.0, 0.30, 0.085) * (0.25 + 0.75 * near) * (1.0 - 0.8 * dust);
    return color;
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
    float wide = clouds(p, 3);
    float thin = noise(vec3(r * 13.0 + 3.0 * wide, cos(a) * 3.2 + seed, sin(a) * 3.2));
    float wisps = noise(vec3(r * 30.0 + 5.0 * wide, cos(a) * 5.0 - seed, sin(a) * 5.0));
    return wide * 0.95 + (thin - 0.5) * 0.42 + (wisps - 0.5) * 0.22;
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
    float edge = smoothstep(0.0, 0.05, x) * smoothstep(1.0, 0.25, x + 0.55 * (flames - 0.5));
    float body = edge * smoothstep(0.30, 0.78, flames + 0.24 * (1.0 - x));
    // What comes towards the eye is brighter than what flees from it.
    vec3 way = normalize(vec3(-at.z, 0.0, at.x));
    float speed = 0.52 / sqrt(r / 2.35);
    float beam = 1.0 / (1.0 + speed * dot(way, normalize(along)));
    beam *= beam;
    float heat = (1.04 - 0.98 * pow(x, 0.55)) * (0.46 + 0.72 * flames) * (0.72 + 0.28 * beam) + 0.55 * power.g;
    vec3 light = fire(heat) * (0.40 + 2.3 * pow(max(heat, 0.0), 2.2)) * beam;
    float there = power.r;
    return vec4(light * body * there * 1.35, min(1.0, body * 0.92 * there));
}

// The cloud of the explosion: a torn shell, hot on its inside, its rim the blue green of thin gas.
vec3 cloud(vec3 from, vec3 along, float radius, float light, inout float clear) {
    float middle = -dot(from, along);
    vec3 nearest = from + along * middle;
    float b2 = dot(nearest, nearest);
    float outer = radius * 1.18;
    if (b2 > outer * outer) {
        return vec3(0.0);
    }
    float half_ = sqrt(outer * outer - b2);
    int steps = cheap ? 18 : 34;
    float jitter = 0.25 + 0.5 * fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float start = max(0.0, middle - half_);
    float stride = (middle + half_ - start) / float(steps);
    vec3 sum = vec3(0.0);
    for (int i = 0; i < steps; i++) {
        vec3 q = (from + along * (start + stride * (float(i) + jitter))) / radius;
        float r = length(q);
        vec3 d = q / max(r, 0.001);
        float bulge = noise(d * 1.9 + 5.0) - 0.5;
        float at = r - 0.42 * bulge;
        float shell = exp(-pow((at - 0.78) / 0.15, 2.0));
        if (shell < 0.01 && r > 0.6) {
            continue;
        }
        // Threads of gas: sheets that fold where the noise passes its middle.
        vec3 bent = q * 3.1 + 1.3 * vec3(noise(q * 2.3 + 9.0), noise(q * 2.3 + 31.0), noise(q * 2.3 + 57.0)) + vec3(0.0, time * 0.03, 0.0);
        float one = 1.0 - abs(2.0 * noise(bent) - 1.0);
        float two = 1.0 - abs(2.0 * noise(bent * 2.7 + 13.0) - 1.0);
        float threads = one * one * one * (0.35 + 0.65 * two) + 0.55 * two * two * two * two * two * one;
        float core = exp(-r * r * 7.0);
        float gas = shell * (0.05 + 2.3 * threads * threads) + core * (0.10 + 0.7 * threads);
        // It cools as its light fades.
        float heat = 1.05 - 0.95 * smoothstep(0.10, 0.92, at) + 0.30 * threads - 0.55 * (1.0 - light);
        vec3 tint = fire(heat);
        tint = mix(tint, vec3(0.10, 0.42, 0.62), smoothstep(0.84, 1.02, at) * 0.9);
        float much = gas * stride / radius;
        sum += tint * much * clear;
        clear *= exp(-much * 1.6);
    }
    return sum * light * 7.0;
}

void main() {
    time = abs(seconds);
    cheap = seconds < 0.0;
    float size = hole.x;
    float down = hole.y;
    float around = hole.z;
    vec3 back = vec3(cos(down) * sin(around), sin(down), cos(down) * cos(around));
    vec3 right = vec3(cos(around), 0.0, -sin(around));
    vec3 up = cross(back, right);
    vec3 p = back * FAR;
    vec3 v = normalize(right * ray.x + up * ray.y - back);
    vec3 from = p;
    vec3 along = v;

    vec3 light = vec3(0.0);
    float clear = 1.0;
    bool caught = false;
    float beams = 0.0;
    if (size > 0.004) {
        vec3 turn = cross(p, v);
        float pull = -1.5 * size * dot(turn, turn);
        int limit = cheap ? 52 : 90;
        float pace = cheap ? 0.17 : 0.11;
        for (int i = 0; i < limit; i++) {
            float r = length(p);
            if (r < size) {
                caught = true;
                break;
            }
            if (r > FAR * 1.25 && dot(p, v) > 0.0) {
                break;
            }
            float stride = max(pace * r, 0.03 * size);
            // Close to the ring's plane the steps are short, or a ray would jump over its edge.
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
            float haze = exp(-abs(q.y) / size * 2.4) * smoothstep(1.9, 3.2, flat_) * smoothstep(9.5, 3.0, flat_);
            light += clear * fire(0.62 - 0.05 * flat_) * haze * stride / size * 0.035 * power.r;
            if (power.b > 0.004) {
                float high = abs(q.y) / size;
                float thick = 0.16 + 0.035 * high;
                float line = dot(q.xz, q.xz) / (size * size * thick * thick);
                float knots = 0.65 + 0.7 * noise(vec3(q.xz / size * 1.5, high * 1.3 - time * 14.0));
                beams += clear * exp(-line) * stride / size / thick * knots * exp(-high * 0.075) * smoothstep(0.7, 1.5, high) * 0.11;
            }
            p = q;
        }
    }
    vec3 color = caught ? vec3(0.0) : sky(normalize(v));
    color = color * clear + light;
    color += beams * power.b * mix(vec3(0.42, 0.62, 1.0), vec3(1.0), min(beams * 0.7, 1.0)) * 2.4;

    if (power.a > 0.002 && hole.w > 0.01) {
        float left = 1.0;
        vec3 gas = cloud(from, along, hole.w, power.a, left);
        color = color * mix(1.0, left, power.a) + gas;
        // What is left of the bang in the middle.
        float close = length(cross(from, along)) / hole.w;
        color += vec3(1.0, 0.70, 0.40) * power.a * (0.55 * exp(-close * close * 22.0) + 0.10 * exp(-close * 3.2));
    }
    // The shoulder of a film: light runs into white instead of being cut off.
    color = 1.0 - exp(-color * 1.25);
    fragColor = vec4(pow(color, vec3(0.86)), 1.0);
}
