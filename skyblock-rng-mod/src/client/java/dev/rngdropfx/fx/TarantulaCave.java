package dev.rngdropfx.fx;

import java.util.function.IntFunction;

import static dev.rngdropfx.fx.BoxList.chance;

/**
 * The cave of the Tarantula film, built out of blocks: a dome of rock with a hole in its ceiling, a floor of old
 * flagstones, pillars, dripstones, webs, what is left of earlier visitors, and the catches the spider has hung up.
 * Nothing in it moves, so it is built once and stays on the graphics card.
 *
 * <p>x looks to the right, y away from the camera and z up; one unit is one block. The spider comes down over the
 * middle of the floor.
 */
final class TarantulaCave {
	/** Half the width of the cave, half its depth and its height. */
	private static final double WIDE = 11.4;
	private static final double DEEP = 12.6;
	private static final double HIGH = 13.4;
	/** The lamp far above, and the place on the floor it shines on through the hole. */
	static final double[] LAMP = {-5.4, 8.2, 25.0};
	static final double[] POOL = {0.35, -1.1, 0.0};
	/** The middle of the big web. */
	static final double[] HUB = {1.1, 8.3, 5.3};

	private static final double[] ROCK = {0.150, 0.138, 0.236};
	private static final double[] PALE = {0.245, 0.222, 0.330};
	private static final double[] FLOOR = {0.205, 0.196, 0.290};
	static final double[] SILK = {0.72, 0.69, 0.78};
	private static final double[] OLD_SILK = {0.42, 0.39, 0.50};
	private static final double[] BONE = {0.62, 0.56, 0.54};
	private static final double[] RUST = {0.36, 0.17, 0.13};

	private static BoxList set;

	private final BoxList to = new BoxList(5200);
	private int roll;

	private TarantulaCave() {
	}

	/** All boxes of the cave, made once; any thread may ask for it first. */
	static synchronized BoxList set() {
		if (set == null) {
			set = build();
		}
		return set;
	}

	static BoxList build() {
		TarantulaCave cave = new TarantulaCave();
		cave.rock();
		cave.floor();
		cave.dripstones();
		cave.webs();
		cave.catches();
		cave.remains();
		return cave.to;
	}

	private double dice() {
		return chance(1000.0 + roll++ * 0.377);
	}

	private double dice(double from, double to) {
		return from + (to - from) * dice();
	}

	// ----- Rock -----

	/** Soft noise in 0..1. */
	static double noise(double x, double y, double z, int seed) {
		int i = (int) Math.floor(x);
		int j = (int) Math.floor(y);
		int k = (int) Math.floor(z);
		double u = smooth(x - i);
		double v = smooth(y - j);
		double w = smooth(z - k);
		IntFunction<Double> row = n -> {
			int b = j + (n & 1);
			int c = k + (n >> 1);
			double p = lattice(i, b, c, seed);
			return p + (lattice(i + 1, b, c, seed) - p) * u;
		};
		double low = row.apply(0) + (row.apply(1) - row.apply(0)) * v;
		double high = row.apply(2) + (row.apply(3) - row.apply(2)) * v;
		return low + (high - low) * w;
	}

	private static double smooth(double x) {
		return x * x * (3.0 - 2.0 * x);
	}

	private static double lattice(int x, int y, int z, int seed) {
		int h = x * 374761393 + y * 668265263 + z * 1440662683 + seed * 1274126177;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
	}

	/** Where the light falls through the rock at this height: its middle. */
	static double[] beam(double z) {
		double u = (LAMP[2] - z) / LAMP[2];
		return new double[] {LAMP[0] + (POOL[0] - LAMP[0]) * u, LAMP[1] + (POOL[1] - LAMP[1]) * u};
	}

