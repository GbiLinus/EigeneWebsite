package dev.rngdropfx.fx;

/**
 * The phoenix out of 416 boxes, in the shapes and colours it has had since version 4.3. This is {@code
 * film/phoenix/model.py} in its grade B, so that a pose looks the same in the game as in the drafts.
 *
 * <p>x looks forward (the beak), y to its left, z up. One unit is about half its wingspan. Every box is a row of
 * {@link #ROW} numbers: its middle, three half axes, the heat at both ends of its first axis (0 cream to 1 dark red),
 * what it is, a random number of its own, and its place in the order in which the phoenix is built (0 heart to 1 tips).
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested. One object builds one pose after the other into
 * the same array.
 */
final class PhoenixModel {
	static final int BOXES = 416;
	/** Numbers for each box. */
	static final int ROW = 17;
	static final int HEAT = 12;
	static final int KIND = 14;
	static final int SEED = 15;
	static final int ORDER = 16;
	/** What a box can be. */
	static final int FIRE = 0;
	static final int EYE = 1;
	static final int GLINT = 2;
	static final int BEAK = 3;
	/** The size of the pixels on its faces. */
	static final float PIXEL = 0.018F;

	private static final int FLIGHT = 10;
	private static final int COVER = 8;
	private static final int SMALL = 7;
	private static final int ARM = 8;
	private static final int STREAMER = 15;
	private static final int PLATES = 8;
	private static final double THICK = 1.15;

	private static final double[] BODY_X = {-0.42, -0.31, -0.20, -0.08, 0.04, 0.15, 0.25, 0.33, 0.39};
	private static final double[] BODY_Z = {-0.035, -0.028, -0.018, -0.004, 0.010, 0.030, 0.062, 0.105, 0.140};
	private static final double[] BODY_WIDE = {0.080, 0.150, 0.218, 0.272, 0.306, 0.304, 0.256, 0.188, 0.152};
	private static final double[] BODY_HIGH = {0.064, 0.116, 0.172, 0.220, 0.246, 0.240, 0.208, 0.166, 0.142};

	private static final double[] ARM_LENGTHS = {0.27, 0.37, 0.31};
	private static final double ARM_LENGTH = 0.27 + 0.37 + 0.31;
	private static final double[] ARM_ENDS = {0.0, 0.27 / ARM_LENGTH, 0.64 / ARM_LENGTH, 1.0};
	/** How the length of a feather is shared out among its steps, and how wide each step is, for one to four steps. */
	private static final double[][] SHARES = {{1.0}, {0.62, 0.38}, {0.46, 0.32, 0.22}, {0.36, 0.28, 0.21, 0.15}};
	private static final double[][] WIDTHS = {{1.0}, {1.0, 0.62}, {1.0, 0.76, 0.46}, {1.0, 0.84, 0.62, 0.36}};
	private static final double[] TAIL_RISE = {0.13, -0.10, 0.02, 0.10, -0.15};

	private static final float[] SEEDS = new float[BOXES];

	static {
		for (int i = 0; i < BOXES; i++) {
			double x = Math.sin((i + 1) * 127.1 + 11.7) * 43758.5453;
			SEEDS[i] = (float) (x - Math.floor(x));
		}
	}

	/** How it holds itself. */
	static final class Pose {
		/** Where in the beat its wings are (radians) and how far they swing. */
		double flap;
		double beat = 1.0;
		/** Where the middle of the swing is (degrees). */
		double lift = 6.0;
		/** 0: the wings straight out, 1: swept back like an arrow. */
		double sweep = 0.55;
		/** 0: the tail flies straight behind, 1: it hangs; and how far its streamers are spread. */
		double trail;
		double fan;
		/** How far the beak is open, 0 to 1. */
		double mouth;
		/** Where the head looks (radians). */
		double yaw;
		double pitch;
		double time;
	}

	final float[] rows = new float[BOXES * ROW];
	private int count;
	private double bob;

	// Room to work in, so that a pose makes no garbage.
	private final double[][] points = new double[4][3];
	private final double[][] boneD = new double[3][3];
	private final double[][] boneC = new double[3][3];
	private final double[] place = new double[3];
	private final double[] d = new double[3];
	private final double[] c = new double[3];
	private final double[] n = new double[3];
	private final double[] e = new double[3];
	private final double[] f = new double[3];
	private final double[] m = new double[3];
	private final double[] ff = new double[3];
	private final double[] mm = new double[3];
	private final double[] pos = new double[3];
	private final double[] turned = new double[3];
	private final double[] hx = new double[3];
	private final double[] hy = new double[3];
	private final double[] hz = new double[3];
	private final double[] ax = new double[3];
	private final double[] az = new double[3];

