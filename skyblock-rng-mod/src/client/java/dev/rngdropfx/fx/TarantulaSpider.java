package dev.rngdropfx.fx;

import static dev.rngdropfx.fx.BoxList.chance;

/**
 * The spider of the Tarantula film, about 700 boxes: a body in two parts, eight legs with six joints each, jaws with
 * fangs, eight eyes, a mark that glows on her back, and hair that catches the light.
 *
 * <p>y looks forward, z is up and x to her right; one unit is a block. She is built onto a joint in the middle of the
 * part of her body that carries the legs.
 */
final class TarantulaSpider {
	private static final double[] FUR = {0.046, 0.031, 0.046};
	private static final double[] GREY = {0.170, 0.135, 0.180};
	private static final double[] DEEP = {0.030, 0.020, 0.032};
	private static final double[] RED = {0.46, 0.030, 0.036};
	private static final double[] GLOWING = {1.0, 0.040, 0.030};
	private static final double[] HORN = {0.085, 0.030, 0.045};

	/** Where on its way out every leg goes, how far it is lifted, and how far every joint after that bends, in degrees. */
	private static final double[][] HANG = {{57, 30, -36, -12, -17, -12}, {24, 36, -44, -14, -19, -12}, {-13, 36, -44, -14, -19, -12}, {-50, 32, -36, -12, -15, -10}};
	private static final double[][] THREAT = {{72, 66, -22, -8, -12, -24}, {43, 56, -30, -10, -15, -22}, {-4, 34, -48, -18, -17, -8}, {-45, 28, -40, -14, -15, -8}};
	private static final double[][] CURL = {{40, 84, -92, -60, -56, -36}, {15, 86, -94, -62, -58, -36}, {-13, 86, -94, -62, -58, -36}, {-38, 82, -90, -60, -56, -36}};
	private static final double[][] LIMP = {{50, 8, -16, -8, -10, -10}, {22, 4, -20, -10, -12, -10}, {-14, 6, -20, -10, -12, -10}, {-48, 10, -16, -8, -10, -8}};
	/** On her back: all joints bend towards the belly, and the feet meet above it. */
	private static final double[][] DEAD = {{46, -24, -74, -48, -62, -44}, {17, -30, -76, -50, -66, -44}, {-15, -30, -76, -50, -66, -44}, {-44, -24, -72, -46, -60, -42}};
	private static final double[] LONG = {1.10, 1.0, 0.90, 1.12};

	private static final String[] MARK = {"....#....", "...###...", "..##.##..", ".##...##.", "..##.##..", "...###...", "....#....", "...###...", "..#####..", ".###.###.",
			".##...##.", ".##.#.##.", "..##.##..", "...###...", "....#...."};

	/** How she holds herself. */
	static final class Pose {
		/** How much of each way to hold the legs is in it; what is missing to 1 is hanging calmly. */
		double threat;
		double curl;
		double limp;
		/** How far the legs of a dead one have sunk together above her belly, whatever else is said about them. */
		double dead;
		/** How far the jaws are open. */
		double mouth;
		/** How bright her four pairs of eyes are, and the mark on her back. */
		final double[] eyes = {1.0, 1.0, 1.0, 1.0};
		double mark = 1.0;
		/** The seconds of the film: she breathes, and her legs are never quite still. */
		double time;
		double alive = 1.0;
		/** How far the back part of her body is bent up and to the side, in degrees. */
		double bend = 12.0;
		double sway;
		/** How far all legs lag behind a fall, in degrees: up is plus. */
		double drag;
		/** Every leg on its own: how much further it has curled than the others. */
		final double[] ahead = new double[8];
	}

	/** So many parts of the scene she is, see {@link BoxList#part}: every eye and every jaw is one, for something comes and goes there. */
	static final int PARTS = 12;

	/** Where her thread comes out, once she is built. */
	final double[] thread = new double[3];

	private final BoxList to;

	TarantulaSpider(BoxList to) {
		this.to = to;
	}

	/**
	 * @param part the number of the first part she is
	 */
	void build(Pose p, int part) {
		to.part(part);
		body();
		eyes(p, part + 1);
		to.part(part + 9);
		jaw(p, 1.0);
		to.part(part + 10);
		jaw(p, -1.0);
		to.part(part + 11);
		palp(p, 1.0);
		palp(p, -1.0);
		for (int i = 0; i < 4; i++) {
			leg(p, i, 1.0);
			leg(p, i, -1.0);
		}
		back(p);
	}

