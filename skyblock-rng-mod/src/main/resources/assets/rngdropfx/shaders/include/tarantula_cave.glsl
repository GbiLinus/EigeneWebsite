// What everything that draws the boxes of the Tarantula film knows about the camera and the light, see TarantulaTake.
layout(std140) uniform CaveNumbers {
    mat4 Camera;
    // From a place in the cave to its place on the picture the lamp sees.
    mat4 Lamplight;
    // The eye, and the seconds of the film.
    vec4 Eye;
    // The lamp above the hole in the ceiling, and the cosine of the angle in which it shines.
    vec4 Lamp;
    vec4 LampWay;
    vec4 LampColor;
    // The light in the cocoon: its place, how much the silk holds it back, and its colour.
    vec4 Heart;
    vec4 HeartColor;
    // Small lamps without shadows: place and reach, and their colours.
    vec4 Spots[4];
    vec4 SpotColors[4];
    // The dark the cave fades into, and how soon.
    vec4 Air;
    // The light that comes from everywhere: from above, from the floor, and past things from behind. The last numbers of
    // the third one and its way say where a shadow is looked up, see tarantula_box.fsh.
    vec4 Above;
    vec4 Below;
    vec4 Rim;
    vec4 RimWay;
    // The size of the picture, how many looks a shadow takes, how dark the corners are.
    vec4 Picture;
};