	/** Whether there is rock in this place. */
	private static boolean solid(double x, double y, double z) {
		if (z < -0.5) {
			return false;
		}
		double[] hole = beam(z);
		double away = Math.hypot(x - hole[0], (y - hole[1]) * 0.94);
		if (z > 8.0 && away < 2.05 + 0.55 * (noise(x * 0.9, y * 0.9, z * 0.7, 5) - 0.5)) {
			return false;
		}
		// The way in at the back, where it is darkest, and a smaller one on the right.
		double tunnel = Math.hypot((x + 5.2 + (y - 9.0) * 0.25) / 2.3, (z - 1.4) / 2.6);
		if (y > 6.0 && tunnel < 0.92 + 0.3 * (noise(x, y, z, 9) - 0.5)) {
			return false;
		}
		double[][] pillars = {{-7.6, 3.4, 1.05}, {8.4, 5.2, 1.25}, {-8.9, -4.8, 1.0}, {9.3, -3.4, 0.95}};
		for (double[] pillar : pillars) {
			double thick = pillar[2] + 1.3 * Math.pow(Math.abs(z / HIGH - 0.42) * 1.55, 2.0) + 0.5 * (noise(x * 0.8, y * 0.8, z * 0.5, 3) - 0.5);
			if (Math.hypot(x - pillar[0], y - pillar[1]) < thick) {
				return true;
			}
		}
		double dome = Math.pow(x / WIDE, 2.0) + Math.pow(y / DEEP, 2.0) + Math.pow(Math.max(0.0, z) / HIGH, 2.4);
		double rough = 0.62 * noise(x / 3.4, y / 3.4, z / 2.9, 1) + 0.38 * noise(x / 1.5, y / 1.5, z / 1.3, 2);
		return dome > 1.24 - 0.62 * rough;
	}

	private void rock() {
		for (int x = -14; x <= 14; x++) {
			for (int y = -15; y <= 15; y++) {
				for (int z = 0; z <= 16; z++) {
					if (!solid(x, y, z)) {
						continue;
					}
					boolean seen = !solid(x - 1, y, z) || !solid(x + 1, y, z) || !solid(x, y - 1, z) || !solid(x, y + 1, z) || !solid(x, y, z + 1) || z > 0 && !solid(x, y, z - 1);
					// Only what the inside of the cave can see.
					double inside = Math.pow(x / (WIDE + 2.6), 2.0) + Math.pow(y / (DEEP + 2.6), 2.0) + Math.pow(z / (HIGH + 3.4), 2.0);
					if (!seen || inside > 1.0) {
						continue;
					}
					double pale = noise(x * 0.45, y * 0.45, z * 0.8, 7);
					to.push().move(x + dice(-0.05, 0.05), y + dice(-0.05, 0.05), z + 0.5 + dice(-0.03, 0.03)).turnZ(dice(-0.05, 0.05)).turnX(dice(-0.03, 0.03));
					to.of(dice() < 0.36 ? BoxList.CRACKED : BoxList.ROCK).paint(ROCK, PALE, pale * 0.8 + 0.25 * dice());
					double size = 0.5 + dice(-0.012, 0.03);
					if (dice() < 0.14) {
						// Some blocks have broken into smaller ones.
						for (int k = 0; k < 8; k++) {
							if (dice() < 0.80) {
								double h = dice(0.19, 0.27);
								to.box(((k & 1) - 0.5) * 0.5, ((k >> 1 & 1) - 0.5) * 0.5, ((k >> 2) - 0.5) * 0.5, h, h, h);
							}
						}
					} else {
						to.box(0.0, 0.0, 0.0, size, size, size);
					}
					to.pop();
				}
			}
		}
	}

	// ----- The floor -----