	// ----- The front part -----

	private void body() {
		double[] wide = {0.29, 0.45, 0.55, 0.57, 0.50, 0.40};
		double[] high = {0.17, 0.235, 0.275, 0.295, 0.30, 0.27};
		to.of(BoxList.FUR);
		for (int i = 0; i < 6; i++) {
			double y = -0.55 + i * 0.215;
			to.paint(FUR, GREY, i % 2 == 0 ? 0.05 : 0.0).box(0.0, y, 0.0, wide[i] * 0.78, 0.112, high[i]);
			to.paint(FUR).box(0.0, y, -0.02, wide[i], 0.108, high[i] * 0.66);
		}
		// Paler hair runs like rays from the middle of the back.
		to.paint(GREY).push().move(0.0, -0.06, 0.300);
		for (int i = 0; i < 8; i++) {
			double a = Math.toRadians(22.5 + 45.0 * i);
			to.push().turnZ(a).turnX(-0.10).box(0.0, 0.25, -0.012, 0.032, 0.135, 0.022).pop();
		}
		to.of(BoxList.SHELL).paint(DEEP).box(0.0, 0.0, 0.0, 0.055, 0.085, 0.018).pop();
		// The head stands up a little.
		to.of(BoxList.FUR).paint(FUR).box(0.0, 0.53, 0.115, 0.285, 0.165, 0.205).paint(FUR, GREY, 0.35).box(0.0, 0.42, 0.292, 0.17, 0.20, 0.045);
		// Below: a plate of dark red horn.
		to.of(BoxList.SHELL).paint(RED[0] * 0.40, RED[1] * 0.5, RED[2] * 0.6).box(0.0, -0.02, -0.262, 0.255, 0.40, 0.040).paint(DEEP).box(0.0, 0.42, -0.20, 0.13, 0.10, 0.05);
		to.of(BoxList.FUR);
		for (int i = 0; i < 26; i++) {
			double a = chance(i + 40.0, 0.0, Math.PI * 2.0);
			double x = Math.cos(a) * 0.50;
			double y = Math.sin(a) * 0.56 - 0.02;
			hair(x, y, 0.10, Math.cos(a), Math.sin(a) - 0.5, 0.75, chance(i + 70.0, 0.10, 0.19), i);
		}
	}

	/** A single hair, thick enough to be seen. */
	private void hair(double x, double y, double z, double wayX, double wayY, double wayZ, double long_, int n) {
		double l = long_ / Math.sqrt(wayX * wayX + wayY * wayY + wayZ * wayZ);
		to.paint(FUR, GREY, chance(n + 11.0, 0.1, 0.9)).bar(x, y, z, x + wayX * l, y + wayY * l, z + wayZ * l, 0.0085, 0.0085);
	}

	private void eyes(Pose p, int part) {
		// Place, size, and the pair it belongs to.
		double[][] eyes = {{0.098, 0.700, 0.165, 0.066, 0}, {0.226, 0.672, 0.150, 0.046, 1}, {0.086, 0.645, 0.330, 0.043, 2}, {0.205, 0.590, 0.318, 0.036, 3}};
		for (double[] e : eyes) {
			double bright = p.eyes[(int) e[4]];
			boolean above = e[4] > 1.5;
			for (int side = -1; side <= 1; side += 2) {
				double x = e[0] * side;
				double s = e[3];
				to.part(part++).of(BoxList.SHELL).paint(DEEP);
				if (above) {
					to.box(x, e[1], e[2] - s * 0.55, s * 1.42, s * 1.42, s * 0.75);
				} else {
					to.box(x, e[1] - s * 0.55, e[2], s * 1.42, s * 0.75, s * 1.42);
				}
				// A dead eye is dark glass.
				to.paint(0.10, 0.012, 0.018).box(x, e[1], e[2], s * 0.94, s * 0.94, s * 0.94);
				if (bright > 0.004) {
					to.of(BoxList.GLARE).paint(GLOWING).glow(2.6 * bright).box(x, e[1], e[2], s, s, s);
					to.paint(1.0, 0.42, 0.30).glow(4.0 * bright);
					if (above) {
						to.box(x - s * 0.30, e[1] + s * 0.30, e[2] + s, s * 0.34, s * 0.34, s * 0.10);
					} else {
						to.box(x - s * 0.30, e[1] + s, e[2] + s * 0.30, s * 0.34, s * 0.10, s * 0.34);
					}
					to.glow(0.0);
				}
			}
		}
	}

