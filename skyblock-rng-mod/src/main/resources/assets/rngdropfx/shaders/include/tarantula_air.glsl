// What the steps of the Tarantula film know that walk along the ways the camera looks, see TarantulaTake.
layout(std140) uniform AirNumbers {
    // From the eye to the middle of the picture, and from there to its right and its upper edge.
    vec4 Forward;
    vec4 Right;
    vec4 Up;
    // The eye, and the seconds of the film.
    vec4 From;
    vec4 Lamp;
    vec4 LampWay;
    vec4 LampColor;
    vec4 Heart;
    vec4 HeartColor;
    mat4 Lamplight;
    // The size of the picture, how many steps, how thick the air is.
    vec4 Steps;
    // Dust that has been thrown up: its middle and how wide it is, and how thick.
    vec4 Puff;
    vec4 Dust;
};