	private void floor() {
		boolean[][] taken = new boolean[30][32];
		to.of(BoxList.ROCK).paint(0.060, 0.054, 0.092).box(0.0, 0.0, -0.80, 14.0, 15.0, 0.42);
		for (int i = 0; i < 30; i++) {
			for (int k = 0; k < 32; k++) {
				double x = i - 14.5;
				double y = k - 15.5;
				if (taken[i][k] || Math.hypot(x / (WIDE + 1.2), y / (DEEP + 1.2)) > 1.0) {
					continue;
				}
				int wide = i < 29 && !taken[i + 1][k] && dice() < 0.42 ? 2 : 1;
				int deep = k < 31 && dice() < (wide == 2 ? 0.45 : 0.30) ? 2 : 1;
				for (int a = 0; a < wide; a++) {
					for (int b = 0; b < deep; b++) {
						taken[i + a][k + b] = true;
					}
				}
				double middleX = x + (wide - 1) / 2.0;
				double middleY = y + (deep - 1) / 2.0;
				double out = Math.hypot(middleX / WIDE, middleY / DEEP);
				if (dice() < 0.055 && Math.hypot(middleX, middleY + 1.5) > 2.6) {
					rubble(middleX, middleY, wide * 0.45, deep * 0.45, 5 + (int) (dice() * 5.0));
					continue;
				}
				double top = Math.round((0.16 * (noise(middleX * 0.7, middleY * 0.7, 0.0, 4) - 0.5) + 0.05 * dice(-1.0, 1.0) + Math.max(0.0, out - 0.72) * 1.7 * dice()) * 16.0) / 16.0;
				to.push().move(middleX, middleY, top).turnX(dice(-0.022, 0.022)).turnY(dice(-0.022, 0.022)).turnZ(dice(-0.014, 0.014));
				to.of(dice() < 0.45 ? BoxList.WORN : BoxList.SLAB).paint(FLOOR, PALE, dice(0.0, 0.75));
				to.box(0.0, 0.0, -0.32, wide / 2.0 - 0.022, deep / 2.0 - 0.022, 0.32).pop();
			}
		}
		// Broken stone along the walls and beside the pillars.
		for (int n = 0; n < 26; n++) {
			double a = dice() * Math.PI * 2.0;
			double far = dice(0.62, 0.86);
			rubble(Math.cos(a) * WIDE * far, Math.sin(a) * DEEP * far, 0.7, 0.7, 3 + (int) (dice() * 4.0));
		}
	}

	private void rubble(double x, double y, double wide, double deep, int stones) {
		for (int n = 0; n < stones; n++) {
			double size = dice(0.06, 0.20);
			to.push().move(x + dice(-wide, wide), y + dice(-deep, deep), size * 0.6 - 0.04).turnZ(dice(0.0, 3.0)).turnX(dice(-0.5, 0.5)).turnY(dice(-0.5, 0.5));
			to.of(BoxList.ROCK).paint(ROCK, PALE, dice(0.3, 1.0)).box(0.0, 0.0, 0.0, size, size * dice(0.7, 1.1), size * dice(0.6, 1.0)).pop();
		}
	}

	// ----- Dripstone -----

	/** The height of the ceiling over a place, or 0 if there is a hole. */
	private static double ceiling(double x, double y) {
		for (int z = 4; z < 17; z++) {
			if (solid(Math.round(x), Math.round(y), z)) {
				return z;
			}
		}
		return 0.0;
	}

	private void dripstones() {
		for (int n = 0; n < 46; n++) {
			double a = dice() * Math.PI * 2.0;
			double far = Math.sqrt(dice(0.05, 0.75));
			double x = Math.cos(a) * WIDE * far;
			double y = Math.sin(a) * DEEP * far;
			double top = ceiling(x, y);
			double[] hole = beam(8.0);
			if (top < 5.0 || Math.hypot(x - hole[0], y - hole[1]) < 2.4) {
				continue;
			}
			double thick = dice(0.30, 0.62);
			dripstone(x, y, top + 0.3, thick, thick * dice(3.4, 6.2), -1.0);
		}
		double[][] standing = {{-6.3, 6.0, 0.62, 2.7}, {-5.6, 7.1, 0.40, 1.5}, {6.4, 7.6, 0.66, 3.3}, {7.2, 6.6, 0.42, 1.7}, {-9.0, 0.4, 0.55, 2.2}, {9.3, 1.2, 0.6, 2.6}, {8.5, 2.1, 0.36, 1.2},
				{-7.6, -7.6, 0.55, 2.3}, {7.4, -8.2, 0.6, 2.4}, {-3.6, 9.4, 0.42, 1.6}, {3.6, -10.6, 0.5, 1.9}};
		for (double[] s : standing) {
			dripstone(s[0], s[1], -0.1, s[2], s[3], 1.0);
		}
	}

	private void dripstone(double x, double y, double z, double thick, double long_, double way) {
		int parts = Math.max(3, (int) Math.round(long_ / 0.62));
		double turned = dice() * 1.5;
		for (int k = 0; k < parts; k++) {
			double u = (k + 0.5) / parts;
			double wide = thick * Math.pow(1.0 - u, 0.8) + 0.05;
			to.push().move(x + dice(-0.03, 0.03), y + dice(-0.03, 0.03), z + way * long_ * u).turnZ(turned + k * 0.14 + dice(-0.1, 0.1));
			to.of(k % 3 == 1 ? BoxList.CRACKED : BoxList.ROCK).paint(ROCK, PALE, 0.35 + 0.5 * u + dice(-0.1, 0.1));
			to.box(0.0, 0.0, 0.0, wide, wide * dice(0.85, 1.1), long_ / parts * 0.56).pop();
		}
	}