	private void jaw(Pose p, double side) {
		double open = p.mouth;
		double trembling = 0.02 * Math.sin(p.time * 31.0 + side) * open * p.alive;
		to.push().move(side * 0.125, 0.60, -0.055).turnZ(-side * (0.03 + 0.30 * open)).turnX(-0.62 + 0.42 * open + trembling);
		to.of(BoxList.FUR).paint(FUR, GREY, 0.08).box(0.0, 0.16, 0.0, 0.112, 0.20, 0.125).paint(FUR).box(0.0, 0.20, 0.030, 0.085, 0.205, 0.118);
		// Two pale stripes and the red bristles at the end.
		to.paint(GREY).box(side * 0.045, 0.15, 0.142, 0.014, 0.15, 0.012).box(-side * 0.035, 0.17, 0.142, 0.012, 0.13, 0.012);
		to.paint(RED).box(0.0, 0.355, -0.035, 0.092, 0.024, 0.082);
		for (int i = 0; i < 5; i++) {
			hair((i - 2) * 0.04, 0.30, 0.10, (i - 2) * 0.2, 0.7, 0.9, 0.12, i + 100);
		}
		// The fang folds out like a pocket knife.
		to.move(0.0, 0.335, -0.045).turnX(-2.05 + 1.10 * open).of(BoxList.SHELL).paint(HORN).box(0.0, 0.06, 0.0, 0.052, 0.085, 0.052);
		to.move(0.0, 0.135, 0.0).turnX(-0.24).box(0.0, 0.055, 0.0, 0.040, 0.070, 0.040).move(0.0, 0.115, 0.0).turnX(-0.26).paint(HORN[0] * 0.6, HORN[1] * 0.6, HORN[2] * 0.7).box(0.0, 0.05, 0.0, 0.027, 0.062, 0.027);
		to.move(0.0, 0.10, 0.0).turnX(-0.24).box(0.0, 0.035, 0.0, 0.014, 0.045, 0.014);
		if (open > 0.05) {
			// A drop of venom.
			to.of(BoxList.GLARE).paint(0.62, 0.10, 0.85).glow(1.6 * open).box(0.0, 0.088, 0.0, 0.017, 0.022, 0.017).glow(0.0);
		}
		to.pop();
	}

	private void palp(Pose p, double side) {
		double play = 0.10 * Math.sin(p.time * 5.3 + side * 1.4) * p.alive;
		to.push().move(side * 0.30, 0.50, -0.10).turnZ(-side * Math.toRadians(24.0 - 10.0 * p.curl)).turnX(Math.toRadians(26.0 + 30.0 * p.threat - 50.0 * p.curl) + play);
		segment(0.30, 0.066, 0.070, FUR, 0.0, 300);
		to.turnX(Math.toRadians(-32.0 - 25.0 * p.curl));
		segment(0.17, 0.068, 0.070, RED, 0.0, -1);
		to.turnX(Math.toRadians(-24.0 - 30.0 * p.curl) + play);
		segment(0.26, 0.058, 0.060, FUR, 0.0, 310);
		to.turnX(Math.toRadians(-18.0 - 30.0 * p.curl) - play);
		segment(0.27, 0.052, 0.050, FUR, 0.4, 320);
		to.pop();
	}

	// ----- Legs -----

	/** One piece of a leg along y; afterwards the joint stands at its end. */
	private void segment(double long_, double wide, double high, double[] color, double pale, int hairs) {
		to.of(BoxList.FUR).paint(color, GREY, pale).box(0.0, long_ / 2.0, 0.0, wide, long_ / 2.0 + 0.012, high);
		if (hairs >= 0) {
			int n = (int) Math.round(long_ * 8.0);
			for (int i = 0; i < n; i++) {
				double y = long_ * (0.12 + 0.80 * (i + chance(hairs + i * 3.0)) / n);
				double a = chance(hairs + i * 3.0 + 1.0) * Math.PI * 1.5 - 0.25 * Math.PI;
				double x = Math.cos(a);
				double z = Math.sin(a);
				hair(x * wide * 0.95, y, z * high * 0.95, x, 0.75, z, chance(hairs + i * 3.0 + 2.0, 0.085, 0.16), hairs + i);
			}
		}
		to.move(0.0, long_, 0.0);
	}