	/** Builds a pose into {@link #rows}. */
	void build(Pose p) {
		count = 0;
		bob = -0.035 * Math.sin(p.flap - 0.5) * p.beat;
		body();
		head(p);
		crest(p);
		wing(p, 1);
		wing(p, -1);
		tailRoot(p);
		tail(p);
	}

	int boxes() {
		return count;
	}

	private void add(double x, double y, double z, double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz,
			double heat0, double heat1, int kind, double order) {
		int at = count * ROW;
		rows[at] = (float) x;
		rows[at + 1] = (float) y;
		rows[at + 2] = (float) z;
		rows[at + 3] = (float) ax;
		rows[at + 4] = (float) ay;
		rows[at + 5] = (float) az;
		rows[at + 6] = (float) bx;
		rows[at + 7] = (float) by;
		rows[at + 8] = (float) bz;
		rows[at + 9] = (float) cx;
		rows[at + 10] = (float) cy;
		rows[at + 11] = (float) cz;
		rows[at + HEAT] = (float) heat0;
		rows[at + HEAT + 1] = (float) heat1;
		rows[at + KIND] = kind;
		rows[at + SEED] = SEEDS[count];
		rows[at + ORDER] = (float) order;
		count++;
	}

	/** A box at a place, with three axes and how long half of each is. */
	private void add(double[] at, double[] a, double la, double[] b, double lb, double[] c, double lc, double heat0, double heat1, int kind, double order) {
		add(at[0], at[1], at[2], a[0] * la, a[1] * la, a[2] * la, b[0] * lb, b[1] * lb, b[2] * lb, c[0] * lc, c[1] * lc, c[2] * lc, heat0, heat1, kind, order);
	}

	// ----- Body: slabs like the plates of armour; cream along the back, orange at the sides, red below -----

	private void body() {
		double from = BODY_X[0];
		double step = (BODY_X[BODY_X.length - 1] - from) / PLATES;
		for (int i = 0; i < PLATES; i++) {
			double x0 = from + step * i;
			double x1 = x0 + step;
			double x = (x0 + x1) / 2.0;
			double z = interp(x, BODY_X, BODY_Z) + bob;
			double w = interp(x, BODY_X, BODY_WIDE);
			double t = interp(x, BODY_X, BODY_HIGH);
			double slope = (interp(x1, BODY_X, BODY_Z) - interp(x0, BODY_X, BODY_Z)) / (x1 - x0);
			double long_ = Math.hypot(1.0, slope);
			// Along the back, and up from it.
			double lx = 1.0 / long_;
			double lz = slope / long_;
			double half = (x1 - x0) / 2.0 * long_;
			double u = i / (PLATES - 1.0);
			double order = 0.02 + 0.16 * Math.abs(u - 0.55);
			// Flanks: the lower half orange, the upper one gold; every plate a little bigger than the one before it.
			double flank = 0.56 - 0.12 * u;
			plate(x, z, -t * 0.16, lx, lz, half * 1.05, w / 2.0, t * 0.34, flank + 0.10, flank, order);
			plate(x - 0.06 * half, z, t * 0.17, lx, lz, half * 1.12, w * 0.47, t * 0.22, 0.30 - 0.14 * u, 0.20 - 0.14 * u, order);
			// The back: cream, narrower, standing out; and the belly.
			plate(x - 0.12 * half, z, t * 0.43, lx, lz, half * 1.20, w * 0.33, t * 0.14, 0.10 * (1.0 - u), 0.02, order + 0.02);
			plate(x, z, -t * 0.45, lx, lz, half * 1.10, w * 0.33, t * 0.11, 0.86 - 0.20 * u, 0.76 - 0.20 * u, order + 0.01);
		}
		// Feathers on its breast.
		double back = Math.hypot(1.0, 0.10);
		for (int row = 0; row < 3; row++) {
			int many = 3 + row % 2;
			for (int i = 0; i < many; i++) {
				double v = (i - (many - 1) / 2.0) / many;
				double x = 0.330 - 0.105 * row;
				double z = interp(x, BODY_X, BODY_Z) + bob;
				double w = interp(x, BODY_X, BODY_WIDE);
				double t = interp(x, BODY_X, BODY_HIGH);
				add(x - 0.045, v * w * 1.05, z - t * 0.50 - 0.004 * row, -0.066 / back, 0.0, -0.0066 / back, 0.0, w * 0.155, 0.0, -0.0012 / back, 0.0, 0.012 / back,
						0.20 + 0.10 * row, 0.52 + 0.08 * row, FIRE, 0.10 + 0.02 * row);
			}
		}
	}

