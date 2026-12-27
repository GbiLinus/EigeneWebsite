package dev.rngdropfx.fx;

import static dev.rngdropfx.fx.BoxList.chance;

/**
 * The cocoon of the Tarantula film: silk wound around a light. At first a closed shell of wide bands hides all of it, held
 * by ribbons that cross them. The shell tears in a few steps; each time some bands whip away, each as one long ribbon, and
 * more and more light gets out between the loose bands below, until these burst as well.
 *
 * <p>z is up; the middle of the cocoon is the joint it is built on. The ribbons fly in the directions of that joint.
 */
final class TarantulaCocoon {
	/** Half its width and half its height. */
	static final double WIDE = 0.60;
	static final double HIGH = 0.98;
	/** What a band belongs to: the loose ones that hold until the end, the closed shell around them, or what crosses it. */
	private static final int LOOSE = 0;
	private static final int SHELL = 1;
	private static final int CROSS = 2;
	private static final int[] BANDS = {15, 15, 10};
	/** In which step each band of the shell tears, from the top to the bottom: first a hole here and there. */
	private static final int[] STEP = {3, 1, 4, 2, 0, 3, 1, 4, 2, 0, 3, 1, 4, 0, 2};
	private static final int PARTS = 18;

	private static final double[] SILK = {0.50, 0.47, 0.54};

	/** What a cocoon looks like at a moment. */
	static final class State {
		/** For every step the seconds since it tore; less than 0: it holds. */
		final double[] torn = new double[TarantulaStory.TEARS.length];
		/** Seconds since everything burst; less than 0: not yet. */
		double burst = -1.0;
		/** How bright the light in it is; how much of it shines through the silk. */
		double light;
		/** Its colour, and that of its hottest part. */
		double[] core;
		double[] middle;
		/** How far each of the kicks from the inside goes, see {@link TarantulaStory#KICKS}. */
		final double[] kicks = new double[TarantulaStory.KICKS.length];
		double time;
	}

	private final BoxList to;
	private final double[][] points = new double[PARTS + 1][3];
	private final double[][] sides = new double[PARTS + 1][3];

	TarantulaCocoon(BoxList to) {
		this.to = to;
	}

	void build(State s) {
		for (int i = 0; i < BANDS[LOOSE]; i++) {
			band(s, i, LOOSE, s.burst);
		}
		// Not all at the same moment.
		for (int i = 0; i < BANDS[SHELL]; i++) {
			band(s, i, SHELL, s.torn[STEP[i]] - 0.045 * chance(i + 430.0));
		}
		for (int i = 0; i < BANDS[CROSS]; i++) {
			band(s, i, CROSS, s.torn[i / 2]);
		}
		if (s.burst < 0.0) {
			knots(s);
			core(s);
		}
	}

	/** Where the band lies on the cocoon: a place around it (0..1), pushed out by what is inside. */
	private static void lie(State s, int i, int kind, double u, double[] at, double[] side) {
		double angle = u * Math.PI * 2.0 + chance(i + (kind == LOOSE ? 20.0 : kind == SHELL ? 80.0 : 60.0)) * 6.0;
		double middle;
		double lean;
		double off;
		double wave = i * 1.9;
		if (kind == CROSS) {
			// The outer ones cross the others.
			middle = Math.PI * (0.18 + 0.64 * ((i * 3) % BANDS[CROSS] + 0.5) / BANDS[CROSS]);
			lean = (i % 2 == 0 ? 1.0 : -1.0) * chance(i + 61.0, 0.42, 0.85);
			off = 0.082 + 0.016 * (i % 3);
		} else {
			middle = Math.PI * (i + 0.72) / (BANDS[kind] + 0.44);
			// The shell leaves no gap: all of its bands lean the same way.
			lean = kind == SHELL ? 0.11 : chance(i + 21.0, -0.16, 0.16);
			off = kind == SHELL ? 0.040 + 0.022 * (i % 2) : 0.0;
			wave = kind == SHELL ? 0.0 : wave;
		}
		double v = middle + lean * Math.sin(angle + wave) * Math.sin(middle);
		v = Math.max(0.12, Math.min(Math.PI - 0.12, v));
		double round = Math.pow(Math.sin(v), 0.82);
		double r = WIDE * round + off;
		double z = Math.cos(v) * HIGH;
		// Fuller below than above.
		r *= 1.0 - 0.13 * z / HIGH;
		r += kick(s, angle, z / HIGH);
		at[0] = Math.cos(angle) * r;
		at[1] = Math.sin(angle) * r;
		at[2] = z;
		// Across the band: along the cocoon from its top to its bottom.
		double slope = Math.cos(v) * WIDE / Math.sqrt(Math.pow(Math.cos(v) * WIDE, 2.0) + Math.pow(Math.sin(v) * HIGH, 2.0));
		side[0] = Math.cos(angle) * -slope;
		side[1] = Math.sin(angle) * -slope;
		side[2] = Math.sqrt(Math.max(0.0, 1.0 - slope * slope));
	}

