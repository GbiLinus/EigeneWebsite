#version 330

// The stones, the silk, the fur and the skin of the Tarantula film. Every face is covered with whole pixels of a
// texture, as in the game itself; the light on them is that of a lamp above the cave, of the light in the cocoon, both
// with shadows, and of a few small lamps. The result is light as it is, not yet a picture: tarantula_develop.fsh makes
// one of it.

#moj_import <rngdropfx:tarantula_cave.glsl>

// The materials: colour and height of each pixel, sixteen squares of 32 pixels in two rows.
uniform sampler2D Sampler0;
// How far from the lamp the next thing is; the same from the light in the cocoon, before it and behind it.
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
// How open the corners are.
uniform sampler2D Sampler3;
// The skin of the player.
uniform sampler2D Sampler4;

in vec3 local;
in vec3 world;
flat in vec3 reach;
flat in vec3 facing;
flat in vec3 wayX;
flat in vec3 wayY;
flat in vec3 wayZ;
flat in vec4 tint;
flat in vec2 own;
// What the fourth number of the picture says: whether this stands still. tarantula_smooth.fsh wants to know it.
#ifdef RUSHING
flat in vec2 share;
const float STILL = 0.0;
#else
const float STILL = 1.0;
#endif

out vec4 fragColor;

const float PIXELS = 16.0;
const int SILK = 4;
const int FUR = 6;
const int SHELL = 7;
const int STEEL = 9;
const int GLARE = 15;
const float GLOSS[16] = float[16](0.25, 0.25, 0.55, 0.55, 0.12, 0.12, 0.16, 0.85, 0.30, 1.0, 0.20, 0.45, 0.0, 0.3, 0.3, 0.0);

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float soft(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

// Around the place where a light is looked up. The pictures one moment is made of share them out among themselves: Rim.w
// is the first one for this picture, RimWay.w the way to the next one.
const vec2 LOOKS[16] = vec2[16](vec2(0.177, 0.000), vec2(-0.226, 0.207), vec2(0.035, -0.394), vec2(0.285, 0.371),
        vec2(-0.522, -0.092), vec2(0.495, -0.315), vec2(-0.165, 0.616), vec2(-0.316, -0.608),
        vec2(0.685, 0.250), vec2(-0.712, 0.294), vec2(0.343, -0.734), vec2(0.254, 0.809),
        vec2(-0.765, -0.443), vec2(0.897, -0.197), vec2(-0.548, 0.779), vec2(-0.126, -0.976));

vec2 look(int i, vec2 turn) {
    vec2 to = LOOKS[int(Rim.w) + i * int(RimWay.w)];
    return vec2(to.x * turn.x - to.y * turn.y, to.x * turn.y + to.y * turn.x);
}

/** How much of the lamp's light arrives. */
float lamp(vec3 at, vec2 turn) {
    vec4 seen = Lamplight * vec4(at, 1.0);
    if (seen.w <= 0.0) {
        return 0.0;
    }
    vec2 place = seen.xy / seen.w;
    if (min(place.x, place.y) <= 0.002 || max(place.x, place.y) >= 0.998) {
        return 0.0;
    }
    float far = dot(at - Lamp.xyz, LampWay.xyz);
    int looks = int(Picture.z);
    float open = 0.0;
    for (int i = 0; i < looks; i++) {
        open += step(far - 0.05, texture(Sampler1, place + look(i, turn) * 0.0022).r);
    }
    float edge = dot(normalize(at - Lamp.xyz), LampWay.xyz);
    return open / float(looks) * smoothstep(Lamp.w, mix(Lamp.w, 1.0, 0.35), edge);
}

/** How much of the light in the cocoon gets out through its silk to this place. */
float heart(vec3 at, vec2 turn) {
    vec3 way = at - Heart.xyz;
    float far = length(way);
    way /= max(far, 1e-4);
    vec2 place = way.xz / (1.0 + abs(way.y)) * 0.98;
    int looks = int(Picture.z);
    float open = 0.0;
    for (int i = 0; i < looks; i++) {
        vec2 to = clamp(place + look(i, turn) * 0.012, -0.995, 0.995) * 0.5 + 0.5;
        to.x = (to.x + step(0.0, way.y)) * 0.5;
        open += step(far - 0.06, texture(Sampler2, to).r);
    }
    return mix(1.0, open / float(looks), Heart.w);
}

float shine(vec3 n, vec3 l, vec3 v, float gloss) {
    float sharp = exp2(2.0 + 7.0 * gloss);
    return pow(max(0.0, dot(n, normalize(l + v))), sharp) * (sharp + 2.0) * 0.04 * gloss;
}

void main() {
    // So much of the box one pixel covers. It has to be known before anything is thrown away.
    vec3 covers = fwidth(local * reach);
    float noise = min(0.999, fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))));