	private void plate(double x, double z, double high, double lx, double lz, double along, double wide, double thick, double heat0, double heat1, double order) {
		add(x - lz * high, 0.0, z + lx * high, lx * along, 0.0, lz * along, 0.0, wide, 0.0, -lz * thick, 0.0, lx * thick, heat0, heat1, FIRE, order);
	}

	// ----- Head -----

	/** A place on the head, in the head's own directions, seen from the neck. */
	private double[] onHead(double x, double y, double z) {
		pos[0] = 0.375 + hx[0] * x + hy[0] * y + hz[0] * z;
		pos[1] = hx[1] * x + hy[1] * y + hz[1] * z;
		pos[2] = 0.135 + bob + hx[2] * x + hy[2] * y + hz[2] * z;
		return pos;
	}

	private void head(Pose p) {
		double cy = Math.cos(p.yaw);
		double sy = Math.sin(p.yaw);
		double cp = Math.cos(p.pitch);
		double sp = Math.sin(p.pitch);
		set(hx, cy * cp, sy * cp, sp);
		set(hy, -sy, cy, 0.0);
		set(hz, -cy * sp, -sy * sp, cp);
		double s = 0.098;
		double mx = 0.062;
		double mz = 0.052;
		add(onHead(mx, 0.0, mz), hx, s, hy, s * 0.90, hz, s * 0.92, 0.58, 0.50, FIRE, 0.20);
		// The cream face inside its orange frame, at both sides, in front and on top.
		add(onHead(mx + s * 0.10, 0.0, mz + s * 0.02), hx, s * 0.72, hy, s * 0.99, hz, s * 0.66, 0.12, 0.02, FIRE, 0.22);
		add(onHead(mx + s * 0.60, 0.0, mz - s * 0.02), hx, s * 0.45, hy, s * 0.74, hz, s * 0.62, 0.10, 0.03, FIRE, 0.22);
		add(onHead(mx - s * 0.05, 0.0, mz + s * 0.86), hx, s * 0.80, hy, s * 0.52, hz, s * 0.14, 0.20, 0.06, FIRE, 0.22);
		for (int side = 1; side >= -1; side -= 2) {
			double ex = mx + s * 0.66;
			double ez = mz + s * 0.20;
			add(onHead(ex, side * s * 0.76, ez), hx, s * 0.365, hy, s * 0.275, hz, s * 0.33, 0.0, 0.0, EYE, 0.27);
			add(onHead(ex + s * 0.14, side * s * 1.045, ez + s * 0.13), hx, s * 0.115, hy, s * 0.035, hz, s * 0.115, 0.0, 0.0, GLINT, 0.28);
			add(onHead(ex + s * 0.375, side * s * 0.84, ez + s * 0.13), hx, s * 0.035, hy, s * 0.10, hz, s * 0.115, 0.0, 0.0, GLINT, 0.28);
			// The brow gives it its look: it falls towards the beak.
			turn(ax, hy, 0.34, hx);
			turn(az, hy, 0.34, hz);
			add(onHead(ex - s * 0.10, side * s * 0.80, ez + s * 0.47), ax, s * 0.56, hy, s * 0.30, az, s * 0.10, 0.52, 0.66, FIRE, 0.25);
		}
		// Beak: the upper part with a hook, the lower jaw that opens.
		double b = mx + s;
		add(onHead(b + 0.030, 0.0, mz - 0.010), hx, 0.034, hy, 0.031, hz, 0.025, 0.10, 0.30, BEAK, 0.26);
		add(onHead(b + 0.086, 0.0, mz - 0.014), hx, 0.026, hy, 0.020, hz, 0.017, 0.30, 0.50, BEAK, 0.27);
		add(onHead(b + 0.112, 0.0, mz - 0.033), hx, 0.012, hy, 0.012, hz, 0.012, 0.60, 0.75, BEAK, 0.28);
		double open = 0.10 + 0.55 * p.mouth;
		turn(ax, hy, open, hx);
		turn(az, hy, open, hz);
		onHead(b + 0.004, 0.0, mz - 0.042);
		along(pos, ax, 0.036);
		add(pos, ax, 0.036, hy, 0.022, az, 0.009, 0.45, 0.62, BEAK, 0.26);
	}