	/** How far the kicks push this place out: about as far as the strongest one, without a jump from one to the next. */
	private static double kick(State s, double angle, double high) {
		double sum = 0.0;
		for (int i = 0; i < s.kicks.length; i++) {
			if (s.kicks[i] > 1.0E-4) {
				double one = s.kicks[i] * Math.exp(-(1.0 - Math.cos(angle - TarantulaStory.KICKS[i][1])) * 3.2 - Math.pow((high - TarantulaStory.KICKS[i][2]) * 2.3, 2.0));
				sum += one * one * one * one;
			}
		}
		return Math.sqrt(Math.sqrt(sum));
	}

	private void band(State s, int i, int kind, double age) {
		boolean loose = kind == LOOSE;
		double own = i + (loose ? 200.0 : kind == SHELL ? 400.0 : 300.0);
		double shade = chance(own + 6.0, 0.72, 1.0) * (loose ? 1.0 : 1.3);
		double wide = switch (kind) {
			case LOOSE -> HIGH * 1.02 / BANDS[LOOSE] * chance(own + 5.0, 0.72, 0.96);
			// Each reaches under its neighbours.
			case SHELL -> 0.088 + 0.052 * Math.sin(Math.PI * (i + 0.72) / (BANDS[SHELL] + 0.44));
			default -> chance(own + 5.0, 0.040, 0.066);
		};
		double thin = loose ? 0.012 : 0.014;
		to.thing(1 + 3 * (i + (kind == LOOSE ? 0 : kind == SHELL ? BANDS[LOOSE] : BANDS[LOOSE] + BANDS[SHELL])));
		to.of(kind != CROSS && i % 3 != 1 ? BoxList.WOVEN : BoxList.SILK).paint(SILK[0] * shade, SILK[1] * shade, SILK[2] * shade);
		if (age < 0.0) {
			for (int k = 0; k <= PARTS; k++) {
				lie(s, i, kind, (double) k / PARTS * once(kind), points[k], sides[k]);
			}
			for (int k = 0; k < PARTS; k++) {
				to.glow((loose ? 0.115 : 0.008) * chance(own + k * 1.7, 0.6, 1.3)).strip(points[k], points[k + 1], sides[k], wide, thin);
			}
			to.glow(0.0);
			return;
		}
		// It tears in two; what bursts tears into more pieces.
		int pieces = loose ? 3 : 2;
		int each = PARTS / pieces;
		for (int n = 0; n < pieces; n++) {
			piece(s, i, kind, n, each, age, own + n * 17.0, wide, thin);
		}
		to.glow(0.0);
	}

	/** How far around the cocoon a band goes; those of the shell end over their own beginning. */
	private static double once(int kind) {
		return kind == SHELL ? 1.02 : 0.985;
	}

