package dev.rngdropfx.fx;

import static dev.rngdropfx.fx.PhoenixStory.bump;
import static dev.rngdropfx.fx.PhoenixStory.easeOut;
import static dev.rngdropfx.fx.PhoenixStory.ramp;
import static dev.rngdropfx.fx.PhoenixStory.ss;

/**
 * The story of the Tarantula film: what happens when, how the camera sees it and how it is lit.
 *
 * <p>In a dark cave hangs a cocoon, wrapped all around. Something in it kicks. Step by step its wrapping tears and whips
 * away, more and more light gets out, and out of the last bands bursts the drop.
 *
 * <p>Everything is a function of the seconds of the film, plain arithmetic without Minecraft classes.
 */
final class TarantulaStory {
	/** The moments of the film, in seconds. */
	static final double BURST = 2.7;
	static final double NAME = 3.25;
	static final double LEAVE = 5.9;
	static final double END = 7.0;
	/** The steps in which the wrapping falls apart, faster and faster; the last one is the burst. */
	static final double[] TEARS = {1.10, 1.52, 1.87, 2.15, 2.38};

	/** Where the cocoon hangs. */
	static final double[] PLACE = {0.0, 0.3, 2.75};

	/**
	 * The light in the cocoon. The rarer the drop, the brighter it is, and it has the colour of the drop's name: who knows
	 * the colours of the game can guess before the last band tears.
	 *
	 * @param much   how bright
	 * @param warm   its colour as light
	 * @param core   the colour of what glows
	 * @param middle the same where it is hottest
	 */
	record Glow(double much, double[] warm, double[] core, double[] middle) {
		private static final double[] GOLD = {1.60, 0.62, 0.19};

		/** The light of a drop with a golden name. */
		static Glow gold(double much) {
			return new Glow(much, GOLD, new double[] {1.0, 0.50, 0.14}, new double[] {1.0, 0.72, 0.36});
		}

		/** @param name the colour of the drop's name; 0 if it has none */
		static Glow of(double much, int name) {
			double r = Math.pow((name >> 16 & 255) / 255.0, 2.2);
			double g = Math.pow((name >> 8 & 255) / 255.0, 2.2);
			double b = Math.pow((name & 255) / 255.0, 2.2);
			double most = Math.max(r, b);
			// Everything between red and yellow is gold here, and so is what has no colour; green would only look ill.
			if (g >= most || most - Math.min(g, Math.min(r, b)) < 0.25 || r >= g && g > b) {
				return gold(much);
			}
			double pale = 0.15;
			r += (1.0 - r) * pale;
			g += (1.0 - g) * pale;
			b += (1.0 - b) * pale;
			// As bright as the gold: half by what the eye makes of it, half by the light itself.
			double bright = Math.sqrt(0.797 / (0.2126 * r + 0.7152 * g + 0.0722 * b) * 2.41 / (r + g + b));
			double top = Math.max(r, Math.max(g, b));
			double[] core = {r / top, g / top, b / top};
			double[] middle = {core[0] + (1.0 - core[0]) * 0.45, core[1] + (1.0 - core[1]) * 0.45, core[2] + (1.0 - core[2]) * 0.45};
			return new Glow(much, new double[] {r * bright, g * bright, b * bright}, core, middle);
		}
	}

	private TarantulaStory() {
	}

	/** The last cut before a moment: an open shutter never reaches back over it. There is only one, in the flash of the burst. */
	static double cut(double t) {
		return t < BURST ? 0.0 : BURST;
	}

	// ----- The cocoon -----

	/** The kicks from inside: when, from where around it, how high, how far. Each tears something a moment later. */
	static final double[][] KICKS = {{0.70, -1.35, 0.15, 0.09}, {1.06, -2.20, -0.25, 0.13}, {1.47, -0.80, 0.30, 0.15}, {1.83, -1.70, -0.10, 0.15}, {2.11, -2.50, 0.2, 0.16},
			{2.34, -1.20, -0.3, 0.17}, {2.52, -1.90, 0.1, 0.19}};

	/** How much of the wrapping has torn, 0 to 1. */
	static double torn(double t) {
		double sum = 0.0;
		for (double tear : TEARS) {
			sum += ss(t, tear, tear + 0.10);
		}
		return sum / TEARS.length;
	}