	/** Three flames over the head. */
	private void crest(Pose p) {
		double s = 0.098;
		int parts = 4;
		for (int i = 0; i < 3; i++) {
			double a = Math.toRadians(134.0 - i * 20.0);
			double long_ = (i == 1 ? 0.27 : i == 0 ? 0.19 : 0.20) * (0.9 + 0.1 * Math.sin(p.time * 17.0 + i * 2.1));
			onHead(0.062 - s * 0.74 + i * s * 0.42, 0.0, 0.052 + s * 0.90);
			for (int j = 0; j < parts; j++) {
				double u = (j + 0.5) / parts;
				double b = a + 0.30 * u * u + 0.08 * Math.sin(p.time * 9.0 - 2.5 * u + i);
				mix(d, hx, Math.cos(b), hz, Math.sin(b));
				cross(e, hy, d);
				double l = long_ / parts;
				double w = 0.027 * (1.0 - 0.70 * u);
				along(pos, d, l / 2.0);
				double beside = (i - 1) * 0.016;
				add(pos[0] + hy[0] * beside, pos[1] + hy[1] * beside, pos[2] + hy[2] * beside, d[0] * l * 0.54, d[1] * l * 0.54, d[2] * l * 0.54, hy[0] * w * 0.8,
						hy[1] * w * 0.8, hy[2] * w * 0.8, e[0] * w, e[1] * w, e[2] * w, 0.05 + 0.85 * (u - 0.5 / parts), 0.05 + 0.85 * (u + 0.5 / parts), FIRE, 0.28 + 0.06 * u);
				along(pos, d, l / 2.0);
			}
		}
	}

	// ----- Wings -----

	/**
	 * An arm of three parts at the front edge; rows of feathers behind it. Each feather gets narrower and redder in steps
	 * and ends in a glowing cube.
	 */
	private void wing(Pose p, int side) {
		double swing = 36.0 * Math.sin(p.flap) * p.beat;
		double late = Math.sin(p.flap - 0.75) * p.beat;
		double later = Math.sin(p.flap - 1.35) * p.beat;
		double[] a = {p.lift + swing, p.lift * 1.05 + swing + 6.0 + 20.0 * late, p.lift * 1.1 + swing + 12.0 + 20.0 * late + 27.0 * later};
		double[] b = {10.0 - 46.0 * p.sweep, 20.0 - 44.0 * p.sweep, -8.0 - 52.0 * p.sweep};
		double twist = Math.toRadians(-10.0 * Math.cos(p.flap) * p.beat - 5.0);
		set(points[0], 0.105, side * 0.096, 0.086 + bob);
		for (int i = 0; i < 3; i++) {
			double up = Math.toRadians(a[i]);
			double back = Math.toRadians(b[i]);
			double[] bone = boneD[i];
			set(bone, Math.sin(back), side * Math.cos(back) * Math.cos(up), Math.cos(back) * Math.sin(up));
			set(c, -1.0 + bone[0] * bone[0], bone[0] * bone[1], bone[0] * bone[2]);
			unit(c);
			turn(boneC[i], bone, side * twist * (0.5 + 0.5 * i), c);
			for (int k = 0; k < 3; k++) {
				points[i + 1][k] = points[i][k] + bone[k] * ARM_LENGTHS[i];
			}
		}
		feathers(p, side, FLIGHT, 0.05, 0.995, 6.0, 78.0, new double[] {0.33, 0.40, 0.47, 0.57, 0.68}, 0.112, 0.024 * THICK, 0.0, 0.20, 0.98, 4, true, 0.34);
		feathers(p, side, COVER, 0.04, 0.985, 6.0, 70.0, new double[] {0.20, 0.24, 0.28, 0.32}, 0.118, 0.026 * THICK, 0.026, 0.06, 0.52, 2, false, 0.32);
		feathers(p, side, SMALL, 0.02, 0.97, 8.0, 58.0, new double[] {0.115, 0.13, 0.13}, 0.118, 0.026 * THICK, 0.050, 0.00, 0.22, 1, false, 0.30);
		// The same from below, redder: there the light of the body falls on them.
		feathers(p, side, COVER, 0.04, 0.985, 6.0, 70.0, new double[] {0.18, 0.22, 0.25, 0.28}, 0.118, 0.022 * THICK, -0.024, 0.10, 0.58, 2, false, 0.32);
		feathers(p, side, SMALL, 0.02, 0.97, 8.0, 58.0, new double[] {0.10, 0.12, 0.12}, 0.118, 0.022 * THICK, -0.046, 0.02, 0.28, 1, false, 0.30);
		// The arm itself, and its front edge, orange as an outline.
		for (int i = 0; i < ARM; i++) {
			double q0 = (double) i / ARM;
			double q1 = (i + 1.0) / ARM;
			double q = (q0 + q1) / 2.0;
			at(q, side);
			double l = ARM_LENGTH / ARM;
			double w = 0.046 * (1.0 - 0.52 * q);
			mix(pos, place, n, 0.022, c, -0.010);
			add(pos, d, l * 0.54, c, w, n, w * 0.86, 0.10 * q0, 0.10 * q1 + 0.02, FIRE, 0.28 + 0.45 * q0);
			mix(pos, place, n, 0.012, c, -(w + 0.012));
			add(pos, d, l * 0.52, c, 0.012, n, w * 0.55, 0.50, 0.56, FIRE, 0.29 + 0.45 * q0);
		}
	}

