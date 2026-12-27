#version 330

// The air of the cave: dust and mist that catch the light of the lamp and the light that breaks out of the cocoon. For
// every point of the picture the way from the eye to what is seen there is walked, and at every step it is asked
// whether the light arrives there.

#moj_import <rngdropfx:tarantula_air.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

in vec2 texCoord0;

out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float mist(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 o = vec2(0.0, 1.0);
    return mix(mix(mix(hash(i), hash(i + o.yxx), f.x), mix(hash(i + o.xyx), hash(i + o.yyx), f.x), f.y),
            mix(mix(hash(i + o.xxy), hash(i + o.yxy), f.x), mix(hash(i + o.xyy), hash(i + o.yyy), f.x), f.y), f.z);
}

float lamp(vec3 at) {
    vec4 seen = Lamplight * vec4(at, 1.0);
    vec2 place = seen.xy / max(seen.w, 0.001);
    if (seen.w <= 0.0 || min(place.x, place.y) <= 0.002 || max(place.x, place.y) >= 0.998) {
        return 0.0;
    }
    float edge = dot(normalize(at - Lamp.xyz), LampWay.xyz);
    return step(dot(at - Lamp.xyz, LampWay.xyz), texture(Sampler1, place).r) * smoothstep(Lamp.w, mix(Lamp.w, 1.0, 0.45), edge);
}

float heart(vec3 at) {
    vec3 way = at - Heart.xyz;
    float far = length(way);
    way /= max(far, 1e-4);
    vec2 to = clamp(way.xz / (1.0 + abs(way.y)) * 0.98, -0.995, 0.995) * 0.5 + 0.5;
    to.x = (to.x + step(0.0, way.y)) * 0.5;
    return mix(1.0, step(far, texture(Sampler2, to).r), Heart.w);
}

/** How much dust is in a place. */
float dust(vec3 at) {
    if (Dust.x <= 0.0) {
        return 0.0;
    }
    vec3 way = (at - Puff.xyz) / vec3(Puff.w, Puff.w, Puff.w * 0.42);
    float off = dot(way, way);
    if (off > 1.0) {
        return 0.0;
    }
    float cloud = mist(at * 1.7 + vec3(0.0, 0.0, -From.w * 0.8)) * 0.65 + mist(at * 4.3 + vec3(From.w * 0.4)) * 0.35;
    return Dust.x * (1.0 - off) * smoothstep(0.30, 0.75, cloud);
}

void main() {
    float far = texture(Sampler0, texCoord0).w;
    vec2 q = texCoord0 * 2.0 - 1.0;
    vec3 way = normalize(Forward.xyz + Right.xyz * q.x + Up.xyz * q.y);
    far = min(far, 40.0);
    int steps = int(Steps.z);
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 sum = vec3(0.0);

    if (LampColor.r + LampColor.b > 0.001) {
        // Only where the way leads through the cone of the lamp.
        vec3 o = From.xyz - Lamp.xyz;
        float c2 = Lamp.w * Lamp.w;
        float dv = dot(way, LampWay.xyz);
        float ov = dot(o, LampWay.xyz);
        float a = dv * dv - c2;
        float b = 2.0 * (dv * ov - dot(way, o) * c2);
        float c = ov * ov - dot(o, o) * c2;
        float d = b * b - 4.0 * a * c;
        if (d > 0.0 && abs(a) > 1e-5) {
            float r = sqrt(d);
            float t0 = (-b - r) / (2.0 * a);
            float t1 = (-b + r) / (2.0 * a);
            if (t0 > t1) {
                float swap = t0;
                t0 = t1;
                t1 = swap;
            }
            bool inside = ov > 0.0 && ov * ov > dot(o, o) * c2;
            if (inside) {
                t1 = t0 > 0.0 ? t0 : t1 > 0.0 ? t1 : far;
                t0 = 0.0;
            }
            t0 = max(t0, 0.0);
            t1 = min(t1, far);
            if (t1 > t0) {
                float much = 0.0;
                float thrown = 0.0;
                float one = (t1 - t0) / float(steps);
                for (int i = 0; i < steps; i++) {
                    vec3 at = From.xyz + way * (t0 + one * (float(i) + start));
                    if (at.z < Lamp.z) {
                        float thick = 0.45 + 1.1 * mist(at * vec3(0.55, 0.55, 0.38) + vec3(From.w * 0.10, From.w * 0.05, From.w * 0.13));
                        float lit = lamp(at);
                        much += lit * thick;
                        thrown += lit * dust(at);
                    }
                }
                // What is thrown up comes from the floor and has its colour.
                sum += LampColor.rgb * (much + thrown * vec3(1.04, 0.92, 1.22)) * one * Steps.w * 0.0048;
            }
        }
    }
    if (HeartColor.r > 0.001) {
        // The nearer to the light, the closer the steps lie together.
        vec3 o = Heart.xyz - From.xyz;
        float b = dot(o, way);
        float h = sqrt(max(0.02, dot(o, o) - b * b));
        float a0 = atan(-b / h);
        float a1 = atan((far - b) / h);
        float much = 0.0;
        for (int i = 0; i < steps; i++) {
            float x = h * tan(mix(a0, a1, (float(i) + start) / float(steps)));
            vec3 at = From.xyz + way * (b + x);
            much += heart(at) * (1.0 + 0.5 * dust(at));
        }
        sum += HeartColor.rgb * much / float(steps) * (a1 - a0) / h * Steps.w * 0.021;
    }
    fragColor = vec4(sum, 1.0);
}
