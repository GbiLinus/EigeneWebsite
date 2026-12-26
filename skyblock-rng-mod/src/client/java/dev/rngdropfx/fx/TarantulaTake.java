package dev.rngdropfx.fx;

import java.util.Arrays;

/**
 * The numbers the shaders of the Tarantula film need for one picture: what {@link TarantulaStory} tells of the camera
 * and the light, in the order of the blocks in {@code tarantula_*.fsh}.
 *
 * <p>Plain arithmetic without Minecraft classes, so the film can also be looked at outside the game, see {@code
 * film/tarantula}.
 */
final class TarantulaTake {
	/** Every block has room for this many numbers. */
	static final int NUMBERS = 112;
	/** So many places around a point {@code tarantula_box.fsh} knows where a shadow can be looked up. */
	static final int LOOKS = 16;
	/** The lamp shines in a cone this wide, half of it in degrees. */
	private static final double CONE = 9.6;
	private static final double NEAR = 0.05;
	private static final double FAR = 60.0;

	private static final double[] LAMP_WAY = PhoenixStory.unit(TarantulaCave.POOL[0] - TarantulaCave.LAMP[0], TarantulaCave.POOL[1] - TarantulaCave.LAMP[1],
			TarantulaCave.POOL[2] - TarantulaCave.LAMP[2]);

	private TarantulaTake() {
	}

	/**
	 * For everything that draws boxes for the camera.
	 *
	 * @param tangent  what the camera sees above its middle, as the tangent of the angle
	 * @param movedX   how far the picture is moved, in halves of its width
	 * @param looks    how often a shadow is looked up, at most {@link #LOOKS} times
	 * @param take     which of the pictures this is that one moment is made of: each looks at other places
	 * @param dark     how much the corners are darkened
	 * @param zeroToOne how the graphics card counts depth
	 */
	static float[] cave(TarantulaStory.Light light, PhoenixStory.Camera camera, double t, double width, double height, double tangent, double movedX, double movedY,
			int looks, int take, double dark, boolean zeroToOne) {
		float[] to = new float[NUMBERS];
		double[] eye = camera.eye();
		view(to, camera.basis(), eye, tangent * width / height, tangent, NEAR, FAR, movedX, movedY, zeroToOne);
		light(to, light);
		put(to, 32, eye[0], eye[1], eye[2], t);
		put(to, 108, width, height, looks, dark);
		int step = LOOKS / looks;
		to[103] = take % step;
		to[107] = step;
		return to;
	}

	/** For the picture of the cave as the lamp sees it. */
	static float[] lamp(TarantulaStory.Light light, boolean zeroToOne) {
		float[] to = new float[NUMBERS];
		double tangent = Math.tan(Math.toRadians(CONE * 1.04));
		view(to, lampBasis(), TarantulaCave.LAMP, tangent, tangent, 2.0, 45.0, 0.0, 0.0, zeroToOne);
		light(to, light);
		return to;
	}

	/**
	 * For the picture of the cave as the light in the cocoon sees it.
	 *
	 * @param side -1 for what lies before it, 1 for what lies behind it
	 */
	static float[] heart(TarantulaStory.Light light, double side) {
		float[] to = new float[NUMBERS];
		light(to, light);
		to[35] = (float) side;
		return to;
	}

	/** For the air and the dark corners, which walk along the ways the camera looks. */
	static float[] air(TarantulaStory.Light light, PhoenixStory.Camera camera, double t, double width, double height, double tangent, int steps) {
		float[] to = new float[NUMBERS];
		double[] b = camera.basis();
		double[] eye = camera.eye();
		double wide = tangent * width / height;
		put(to, 0, -b[6], -b[7], -b[8], 0.0);
		put(to, 4, b[0] * wide, b[1] * wide, b[2] * wide, 0.0);
		put(to, 8, b[3] * tangent, b[4] * tangent, b[5] * tangent, 0.0);
		put(to, 12, eye[0], eye[1], eye[2], t);
		lampPlace(to, 16);
		put(to, 24, light.lamp[0], light.lamp[1], light.lamp[2], 0.0);
		put(to, 28, light.heart[0], light.heart[1], light.heart[2], light.closed);
		put(to, 32, light.warm[0], light.warm[1], light.warm[2], 0.0);
		lookUp(to, 36);
		put(to, 52, width, height, steps, light.mist);
		put(to, 56, light.puff[0], light.puff[1], light.puff[2], light.puff[3]);
		put(to, 60, light.dust, 0.0, 0.0, 0.0);
		return to;
	}