	/** The heart that beats in it: slow, then faster. */
	static double beat(double t) {
		double sum = 0.0;
		double at = 0.40;
		double step = 0.50;
		for (int i = 0; i < 12 && at < BURST; i++) {
			sum += bump(t, at, 0.05, 0.15) + 0.6 * bump(t, at + 0.17, 0.04, 0.14);
			at += step;
			step *= 0.88;
		}
		return sum;
	}

	static TarantulaCocoon.State cocoon(double t) {
		TarantulaCocoon.State s = new TarantulaCocoon.State();
		s.time = t;
		for (int i = 0; i < TEARS.length; i++) {
			s.torn[i] = t - TEARS[i];
		}
		s.burst = t - BURST;
		s.light = 0.30 + 0.35 * beat(t) + 0.7 * torn(t);
		for (int i = 0; i < KICKS.length; i++) {
			s.kicks[i] = KICKS[i][3] * bump(t, KICKS[i][0], 0.045, 0.10);
		}
		return s;
	}

	/** Where the cocoon hangs, and how it is turned: it sways, and jerks when something kicks. */
	static double[] cocoonPlace(double t) {
		double jerk = 0.0;
		for (double[] kick : KICKS) {
			double after = t - kick[0];
			if (after > 0.0) {
				jerk += kick[3] * Math.exp(-5.0 * after) * Math.sin(after * 21.0);
			}
		}
		double tremble = 0.012 * ss(t, 2.0, BURST) * Math.sin(t * 71.0);
		return new double[] {PLACE[0] + 0.05 * Math.sin(t * 1.6) + jerk * 0.45 + tremble, PLACE[1] + 0.03 * Math.sin(t * 1.3), PLACE[2] + jerk * 0.15, 0.5 * t + jerk * 1.6,
				jerk * 0.5 + 0.03 * Math.sin(t * 1.6)};
	}

	// ----- The camera -----

	/** Moves as a hand does that holds a camera. */
	private static void hand(double[] at, double t, double much) {
		at[0] += much * (0.55 * Math.sin(t * 1.31) + 0.30 * Math.sin(t * 2.87 + 1.0) + 0.15 * Math.sin(t * 5.3 + 2.0));
		at[1] += much * (0.55 * Math.sin(t * 1.07 + 2.2) + 0.30 * Math.sin(t * 2.41 + 0.4));
		at[2] += much * (0.50 * Math.sin(t * 1.63 + 4.0) + 0.30 * Math.sin(t * 3.29 + 3.0) + 0.20 * Math.sin(t * 6.1));
	}

	/** How much the picture trembles. */
	private static double shake(double t) {
		double sum = 0.016 * torn(t) * (t < BURST ? 1.0 : 0.0) + 0.070 * bump(t, BURST, 0.015, 0.25);
		for (double tear : TEARS) {
			sum += 0.014 * bump(t, tear, 0.015, 0.10);
		}
		return sum;
	}

	static PhoenixStory.Camera camera(double t) {
		return camera(t, t);
	}

	/**
	 * @param t   where the camera is on its way
	 * @param now when the picture is taken: it trembles as a whole, so that it stays sharp
	 */
	static PhoenixStory.Camera camera(double t, double now) {
		double[] eye;
		double[] to;
		double fov;
		double roll = 0.0;
		double hand;
		if (t < BURST) {
			// From all of it to close by.
			double u = ramp(t, 0.0, BURST);
			u = u * u * 0.6 + u * 0.4;
			eye = new double[] {1.05 - 0.65 * u, -4.35 + 1.45 * u, 2.20 + 0.40 * u};
			to = new double[] {-0.02, 0.3, 2.80 - 0.06 * u};
			fov = 46.0;
			roll = 0.03 * Math.sin(t * 0.9);
			hand = 0.016;
		} else {
			double u = easeOut(t, BURST, BURST + 1.0);
			double drift = ramp(t, BURST, END);
			eye = new double[] {0.55 - 0.60 * drift, -4.10 - 1.75 * u, 2.15 - 0.15 * u};
			// The light where the drop comes out stays in the same place of the picture, see FilmDrop.
			to = new double[] {0.0, PLACE[1], 2.26 - 0.19 * u};
			fov = 50.0;
			hand = 0.012;
		}
		hand(eye, t, hand);
		double shaken = shake(now);
		if (shaken > 1.0E-4) {
			to[0] += shaken * (Math.sin(now * 61.0) + 0.6 * Math.sin(now * 97.0 + 1.0));
			to[2] += shaken * (Math.sin(now * 73.0 + 2.0) + 0.6 * Math.sin(now * 109.0));
			roll += shaken * 0.25 * Math.sin(now * 53.0);
		}
		return new PhoenixStory.Camera(eye, to, fov, roll);
	}