	/** Finds a place on the arm (0 shoulder to 1 hand) and the directions there, bent softly at the joints. */
	private void at(double q, int side) {
		int i = q >= ARM_ENDS[2] ? 2 : q >= ARM_ENDS[1] ? 1 : 0;
		double u = (q - ARM_ENDS[i]) / (ARM_ENDS[i + 1] - ARM_ENDS[i]);
		for (int k = 0; k < 3; k++) {
			place[k] = points[i][k] + (points[i + 1][k] - points[i][k]) * u;
		}
		int j = i;
		double w = 0.0;
		if (u < 0.45 && i > 0) {
			j = i - 1;
			w = 0.5 * (1.0 - u / 0.45);
		} else if (u > 0.55 && i < 2) {
			j = i + 1;
			w = 0.5 * (u - 0.55) / 0.45;
		}
		mix(d, boneD[i], 1.0 - w, boneD[j], w);
		unit(d);
		mix(c, boneC[i], 1.0 - w, boneC[j], w);
		along(c, d, -dot(c, d));
		unit(c);
		cross(n, d, c);
		scale(n, side);
	}

	private void feathers(Pose p, int side, int many, double q0, double q1, double turn0, double turn1, double[] long_, double wide, double thick, double lift,
			double heat0, double heat1, int steps, boolean ember, double first) {
		// The feathers lag behind the arm: their tips bend against the stroke.
		double lag = 0.30 * Math.cos(p.flap - 0.9) * p.beat;
		double[] shares = SHARES[steps - 1];
		double[] widths = WIDTHS[steps - 1];
		for (int i = 0; i < many; i++) {
			double u = i / (many - 1.0);
			at(q0 + (q1 - q0) * u, side);
			double turn = Math.toRadians(turn0 + (turn1 - turn0) * Math.pow(u, 1.35)) - Math.toRadians(26.0 * p.sweep) * u * 0.6;
			turn += 0.035 * Math.sin(p.time * 11.0 + i * 1.9 + side);
			mix(f, c, Math.cos(turn), d, Math.sin(turn));
			mix(turned, d, Math.cos(turn), c, -Math.sin(turn));
			// Each lies like a roof tile on the next.
			turn(e, f, side * -0.13, turned);
			turn(m, f, side * -0.13, n);
			double l = share(u, long_) * (0.95 + 0.05 * Math.sin(p.time * 13.0 + i * 2.3));
			double w = wide * (1.06 - 0.24 * u);
			mix(pos, place, n, lift, f, -0.012);
			double done = 0.0;
			for (int j = 0; j < steps; j++) {
				double bend = lag * (0.25 + 0.75 * u) * Math.pow(done + shares[j] / 2.0, 1.4);
				mix(ff, f, Math.cos(bend), n, Math.sin(bend));
				mix(mm, m, Math.cos(bend), f, -Math.sin(bend));
				double part = l * shares[j];
				double h0 = heat0 + (heat1 - heat0) * Math.pow(done, 0.9);
				done += shares[j];
				double h1 = heat0 + (heat1 - heat0) * Math.pow(done, 0.9);
				along(pos, ff, part / 2.0);
				add(pos, ff, part * 0.515, e, w / 2.0 * widths[j], mm, thick / 2.0 * (1.0 - 0.12 * j), h0, h1, FIRE, first + (0.92 - first) * (0.55 * u + 0.40 * done));
				along(pos, ff, part / 2.0);
			}
			if (ember) {
				double r = 0.0145;
				along(pos, ff, 0.030);
				turn(ax, ff, 0.6 + i, e);
				turn(az, ff, 0.6 + i, mm);
				add(pos, ff, r, ax, r, az, r, 0.42, 0.42, FIRE, first + (0.96 - first) * (0.60 * u + 0.40));
			}
		}
	}