	private static void light(float[] to, TarantulaStory.Light light) {
		lookUp(to, 16);
		lampPlace(to, 36);
		put(to, 44, light.lamp[0], light.lamp[1], light.lamp[2], 0.0);
		put(to, 48, light.heart[0], light.heart[1], light.heart[2], light.closed);
		put(to, 52, light.warm[0], light.warm[1], light.warm[2], 0.0);
		for (int i = 0; i < TarantulaStory.Light.SPOTS; i++) {
			double[] spot = light.spots[i];
			put(to, 56 + i * 4, spot[0], spot[1], spot[2], spot[3]);
			put(to, 72 + i * 4, spot[4], spot[5], spot[6], 0.0);
		}
		put(to, 88, light.dark[0], light.dark[1], light.dark[2], light.fog);
		put(to, 92, light.above[0], light.above[1], light.above[2], 0.0);
		put(to, 96, light.below[0], light.below[1], light.below[2], 0.0);
		put(to, 100, light.rim[0], light.rim[1], light.rim[2], 0.0);
		double[] way = PhoenixStory.unit(light.rimWay[0], light.rimWay[1], light.rimWay[2]);
		put(to, 104, way[0], way[1], way[2], 0.0);
	}

	private static void lampPlace(float[] to, int at) {
		put(to, at, TarantulaCave.LAMP[0], TarantulaCave.LAMP[1], TarantulaCave.LAMP[2], Math.cos(Math.toRadians(CONE)));
		put(to, at + 4, LAMP_WAY[0], LAMP_WAY[1], LAMP_WAY[2], 0.0);
	}

	private static double[] lampBasis() {
		return new PhoenixStory.Camera(TarantulaCave.LAMP, TarantulaCave.POOL, 20.0, 0.0).basis();
	}

	/** From a place in the cave to its place on the lamp's picture, 0 to 1. */
	private static void lookUp(float[] to, int at) {
		float[] m = new float[16];
		double tangent = Math.tan(Math.toRadians(CONE * 1.04));
		view(m, lampBasis(), TarantulaCave.LAMP, tangent, tangent, 2.0, 45.0, 0.0, 0.0, true);
		for (int c = 0; c < 4; c++) {
			m[c * 4] = 0.5F * (m[c * 4] + m[c * 4 + 3]);
			m[c * 4 + 1] = 0.5F * (m[c * 4 + 1] + m[c * 4 + 3]);
		}
		System.arraycopy(m, 0, to, at, 16);
	}

	/** The matrix of a camera, column by column. */
	static void view(float[] to, double[] b, double[] eye, double wide, double high, double near, double far, double movedX, double movedY, boolean zeroToOne) {
		double[] seen = new double[16];
		for (int c = 0; c < 3; c++) {
			seen[c * 4] = b[c];
			seen[c * 4 + 1] = b[3 + c];
			seen[c * 4 + 2] = b[6 + c];
		}
		for (int r = 0; r < 3; r++) {
			seen[12 + r] = -(b[r * 3] * eye[0] + b[r * 3 + 1] * eye[1] + b[r * 3 + 2] * eye[2]);
		}
		seen[15] = 1.0;
		double deep = zeroToOne ? far / (near - far) : (far + near) / (near - far);
		double deeper = zeroToOne ? near * far / (near - far) : 2.0 * near * far / (near - far);
		for (int c = 0; c < 4; c++) {
			double x = seen[c * 4];
			double y = seen[c * 4 + 1];
			double z = seen[c * 4 + 2];
			double w = seen[c * 4 + 3];
			to[c * 4] = (float) (x / wide - z * movedX);
			to[c * 4 + 1] = (float) (y / high - z * movedY);
			to[c * 4 + 2] = (float) (z * deep + w * deeper);
			to[c * 4 + 3] = (float) -z;
		}
	}

	private static void put(float[] to, int at, double x, double y, double z, double w) {
		to[at] = (float) x;
		to[at + 1] = (float) y;
		to[at + 2] = (float) z;
		to[at + 3] = (float) w;
	}

	/** For the last step: brightness, glow and white of the finished picture. */
	static float[] develop(TarantulaStory.Light light, double t, double width, double height) {
		float[] to = new float[NUMBERS];
		Arrays.fill(to, 0.0F);
		put(to, 0, light.exposure, light.bloom, light.white, 1.0);
		put(to, 4, light.whiteColor[0], light.whiteColor[1], light.whiteColor[2], t);
		put(to, 8, width / height, 0.75, 1.10, 0.028);
		return to;
	}
}