	// ----- Webs -----

	private void thread(double x0, double y0, double z0, double x1, double y1, double z1, double thick, double shine) {
		to.of(BoxList.SILK).glow(0.0).paint(SILK[0] * shine, SILK[1] * shine, SILK[2] * shine).bar(x0, y0, z0, x1, y1, z1, thick, thick);
	}

	/** A thread that hangs through a little. */
	private void slack(double[] a, double[] b, double deep, double thick, double shine, int parts) {
		double[] last = a;
		for (int k = 1; k <= parts; k++) {
			double u = (double) k / parts;
			double[] next = {a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u - deep * 4.0 * u * (1.0 - u)};
			thread(last[0], last[1], last[2], next[0], next[1], next[2], thick, shine);
			last = next;
		}
	}

	/** A web around a hub: spokes to where it is tied, and rings that hang through between them. */
	private void web(double[] hub, double[][] ends, int rings, double thick, double shine) {
		int n = ends.length;
		for (double[] end : ends) {
			thread(hub[0], hub[1], hub[2], end[0], end[1], end[2], thick * 1.35, shine);
		}
		for (int ring = 0; ring < rings; ring++) {
			for (int i = 0; i < n; i++) {
				if (ring > 2 && dice() < 0.09) {
					// Torn long ago.
					continue;
				}
				double u = 0.10 + 0.86 * Math.pow((ring + (double) i / n) / rings, 1.12);
				double v = 0.10 + 0.86 * Math.pow((ring + (i + 1.0) / n) / rings, 1.12);
				double[] p = ends[i];
				double[] q = ends[(i + 1) % n];
				double[] a = {hub[0] + (p[0] - hub[0]) * u, hub[1] + (p[1] - hub[1]) * u, hub[2] + (p[2] - hub[2]) * u};
				double[] b = {hub[0] + (q[0] - hub[0]) * v, hub[1] + (q[1] - hub[1]) * v, hub[2] + (q[2] - hub[2]) * v};
				double[] m = {(a[0] + b[0]) / 2.0 * 0.96 + hub[0] * 0.04, (a[1] + b[1]) / 2.0 * 0.96 + hub[1] * 0.04, (a[2] + b[2]) / 2.0 * 0.96 + hub[2] * 0.04 - 0.05 * u};
				thread(a[0], a[1], a[2], m[0], m[1], m[2], thick, shine * 0.9);
				thread(m[0], m[1], m[2], b[0], b[1], b[2], thick, shine * 0.9);
				if (dice() < 0.16) {
					// A drop of water.
					to.of(BoxList.STEEL).paint(1.5, 1.6, 2.0).box(m[0], m[1], m[2] - 0.03, 0.028, 0.028, 0.035);
				}
			}
		}
	}