	private void leg(Pose p, int i, double side) {
		int n = i * 2 + (side > 0.0 ? 0 : 1);
		double curl = Math.max(0.0, Math.min(1.0, p.curl + p.ahead[n]));
		double calm = Math.max(0.0, 1.0 - p.threat - curl - p.limp);
		double[] a = new double[6];
		double all = calm + p.threat + curl + p.limp;
		for (int k = 0; k < 6; k++) {
			a[k] = (HANG[i][k] * calm + THREAT[i][k] * p.threat + CURL[i][k] * curl + LIMP[i][k] * p.limp) / all;
			// No two of them end up alike.
			double last = DEAD[i][k] + chance(n * 6.0 + k + 900.0, -9.0, 9.0);
			a[k] += (last - a[k]) * p.dead;
		}
		// She is never quite still: every leg feels its way.
		double t = p.time;
		double own = n * 1.7;
		a[0] += (2.6 * Math.sin(t * 1.9 + own) + 1.4 * Math.sin(t * 4.3 + own * 2.1)) * p.alive;
		a[1] += (3.2 * Math.sin(t * 2.3 + own * 1.3) + 1.8 * Math.sin(t * 7.1 + own) * p.threat) * p.alive + p.drag * 0.8;
		a[2] += 3.4 * Math.sin(t * 2.3 + own * 1.3 - 0.8) * p.alive - p.drag * 0.25;
		a[4] += 4.0 * Math.sin(t * 3.1 + own * 0.7) * p.alive + p.drag * 0.5;
		// And every leg is a little different from the others.
		a[0] += chance(n + 5.0, -4.0, 4.0);
		a[1] += chance(n + 6.0, -4.0, 4.0);
		a[3] += chance(n + 7.0, -4.0, 4.0);
		double l = LONG[i];
		to.push().move(side * (0.40 - 0.03 * Math.abs(i - 1.5)), 0.33 - 0.235 * i, -0.075).turnZ(side * Math.toRadians(a[0] - 90.0));
		to.of(BoxList.FUR).paint(FUR, GREY, 0.15).box(0.0, 0.08, 0.0, 0.112, 0.13, 0.118);
		to.move(0.0, 0.17, 0.0).turnX(Math.toRadians(a[1]));
		int hairs = 400 + n * 60;
		// The thigh is thickest in its middle.
		to.of(BoxList.FUR).paint(FUR).box(0.0, 0.50 * l, 0.012, 0.106, 0.30 * l, 0.118);
		segment(1.0 * l, 0.088, 0.098, FUR, 0.0, hairs);
		to.of(BoxList.FUR).paint(GREY).box(0.0, -0.035, 0.0, 0.098, 0.030, 0.106);
		to.turnX(Math.toRadians(a[2] * 0.55));
		// The knee is red, as with many of her kind.
		to.of(BoxList.FUR).paint(RED).box(0.0, 0.19 * l, 0.055, 0.074, 0.145 * l, 0.066);
		segment(0.38 * l, 0.096, 0.100, new double[] {RED[0] * 0.5, RED[1] * 0.9, RED[2] * 0.9}, 0.0, -1);
		to.turnX(Math.toRadians(a[2] * 0.45 + a[3]));
		to.of(BoxList.FUR).paint(GREY).box(0.0, 0.035, 0.0, 0.092, 0.026, 0.096);
		segment(0.80 * l, 0.080, 0.086, FUR, 0.06, hairs + 15);
		to.of(BoxList.FUR).paint(GREY).box(0.0, -0.030, 0.0, 0.085, 0.024, 0.090);
		to.turnX(Math.toRadians(a[4]));
		segment(0.80 * l, 0.060, 0.064, FUR, 0.10, hairs + 30);
		to.of(BoxList.FUR).paint(RED).box(0.0, -0.024, 0.0, 0.064, 0.020, 0.068);
		to.turnX(Math.toRadians(a[5]));
		segment(0.40 * l, 0.050, 0.050, FUR, 0.20, hairs + 45);
		to.of(BoxList.SHELL).paint(HORN).bar(-0.022, 0.0, 0.0, -0.034, 0.075, -0.045, 0.012, 0.012).bar(0.022, 0.0, 0.0, 0.034, 0.075, -0.045, 0.012, 0.012).pop();
	}