	// ----- The light -----

	/** The light of a moment, in numbers that mean light: twice as much is twice as bright. */
	static final class Light {
		static final int SPOTS = 4;
		/** The lamp above the hole. */
		final double[] lamp = new double[3];
		/** The light in the cocoon: where it is, its colour, and how much the silk holds it back. */
		final double[] heart = {0.0, 0.0, 3.0};
		final double[] warm = new double[3];
		double closed = 1.0;
		/** Small lamps: place, reach, colour. */
		final double[][] spots = new double[SPOTS][7];
		final double[] dark = {0.0060, 0.0050, 0.0140};
		double fog = 0.048;
		final double[] above = new double[3];
		final double[] below = new double[3];
		final double[] rim = new double[3];
		final double[] rimWay = {0.45, 0.80, 0.42};
		double mist = 0.55;
		double exposure = 1.0;
		double bloom = 0.40;
		double white;
		final double[] whiteColor = {1.0, 0.97, 0.92};
		/** How far away it is sharp, 0 if everything is, and how soft the rest gets. */
		double focus;
		double soft;
		double deep = 1.0;
	}

	static void set(double[] to, double x, double y, double z) {
		to[0] = x;
		to[1] = y;
		to[2] = z;
	}

	/** @param glow the light in the cocoon */
	static Light light(double t, Glow glow) {
		Light k = new Light();
		// The more light gets out of the cocoon, the less there is of the cold one.
		double warmth = ss(t, 0.6, 2.4);
		double moon = 1.0 - 0.62 * warmth;
		set(k.lamp, 2.7 * moon, 3.1 * moon, 4.5 * moon);
		double calm = 1.0 - 0.35 * warmth;
		set(k.above, 0.105 * calm, 0.110 * calm, 0.205 * calm);
		set(k.below, 0.060 * calm, 0.050 * calm, 0.100 * calm);
		set(k.rim, 0.28 * calm, 0.33 * calm, 0.62 * calm);
		// A little light for the side of the wrapping that looks at the camera.
		double front = 1.0 - 0.75 * warmth;
		double[] spot = k.spots[0];
		set(spot, -1.7, -2.4, 3.5);
		spot[3] = 6.5;
		spot[4] = 2.1 * front;
		spot[5] = 2.1 * front;
		spot[6] = 2.8 * front;
		double[] c = cocoonPlace(t);
		double after = t - BURST;
		double much = after < 0.0 ? 0.35 + 0.75 * beat(t) + 2.6 * torn(t) + 3.0 * ss(t, BURST - 0.14, BURST) : 3.4 + 9.0 * Math.exp(-3.2 * after);
		much *= glow.much * (1.0 - 0.92 * ss(t, LEAVE, END - 0.35));
		set(k.heart, after < 0.0 ? c[0] : PLACE[0], after < 0.0 ? c[1] : PLACE[1], after < 0.0 ? c[2] : PLACE[2]);
		set(k.warm, glow.warm[0] * much, glow.warm[1] * much, glow.warm[2] * much);
		k.closed = after < 0.0 ? 1.0 : 1.0 - ss(after, 0.0, 0.25);
		k.white = 0.92 * bump(t, BURST + 0.02, 0.03, 0.080);
		k.exposure = 1.0 + 2.4 * bump(t, BURST, 0.06, 0.16);
		if (after < 0.0) {
			// The cocoon is sharp, the cave behind it gets soft.
			double[] eye = camera(t).eye();
			k.focus = Math.sqrt(Math.pow(eye[0] - c[0], 2.0) + Math.pow(eye[1] - c[1], 2.0) + Math.pow(eye[2] - c[2], 2.0)) - 0.35;
			k.soft = 0.010;
			k.deep = 0.95;
		}
		return k;
	}
}