#ifdef RUSHING
    // Every pixel shows only one of the copies, and its neighbours others: together they are a smear.
    if (noise < share.x || noise >= share.y) {
        discard;
    }
#endif
    // The two ways across this face. The second one is the long way of a leg or a thread.
    vec3 which = abs(facing);
    vec2 at = which.x > 0.5 ? local.zy : which.y > 0.5 ? local.xz : local.xy;
    vec2 size = which.x > 0.5 ? reach.zy : which.y > 0.5 ? reach.xz : reach.xy;
    vec3 across = which.x > 0.5 ? wayZ : wayX;
    vec3 along = which.y > 0.5 ? wayZ : wayY;
    vec3 n = normalize(facing.x * wayX + facing.y * wayY + facing.z * wayZ);
    vec3 flat_ = n;
    vec3 v = normalize(Eye.xyz - world);
    int kind = int(own.x + 0.5);
    vec3 color;
    float gloss;
    float grown = 0.0;
    if (kind >= 1000) {
        // A part of the player: the tint says how many pixels it is wide, high and deep.
        vec3 part = tint.rgb;
        vec2 from = vec2(float((kind - 1000) % 64), float((kind - 1000) / 64));
        vec3 k = local * 0.5 + 0.5;
        vec2 pixel;
        if (which.z > 0.5) {
            pixel = facing.z > 0.0 ? vec2(part.z + k.x * part.x, part.z + (1.0 - k.y) * part.y)
                    : vec2(2.0 * part.z + part.x + (1.0 - k.x) * part.x, part.z + (1.0 - k.y) * part.y);
        } else if (which.x > 0.5) {
            pixel = facing.x > 0.0 ? vec2(part.z + part.x + (1.0 - k.z) * part.z, part.z + (1.0 - k.y) * part.y)
                    : vec2(k.z * part.z, part.z + (1.0 - k.y) * part.y);
        } else {
            pixel = vec2(part.z + (facing.y > 0.0 ? 0.0 : part.x) + k.x * part.x, k.z * part.z);
            // An arm and a leg are two pieces: where they bend, the ends show the rows that meet there.
            int row = (kind - 1000) / 64 % 16;
            if (part.y < 7.0 && (row == 6) == (facing.y > 0.0)) {
                pixel = vec2(part.z + k.x * part.x, part.z + (row == 6 ? k.z * 2.0 : 6.0 - k.z * 2.0));
            }
        }
        ivec2 texel = ivec2(from + clamp(pixel, vec2(0.02), vec2(2.0 * (part.x + part.z), part.z + part.y) - 0.02));
        vec4 skin = texelFetch(Sampler4, texel * textureSize(Sampler4, 0).x / 64, 0);
        if (skin.a < 0.5) {
            discard;
        }
        color = pow(skin.rgb, vec3(2.2)) * 0.56;
        gloss = 0.18;
    } else {
        kind = min(kind, 15);
        // Whole pixels on every face.
        vec2 count = max(vec2(1.0), floor(size * 2.0 * PIXELS + 0.5));
        vec2 cell = floor(clamp(at * 0.5 + 0.5, 0.0, 0.9999) * count);
        ivec2 start = ivec2(floor(vec2(fract(own.y * 61.7), fract(own.y * 17.3 + dot(which, vec3(0.13, 0.37, 0.61)))) * 32.0));
        ivec2 tile = ivec2(kind % 8, kind / 8) * 32;
        ivec2 texel = (ivec2(cell) + start) & 31;
        vec4 stuff = texelFetch(Sampler0, tile + texel, 0);
        // Pixels smaller than those of the picture would only flicker.
        vec2 small = (which.x > 0.5 ? covers.zy : which.y > 0.5 ? covers.xz : covers.xy) * PIXELS;
        float near = clamp(1.6 - max(small.x, small.y) * 0.9, 0.0, 1.0);
        vec3 much = mix(vec3(0.52), stuff.rgb * stuff.rgb * 2.0, 0.25 + 0.75 * near);
        color = tint.rgb * much;
        gloss = GLOSS[kind];
        // The pixels stand out from the face by their height.
        vec2 slope = vec2(texelFetch(Sampler0, tile + ((texel + ivec2(1, 0)) & 31), 0).a - texelFetch(Sampler0, tile + ((texel + ivec2(31, 0)) & 31), 0).a,
                texelFetch(Sampler0, tile + ((texel + ivec2(0, 1)) & 31), 0).a - texelFetch(Sampler0, tile + ((texel + ivec2(0, 31)) & 31), 0).a);
        n = normalize(n - (across * slope.x + along * slope.y) * near * (kind == GLARE ? 0.0 : 0.85));
        // Every block has edges that are worn.
        vec2 rim = (1.0 - abs(at)) * size * PIXELS;
        float edge = (1.0 - smoothstep(0.6, 1.1, min(rim.x, rim.y))) * near * step(0.09, min(size.x, size.y));
        color *= 1.0 + edge * (kind < 4 ? 0.30 : 0.16) * (0.4 + 0.6 * flat_.z);
        if (kind == 2 || kind == 3) {
            // Water stands in the low places of the floor.
            float wet = smoothstep(0.50, 0.62, soft(world.xy * 0.42 + 7.3) * 0.75 + 0.25 * (1.0 - stuff.a)) * step(0.7, flat_.z);
            color *= mix(1.0, 0.42, wet);
            gloss = mix(gloss, 0.92, wet);
            n = normalize(mix(n, vec3(0.012 * sin(world.x * 9.0 + Eye.w * 1.3), 0.012 * sin(world.y * 8.0 - Eye.w), 1.0), wet * 0.92));
            grown = wet;
        }
        if (kind == GLARE) {
            fragColor = vec4(tint.rgb * tint.a, STILL);
            return;
        }
    }

    vec2 turn = vec2(cos(noise * 6.2831853), sin(noise * 6.2831853));
    float open = mix(1.0, texture(Sampler3, gl_FragCoord.xy / Picture.xy).r, Picture.w);
    float bounce = open * open;

    // The light of the cave itself: cold from above, what the floor throws back from below.
    vec3 light = mix(Below.rgb, Above.rgb, n.z * 0.5 + 0.5) * open;
    vec3 glint = vec3(0.0);

    vec3 to = Lamp.xyz - world;
    float far = length(to);
    to /= far;
    float falls = max(0.0, dot(n, to));
    if (falls > 0.0 && LampColor.r + LampColor.g + LampColor.b > 0.001) {
        vec3 much = LampColor.rgb * lamp(world + flat_ * 0.03, turn) * mix(1.0, open, 0.35);
        light += much * falls;
        glint += much * shine(n, to, v, gloss);
    }

    to = Heart.xyz - world;
    far = length(to);
    to /= max(far, 1e-4);
    vec3 warm = HeartColor.rgb;
    if (kind >= 1000) {
        // Clothes keep their colour in the golden light.
        warm = mix(warm, vec3(dot(warm, vec3(0.40, 0.45, 0.15))), 0.75);
    }
    if (warm.r > 0.001) {
        float fade = 1.0 / (0.30 + far * far * 0.42);
        float reached = heart(world + flat_ * 0.03, turn);
        // Some of it comes through the silk everywhere.
        vec3 much = warm * fade * mix(0.10, 1.0, reached) * mix(1.0, open, 0.5);
        light += much * max(0.0, dot(n, to) * 0.92 + 0.08);
        glint += much * shine(n, to, v, gloss);
    }
    for (int i = 0; i < 4; i++) {
        if (Spots[i].w > 0.0) {
            to = Spots[i].xyz - world;
            far = length(to);
            to /= max(far, 1e-4);
            float fade = max(0.0, 1.0 - far / Spots[i].w);
            vec3 much = SpotColors[i].rgb * fade * fade / (0.25 + far * far) * mix(1.0, open, 0.6);
            light += much * max(0.0, dot(n, to) * 0.8 + 0.2);
            glint += much * shine(n, to, v, gloss);
        }
    }

    // What looks past the camera catches the light from behind.
    float grazing = 1.0 - max(0.0, dot(n, v));
    grazing *= grazing * grazing;
    light += Rim.rgb * pow(max(0.0, dot(n, RimWay.xyz)), 1.5) * bounce;
    vec3 c = color * light + Rim.rgb * grazing * 0.35 * bounce * (0.4 + color);
    c += glint * mix(vec3(1.0), color * 3.0, 0.5);
    if (grown > 0.0) {
        // Water mirrors the glow in the air.
        c += (Above.rgb * 0.5 + HeartColor.rgb * 0.02) * grazing * grown;
    }
    if (kind == SILK || kind == SILK + 1) {
        // Light that shines through the silk: thin places are brighter.
        c += HeartColor.rgb * tint.a * (0.25 + 0.75 * color * color);
    } else if (kind < 1000) {
        c += tint.rgb * tint.a;
    }
    float gone = 1.0 - exp(-pow(length(world - Eye.xyz) * Air.w, 2.0));
    fragColor = vec4(mix(c, Air.rgb, gone), STILL);
}