	private void webs() {
		int spokes = 18;
		double[][] ends = new double[spokes][];
		for (int i = 0; i < spokes; i++) {
			double a = Math.PI * 2.0 * (i + 0.35 * dice(-1.0, 1.0)) / spokes;
			double far = dice(0.92, 1.12);
			ends[i] = new double[] {HUB[0] + Math.cos(a) * 6.6 * far, HUB[1] + 1.4 * Math.abs(Math.cos(a)) + 0.5 * Math.sin(a), HUB[2] + Math.sin(a) * (Math.sin(a) > 0.0 ? 5.4 : 4.9) * far};
		}
		web(HUB, ends, 13, 0.016, 1.0);
		// Smaller ones in the corners.
		double[][] left = {{-10.0, 2.6, 6.8}, {-9.6, 5.6, 6.6}, {-6.2, 7.4, 7.6}, {-4.6, 6.6, 9.4}, {-6.0, 3.6, 9.8}, {-8.6, 2.0, 9.2}};
		web(new double[] {-7.4, 4.4, 8.2}, left, 7, 0.013, 0.8);
		double[][] right = {{10.2, -2.0, 5.2}, {9.6, 1.6, 4.6}, {8.0, 4.4, 5.6}, {7.0, 3.6, 8.0}, {8.4, 0.4, 9.0}, {9.8, -2.2, 8.0}};
		web(new double[] {8.7, 1.1, 6.6}, right, 7, 0.013, 0.8);
		// Threads across the back of the cave, high above everyone who walks there.
		for (int n = 0; n < 17; n++) {
			double a = dice(0.02, 0.98) * Math.PI;
			double b = a + dice(0.35, 0.9) * (a < 1.5 ? 1.0 : -1.0);
			double[] p = {Math.cos(a) * 9.6, 2.0 + Math.sin(a) * 8.0, dice(4.6, 10.0)};
			double[] q = {Math.cos(b) * 9.6, 2.0 + Math.sin(b) * 8.0, dice(4.6, 10.0)};
			slack(p, q, dice(0.1, 0.8), 0.013, 0.62, 6);
		}
		// Sheets of old web on the floor along the walls.
		for (int n = 0; n < 34; n++) {
			double a = dice(-0.22, 1.22) * Math.PI;
			double[] p = {Math.cos(a) * 9.4, Math.sin(a) * 10.4, dice(0.6, 3.4)};
			double b = a + dice(-0.25, 0.25);
			double[] q = {Math.cos(b) * dice(6.6, 8.2), Math.sin(b) * dice(7.4, 9.2), 0.02};
			slack(p, q, dice(-0.1, 0.3), 0.011, 0.5, 3);
		}
	}

	// ----- What hangs and lies around -----

	/** A bundle of old silk with something in it. */
	private void bundle(double x, double y, double z, double size, double turned) {
		int rings = 9;
		to.push().move(x, y, z).turnZ(turned).turnX(dice(-0.12, 0.12)).turnY(dice(-0.12, 0.12)).grow(size);
		to.of(BoxList.FLESH).paint(0.05, 0.035, 0.055).box(0.0, 0.0, 0.0, 0.42, 0.42, 0.95);
		for (int i = 0; i < rings; i++) {
			double v = (i + 0.5) / rings * Math.PI;
			double wide = Math.pow(Math.sin(v), 0.8) * 0.60;
			double high = Math.cos(v) * 1.2;
			int parts = Math.max(5, (int) Math.round(11 * Math.sin(v)));
			double lean = dice(-0.28, 0.28);
			for (int k = 0; k < parts; k++) {
				double a = Math.PI * 2.0 * (k + 0.5 * (i & 1)) / parts;
				to.push().turnZ(a).move(wide, 0.0, high + lean * Math.sin(a + i) * wide).turnY(-Math.cos(v) * 0.7).turnX(lean);
				to.of(dice() < 0.4 ? BoxList.WOVEN : BoxList.SILK).paint(OLD_SILK, SILK, dice(0.0, 0.55));
				// The threads run around it.
				to.turnX(Math.PI / 2.0).box(0.0, 0.0, 0.0, 0.05, 1.35 / rings * dice(0.55, 0.75), wide * Math.PI / parts * 1.12).pop();
			}
		}
		to.pop();
		double up = ceiling(x, y);
		thread(x, y, z + size * 1.15, x + 0.05, y, up < 1.0 ? 14.0 : up + 0.5, 0.030, 0.75);
		thread(x + 0.1 * size, y, z + size * 1.05, x - 0.3, y + 0.2, up < 1.0 ? 14.0 : up + 0.5, 0.013, 0.6);
	}

	private void catches() {
		double[][] places = {{-5.0, 5.2, 6.2, 0.78, 0.4}, {5.7, 5.4, 5.7, 0.98, 1.2}, {-3.0, 8.4, 7.9, 0.70, 2.0}, {7.4, 2.4, 7.4, 0.66, 0.2}, {3.6, 8.8, 8.8, 0.62, 2.9}, {-7.8, -0.6, 5.6, 0.72, 1.7},
				{-6.4, 7.6, 5.0, 0.56, 0.9}, {6.6, -4.6, 6.4, 0.80, 2.4}, {-6.0, -6.2, 6.8, 0.74, 0.6}};
		for (double[] p : places) {
			bundle(p[0], p[1], p[2], p[3], p[4]);
		}
	}

