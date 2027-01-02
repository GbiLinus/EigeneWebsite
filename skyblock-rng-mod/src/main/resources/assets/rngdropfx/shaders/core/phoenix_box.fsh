#version 330

// The feathers of the phoenix: whole pixels on every face, like a texture that was made for it, in the colours of a fire,
// with flames that run through them.

layout(std140) uniform PhoenixNumbers {
    mat4 Camera;
    mat4 Model;
    vec4 Eye;
    vec4 Shadow;
    vec4 Build;
    vec4 Burn;
    vec4 KeyWay;
    vec4 KeyColor;
    vec4 RimWay;
    vec4 RimColor;
    vec4 LowColor;
    vec4 HeadColor;
};

in vec3 local;
in vec3 reach;
in vec3 world;
flat in vec3 normal;
flat in vec2 warm;
flat in vec2 kind;
flat in vec3 facing;
flat in float fresh;

out vec4 fragColor;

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
    return mix(mix(mix(hash(i), hash(i + o.yxx), f.x), mix(hash(i + o.xyx), hash(i + o.yyx), f.x), f.y),
            mix(mix(hash(i + o.xxy), hash(i + o.yxy), f.x), mix(hash(i + o.xyy), hash(i + o.yyy), f.x), f.y), f.z);
}

const vec3 RAMP[9] = vec3[9](vec3(1.0, 0.980, 0.880), vec3(1.0, 0.925, 0.660), vec3(1.0, 0.835, 0.370), vec3(1.0, 0.690, 0.200), vec3(1.0, 0.520, 0.105),
        vec3(0.960, 0.345, 0.085), vec3(0.850, 0.205, 0.090), vec3(0.660, 0.105, 0.115), vec3(0.430, 0.045, 0.110));

vec3 ramp(float heat) {
    float x = clamp(heat, 0.0, 1.0) * 8.0;
    int i = int(min(7.0, floor(x)));
    return mix(RAMP[i], RAMP[i + 1], x - float(i));
}

void main() {
    if (Shadow.w > 0.0) {
        vec3 d = normalize(world - Eye.xyz);
        float along = dot(Shadow.xyz - Eye.xyz, d);
        if (length(Shadow.xyz - Eye.xyz - d * along) < Shadow.w && length(world - Eye.xyz) > along) {
            discard;
        }
    }
    float pixel = Build.w;
    // The two ways across this face, from the middle of the box.
    vec2 at = facing.x > 0.5 ? local.yz : facing.y > 0.5 ? local.xz : local.xy;
    vec2 half_ = facing.x > 0.5 ? reach.yz : facing.y > 0.5 ? reach.xz : reach.xy;
    vec2 count = max(vec2(1.0), floor(half_ * 2.0 / pixel + 0.5));
    vec2 cell = floor(clamp(at / half_ * 0.5 + 0.5, 0.0, 0.9999) * count);
    float dice = kind.y;
    float dot_ = hash(vec3(cell, dice * 97.0 + dot(facing, vec3(1.0, 2.0, 3.0))));
    float along = facing.x > 0.5 ? (local.x > 0.0 ? 1.0 : 0.0) : (cell.x + 0.5) / count.x;
    float heat = mix(warm.x, warm.y, along);
    vec3 n = normal;
    vec3 back = normalize(Eye.xyz - world);
    vec3 color;
    float light = 0.0;
    if (kind.x > 0.5 && kind.x < 1.5) {
        // The eye.
        color = mix(vec3(0.16, 0.020, 0.015), vec3(0.34, 0.05, 0.02), dot_);
        heat = 1.0;
    } else if (kind.x > 1.5 && kind.x < 2.5) {
        // The light in it.
        fragColor = vec4(1.0, 0.98, 0.90, 1.0);
        return;
    } else if (kind.x > 2.5) {
        // The beak.
        color = mix(vec3(1.0, 0.86, 0.42), vec3(0.86, 0.50, 0.10), heat + (dot_ - 0.5) * 0.25);
    } else {
        // Flames run through the feathers from the root to the tip, pixel by pixel.
        float run = noise(vec3(dice * 57.0 + along * 1.6 - Eye.w * 1.5, dice * 31.0 + cell.y * 0.35, Eye.w * 0.7));
        heat += (dot_ - 0.5) * 0.11 - Burn.y * smoothstep(0.56, 0.86, run) * 0.24 * smoothstep(0.12, 0.45, heat);
        // Steps of colour instead of a slide.
        heat = floor(clamp(heat, 0.0, 1.0) * 14.0 + 0.5) / 14.0;
        color = ramp(heat);
        light = Burn.y * smoothstep(0.55, 0.9, run) * 0.25;
    }
    // A lamp, the fire behind it, the glow from below, and the light that burns inside. Shade turns yellow into
    // orange and orange into red: yellow that only gets darker looks green.
    float key = max(0.0, dot(n, KeyWay.xyz));
    float rim = max(0.0, dot(n, RimWay.xyz));
    float hot = 1.0 - clamp(heat, 0.0, 1.0);
    vec3 lamp = (0.34 + 0.12 * n.z + 0.06 * abs(n.y)) * HeadColor.rgb + key * KeyColor.rgb + LowColor.rgb * max(0.0, -n.z);
    float much = dot(lamp, vec3(0.35, 0.40, 0.25));
    much = mix(much, 1.0, Burn.x * (0.12 + 0.36 * hot * hot));
    vec3 tone = pow(vec3(clamp(much, 0.02, 1.0)), vec3(0.50, 1.22, 2.50));
    vec3 lit = color * tone * mix(vec3(1.0), lamp / max(0.02, dot(lamp, vec3(0.333))), 0.35);
    lit += rim * RimColor.rgb * (0.25 + 0.75 * color);
    float grazing = 1.0 - max(0.0, dot(n, back));
    lit += RimColor.rgb * grazing * grazing * grazing * 0.14 + color * light;
    // Every block has an edge that catches the light.
    vec2 far = half_ - abs(at);
    float thick = pixel * 0.55;
    vec2 px = fwidth(at) + 1e-6;
    float edge = 1.0 - smoothstep(thick - px.x, thick + px.x, min(far.x, far.y));
    float fade = clamp(1.6 - max(px.x, px.y) / pixel * 1.8, 0.0, 1.0);
    lit *= 1.0 + edge * fade * mix(-0.16, 0.26, step(0.0, n.z + 0.35 * dot(n, KeyWay.xyz)));
    lit = mix(lit, vec3(1.0, 0.94, 0.74), clamp(fresh, 0.0, 1.0) * 0.85);
    lit = mix(lit, mix(lit, vec3(1.0, 0.80, 0.42), 0.35) * 1.5 + vec3(0.16, 0.08, 0.02), Build.z);
    lit = lit / (1.0 + 0.10 * lit);
    fragColor = vec4(min(lit, 1.0), 1.0);
}