	/** One piece of a torn band. It comes loose at the end where it tore and follows that end like a flag. */
	private void piece(State s, int i, int kind, int n, int each, double age, double own, double wide, double thin) {
		boolean inner = kind == LOOSE;
		boolean back = !inner && n == 0;
		double[] from = points[0];
		lie(s, i, kind, once(kind) * (back ? each : n * each) / PARTS, from, sides[0]);
		double round = Math.max(1.0E-3, Math.hypot(from[0], from[1]));
		// Away from the cocoon, and on in the way the band was wound.
		double turned = inner ? chance(own, -0.7, 0.7) : back ? -0.95 : 0.95;
		double wx = (from[0] * Math.cos(turned) - from[1] * Math.sin(turned)) / round;
		double wy = (from[1] * Math.cos(turned) + from[0] * Math.sin(turned)) / round;
		double wz = chance(own + 1.0, -0.15, 0.75);
		double speed = inner ? chance(own + 2.0, 3.4, 7.2) : chance(own + 2.0, 2.4, 3.8);
		double left = Math.max(0.0, 1.0 - Math.max(0.0, age - 1.0) / 1.2);
		if (left <= 0.01) {
			return;
		}
		double spin = chance(own + 3.0, 2.0, 5.5) * (chance(own + 4.0) < 0.5 ? -1.0 : 1.0);
		double cx = from[0];
		double cy = from[1];
		double cz = from[2];
		for (int k = 0; k <= each; k++) {
			double u = (double) k / each;
			int part = back ? each - k : n * each + k;
			double[] at = points[k];
			double[] side = sides[k];
			lie(s, i, kind, (double) part / PARTS * once(kind), at, side);
			double loose = Math.max(0.0, age - (inner ? 0.05 : 0.16) * u);
			double far = speed * (1.0 - Math.exp(-1.9 * loose)) / 1.9;
			// The whole piece turns over around the end that flies ahead, and it flutters.
			double angle = spin * Math.max(0.0, loose - 0.10) * (0.45 + 0.55 * u);
			double x = at[0] - cx;
			double y = at[1] - cy;
			double z = at[2] - cz;
			double cos = Math.cos(angle);
			double sin = Math.sin(angle);
			double across = x * -wy + y * wx;
			double along = x * wx + y * wy;
			double turnedAcross = across * cos - z * sin;
			double turnedZ = z * cos + across * sin;
			double wave = 0.10 * Math.sin(u * 7.0 - age * 13.0 + own) * Math.min(1.0, loose * 4.0);
			double fall = 1.25 * loose * loose;
			at[0] = cx + wx * (along + far) - wy * turnedAcross + wave * wx;
			at[1] = cy + wy * (along + far) + wx * turnedAcross + wave * wy;
			at[2] = cz + turnedZ + wz * far + wave - fall;
			double sa = side[0] * -wy + side[1] * wx;
			double sl = side[0] * wx + side[1] * wy;
			double sz = side[2];
			double twist = angle * 0.8 + 1.4 * u * Math.min(1.0, loose * 2.0);
			double tc = Math.cos(twist);
			double ts = Math.sin(twist);
			double upright = sz * tc - sl * ts;
			double ahead = sl * tc + sz * ts;
			side[0] = wx * ahead - wy * sa;
			side[1] = wy * ahead + wx * sa;
			side[2] = upright;
		}
		for (int place = 0; place < each; place++) {
			// In the order they had in the band, so that each keeps its piece of silk.
			int k = back ? each - 1 - place : place;
			to.glow(0.07 * Math.exp(-2.0 * age)).strip(points[k], points[k + 1], sides[k], wide * left * (0.55 + 0.45 * Math.sin(Math.PI * (k + 0.5) / each)), thin);
		}
	}

	/** Threads that run from its top to where it hangs, and what is loose at its lower end. */
	private void knots(State s) {
		to.thing(1 + 3 * (BANDS[LOOSE] + BANDS[SHELL] + BANDS[CROSS])).of(BoxList.SILK).paint(SILK).glow(0.02);
		for (int i = 0; i < 7; i++) {
			double a = i * 0.8976 + 0.3;
			to.bar(Math.cos(a) * 0.17, Math.sin(a) * 0.17, HIGH * 0.95, Math.cos(a) * 0.012, Math.sin(a) * 0.012, HIGH + 0.52, 0.016, 0.016);
		}
		to.box(0.0, 0.0, HIGH * 0.985, 0.165, 0.165, 0.030).box(0.0, 0.0, HIGH + 0.50, 0.042, 0.042, 0.070).box(0.0, 0.0, -HIGH * 0.985, 0.150, 0.150, 0.030);
		for (int i = 0; i < 6; i++) {
			double a = i * 1.047 + 0.8;
			double swing = 0.05 * Math.sin(s.time * 2.1 + i);
			to.bar(Math.cos(a) * 0.09, Math.sin(a) * 0.09, -HIGH * 0.98, Math.cos(a) * 0.12 + swing, Math.sin(a) * 0.12, -HIGH - chance(i + 500.0, 0.14, 0.42), 0.008, 0.008);
		}
		to.glow(0.0);
	}

	/** What shines inside: a few cubes that turn into each other. */
	private void core(State s) {
		if (s.light <= 0.002) {
			return;
		}
		double beat = 1.0 + 0.10 * Math.sin(s.time * 9.0);
		to.push().turnZ(s.time * 1.9).turnX(s.time * 1.3);
		to.of(BoxList.GLARE).paint(s.core).glow(6.0 * s.light).box(0.0, 0.0, 0.0, 0.15 * beat, 0.15 * beat, 0.15 * beat);
		to.turnY(0.785).turnX(0.6).paint(s.middle).glow(8.0 * s.light).box(0.0, 0.0, 0.0, 0.135 * beat, 0.135 * beat, 0.135 * beat).glow(0.0).pop();
	}
}