	/** The skull of someone who came before, eight pixels wide like every head. */
	private void skull(double x, double y, double z, double turned, double tilt) {
		double p = 0.036;
		to.push().move(x, y, z).turnZ(turned).turnX(tilt).of(BoxList.BONE).paint(BONE);
		to.box(0.0, 0.0, 5.2 * p, 4.0 * p, 4.0 * p, 2.9 * p).box(0.0, 0.7 * p, 1.4 * p, 3.4 * p, 3.2 * p, 1.2 * p);
		to.box(0.0, -3.3 * p, 1.9 * p, 1.0 * p, 0.8 * p, 1.0 * p).box(0.0, -2.6 * p, -0.5 * p, 2.6 * p, 1.2 * p, 0.7 * p);
		to.of(BoxList.FLESH).paint(0.022, 0.014, 0.024);
		to.box(-1.9 * p, -3.95 * p, 3.6 * p, 1.05 * p, 0.12 * p, 0.95 * p).box(1.9 * p, -3.95 * p, 3.6 * p, 1.05 * p, 0.12 * p, 0.95 * p);
		to.box(0.0, -4.12 * p, 2.3 * p, 0.45 * p, 0.1 * p, 0.5 * p).pop();
	}

	private void bone(double x, double y, double turned, double long_) {
		double p = 0.036;
		to.push().move(x, y, 0.07).turnZ(turned).turnX(dice(-0.06, 0.06)).of(BoxList.BONE).paint(BONE, PALE, dice(0.0, 0.5));
		to.box(0.0, 0.0, 0.0, 0.9 * p, long_, 0.9 * p);
		for (int end = -1; end <= 1; end += 2) {
			to.box(-0.9 * p, end * long_, 0.0, 0.95 * p, 1.1 * p, 1.1 * p).box(0.9 * p, end * long_, 0.0, 0.95 * p, 1.1 * p, 1.1 * p);
		}
		to.pop();
	}

	private void remains() {
		skull(-3.55, 1.6, 0.03, 0.55, 0.0);
		skull(4.4, 3.4, 0.05, -0.8, 0.25);
		skull(2.7, -6.4, 0.02, 2.5, -0.1);
		bone(-3.0, 2.1, 0.6, 0.26);
		bone(-3.9, 2.3, 2.2, 0.22);
		bone(-2.7, 1.3, 1.5, 0.18);
		bone(4.0, 2.6, 0.3, 0.27);
		bone(4.9, 2.9, 1.9, 0.20);
		bone(3.3, -6.0, 1.1, 0.24);
		// Ribs of something bigger.
		for (int k = 0; k < 5; k++) {
			to.push().move(-5.4 + 0.10 * k, 3.4 + 0.34 * k, 0.0).turnZ(0.3).of(BoxList.BONE).paint(BONE, PALE, 0.35);
			double high = 0.62 - 0.05 * Math.abs(k - 2);
			to.bar(-0.42, 0.0, -0.05, -0.50, 0.0, high * 0.7, 0.035, 0.045).bar(-0.50, 0.0, high * 0.7, -0.26, 0.0, high * 1.25, 0.033, 0.042).bar(0.42, 0.0, -0.05, 0.50, 0.0, high * 0.7, 0.035, 0.045)
					.bar(0.50, 0.0, high * 0.7, 0.28, 0.0, high * 1.25, 0.033, 0.042).pop();
		}
		// A sword that did not help: it still stands in the floor.
		to.push().move(3.05, 1.35, 0.0).turnY(0.24).turnX(-0.16).of(BoxList.STEEL).paint(RUST[0] * 1.2, RUST[1] * 1.5, RUST[2] * 1.7).box(0.0, 0.0, 0.42, 0.055, 0.016, 0.50);
		to.paint(RUST).box(0.0, 0.0, 0.95, 0.21, 0.035, 0.035).of(BoxList.LEATHER).paint(0.10, 0.06, 0.06).box(0.0, 0.0, 1.10, 0.030, 0.030, 0.13).of(BoxList.STEEL).paint(RUST)
				.box(0.0, 0.0, 1.26, 0.048, 0.040, 0.040).pop();
		thread(3.05, 1.35, 0.9, 3.9, 1.9, 0.05, 0.010, 0.6);
		thread(3.12, 1.35, 0.8, 2.5, 0.7, 0.05, 0.010, 0.6);
		thread(3.0, 1.35, 1.15, 3.6, 0.6, 0.05, 0.010, 0.6);
	}
}