	// ----- The back part -----

	private void back(Pose p) {
		double breath = 1.0 + 0.022 * Math.sin(p.time * 3.4) * p.alive;
		to.push().move(0.0, -0.62, 0.02).turnX(-Math.toRadians(p.bend)).turnZ(Math.toRadians(p.sway));
		to.of(BoxList.SHELL).paint(DEEP).box(0.0, -0.02, 0.0, 0.10, 0.14, 0.10);
		to.move(0.0, -0.93, 0.10).grow(breath, 1.0, breath).of(BoxList.FUR);
		int slices = 11;
		double long_ = 1.72;
		double[] w = new double[slices];
		double[] h = new double[slices];
		for (int i = 0; i < slices; i++) {
			double u = (i + 0.5) / slices * 2.0 - 1.0;
			// Thicker behind than in front.
			double v = u + 0.16 * (1.0 - u * u);
			double r = Math.pow(Math.max(0.0, 1.0 - v * v), 0.42);
			w[i] = 0.665 * r;
			h[i] = 0.610 * r;
			double y = u * long_ / 2.0;
			double half = long_ / slices / 2.0 + 0.004;
			double pale = i % 3 == 1 ? 0.10 : 0.0;
			to.paint(FUR, GREY, pale).box(0.0, y, 0.0, w[i] * 0.66, half, h[i]);
			to.paint(FUR, GREY, pale * 0.6).box(0.0, y, 0.0, w[i], half * 0.998, h[i] * 0.60);
			to.paint(FUR, GREY, pale * 0.8).box(0.0, y, 0.0, w[i] * 0.87, half * 0.996, h[i] * 0.85);
		}
		mark(p, w, h, long_);
		to.of(BoxList.FUR);
		for (int i = 0; i < 150; i++) {
			// Spread evenly over the whole back, leaving the mark free.
			double z = 1.0 - 1.55 * (i + 0.5) / 150.0;
			double a = i * 2.39996323;
			double u = Math.sin(a) * Math.sqrt(1.0 - z * z);
			double x = Math.cos(a) * Math.sqrt(1.0 - z * z);
			int slice = Math.max(0, Math.min(slices - 1, (int) ((u + 1.0) / 2.0 * slices)));
			if (z > 0.55 && Math.abs(x * w[slice]) < 0.33) {
				continue;
			}
			double round = Math.max(1.0E-3, Math.hypot(x, z));
			double px = x / round * w[slice] * 0.93;
			double pz = z / round * h[slice] * 0.93;
			hair(px, u * long_ / 2.0, pz, x / round, -0.95, z / round, chance(i + 900.0, 0.12, 0.24), i + 900);
		}
		// Where the thread comes from.
		to.of(BoxList.SHELL).paint(HORN);
		for (int side = -1; side <= 1; side += 2) {
			to.bar(side * 0.07, -0.80, -0.06, side * 0.045, -1.00, -0.02, 0.036, 0.036).bar(side * 0.035, -0.80, -0.14, side * 0.020, -0.95, -0.12, 0.026, 0.026);
		}
		to.at(0.0, -1.0, -0.02, thread);
		to.pop();
	}

	private void mark(Pose p, double[] w, double[] h, double long_) {
		double cell = 0.078;
		int rows = MARK.length;
		for (int r = 0; r < rows; r++) {
			double y = (rows / 2.0 - r - 0.5) * cell - 0.02;
			int slice = Math.max(0, Math.min(w.length - 1, (int) ((y / long_ + 0.5) * w.length)));
			for (int c = 0; c < 9; c++) {
				if (MARK[r].charAt(c) != '#') {
					continue;
				}
				double x = (c - 4) * cell;
				double z = Math.abs(x) < w[slice] * 0.66 ? h[slice] : Math.abs(x) < w[slice] * 0.87 ? h[slice] * 0.85 : h[slice] * 0.60;
				// It pulses from the front to the back.
				double pulse = p.mark * (0.72 + 0.28 * Math.sin(p.time * 3.4 - r * 0.35));
				to.of(BoxList.FLESH).paint(GLOWING[0] * 0.85, GLOWING[1], GLOWING[2]).glow(Math.max(0.0, 0.95 * pulse)).box(x, y, z + 0.004, cell / 2.0 - 0.004, cell / 2.0 - 0.004, 0.018);
			}
		}
		to.glow(0.0);
	}
}