	// ----- Tail -----

	/** Short flat feathers cover the root of the tail. */
	private void tailRoot(Pose p) {
		int many = 7;
		double[] shares = {0.5, 0.3, 0.2};
		double[] widths = {1.0, 0.72, 0.42};
		double[] heats = {0.0, 0.5, 0.8};
		for (int i = 0; i < many; i++) {
			double v = (i - 3.0) / 3.0;
			for (int layer = 0; layer < 2; layer++) {
				double a = v * (0.42 + 0.20 * p.fan) * (1.0 - 0.25 * layer);
				double tilt = 0.10 + 0.55 * p.trail * 0.25;
				set(d, -Math.cos(a), Math.sin(a), -Math.sin(tilt) * 0.5);
				unit(d);
				set(c, -d[1], d[0], 0.0);
				unit(c);
				cross(e, d, c);
				double long_ = (0.40 - 0.10 * Math.abs(v)) * (1.0 - 0.42 * layer) * (1.0 + 0.15 * p.trail);
				set(pos, -0.30 + 0.05 * layer, v * 0.07, 0.010 + 0.022 * layer - 0.012 * Math.abs(v) + bob);
				for (int j = 0; j < 3; j++) {
					double l = long_ * shares[j];
					along(pos, d, l / 2.0);
					double h0 = 0.10 + 0.62 * heats[j] * (1.0 - 0.45 * layer);
					add(pos, d, l * 0.52, c, 0.036 * widths[j], e, 0.010 * THICK, h0, h0 + 0.62 * shares[j] * (1.0 - 0.45 * layer), FIRE,
							0.34 + 0.10 * j + 0.05 * Math.abs(v));
					along(pos, d, l / 2.0);
				}
			}
		}
	}

	/** Five streamers that part and wave, each with a glowing cube at its end. */
	private void tail(Pose p) {
		double spinX = 0.4 / Math.sqrt(1.25);
		double spinY = 1.0 / Math.sqrt(1.25);
		double spinZ = 0.3 / Math.sqrt(1.25);
		for (int k = 0; k < 5; k++) {
			double v = k - 2.0;
			double long_ = 1.36 + (k == 2 ? 0.26 : k == 1 || k == 3 ? 0.12 : 0.0);
			// It flies behind, or it hangs.
			double down = 0.04 + 1.15 * p.trail;
			double rise = TAIL_RISE[k];
			set(pos, -0.40, v * 0.026, -0.030 + 0.10 * rise + bob);
			for (int j = 0; j < STREAMER; j++) {
				double u = (j + 0.5) / STREAMER;
				// A wave that runs to the end and grows on the way: up and down, and a slower one to the sides.
				double wave = 0.62 * Math.cos(p.time * 6.4 - u * 5.8 + k * 1.3) * Math.pow(u, 0.8);
				double sway = 0.34 * Math.cos(p.time * 4.3 - u * 4.4 + k * 2.1) * Math.pow(u, 0.9);
				double a = (1.0 - 0.45 * p.trail) * (wave + 1.5 * rise * (1.0 - u)) - down * (1.0 - 0.30 * u * p.trail);
				double b = v * (0.20 + 0.10 * p.fan) * (1.0 - 0.85 * u) + v * p.fan * (0.55 * Math.sin(Math.PI * Math.min(1.0, u * 1.25)) * u - 0.34 * u * u * u)
						+ sway * (1.0 - 0.35 * p.fan);
				set(d, -Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b));
				unit(d);
				if (Math.abs(d[1]) < 0.9) {
					set(e, -d[2], 0.0, d[0]);
				} else {
					set(e, d[1], -d[0], 0.0);
				}
				unit(e);
				cross(c, d, e);
				double l = long_ / STREAMER;
				double w = (0.042 * Math.pow(1.0 - u, 0.8) + 0.0110) * (k == 2 ? 1.16 : 1.0) * (1.0 + 0.25 * p.trail);
				along(pos, d, l / 2.0);
				// Closed at the root, single beads at the end.
				double gap = 0.56 - 0.24 * Math.pow(u, 1.6);
				add(pos, d, l * gap, c, w * 0.9, e, w, 0.20 + 0.72 * Math.max(0.0, u - 0.5 / STREAMER), 0.20 + 0.72 * (u + 0.5 / STREAMER), FIRE, 0.40 + 0.55 * u);
				along(pos, d, l / 2.0);
			}
			double r = k == 2 ? 0.033 * 1.15 : 0.033;
			double angle = p.time * 2.2 + k;
			double cos = Math.cos(angle);
			double sin = Math.sin(angle);
			double t = 1.0 - cos;
			along(pos, d, 0.030);
			add(pos[0], pos[1], pos[2], r * (cos + spinX * spinX * t), r * (spinX * spinY * t - spinZ * sin), r * (spinX * spinZ * t + spinY * sin),
					r * (spinY * spinX * t + spinZ * sin), r * (cos + spinY * spinY * t), r * (spinY * spinZ * t - spinX * sin), r * (spinZ * spinX * t - spinY * sin),
					r * (spinZ * spinY * t + spinX * sin), r * (cos + spinZ * spinZ * t), 0.30, 0.26, FIRE, 1.0);
		}
	}

	// ----- Arithmetic with three numbers -----

	private static void set(double[] to, double x, double y, double z) {
		to[0] = x;
		to[1] = y;
		to[2] = z;
	}

	private static void unit(double[] v) {
		scale(v, 1.0 / Math.max(1.0E-9, Math.sqrt(dot(v, v))));
	}

	private static void scale(double[] v, double by) {
		v[0] *= by;
		v[1] *= by;
		v[2] *= by;
	}

	private static double dot(double[] a, double[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	private static void cross(double[] to, double[] a, double[] b) {
		set(to, a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
	}

	private static void along(double[] v, double[] way, double far) {
		v[0] += way[0] * far;
		v[1] += way[1] * far;
		v[2] += way[2] * far;
	}

	private static void mix(double[] to, double[] a, double ka, double[] b, double kb) {
		set(to, a[0] * ka + b[0] * kb, a[1] * ka + b[1] * kb, a[2] * ka + b[2] * kb);
	}

	private static void mix(double[] to, double[] from, double[] a, double ka, double[] b, double kb) {
		set(to, from[0] + a[0] * ka + b[0] * kb, from[1] + a[1] * ka + b[1] * kb, from[2] + a[2] * ka + b[2] * kb);
	}

	/** Turns {@code v} around an axis of length 1. */
	private static void turn(double[] to, double[] axis, double angle, double[] v) {
		double cos = Math.cos(angle);
		double sin = Math.sin(angle);
		double along = dot(axis, v) * (1.0 - cos);
		set(to, v[0] * cos + (axis[1] * v[2] - axis[2] * v[1]) * sin + axis[0] * along, v[1] * cos + (axis[2] * v[0] - axis[0] * v[2]) * sin + axis[1] * along,
				v[2] * cos + (axis[0] * v[1] - axis[1] * v[0]) * sin + axis[2] * along);
	}

	/** The value at {@code x} on a line through points whose places rise. */
	private static double interp(double x, double[] xs, double[] ys) {
		if (x <= xs[0]) {
			return ys[0];
		}
		for (int i = 1; i < xs.length; i++) {
			if (x < xs[i]) {
				return ys[i - 1] + (ys[i] - ys[i - 1]) * (x - xs[i - 1]) / (xs[i] - xs[i - 1]);
			}
		}
		return ys[ys.length - 1];
	}

	/** The same for points that share out 0 to 1 evenly. */
	private static double share(double u, double[] ys) {
		double x = u * (ys.length - 1);
		int i = Math.min(ys.length - 2, (int) x);
		return ys[i] + (ys[i + 1] - ys[i]) * (x - i);
	}
}
