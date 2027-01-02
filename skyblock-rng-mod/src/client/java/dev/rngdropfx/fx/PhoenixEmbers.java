package dev.rngdropfx.fx;

import java.util.Random;

/**
 * The embers of the long Phoenix film: small cubes, every one of them on a way of its own that is a function of time, as
 * in {@code film/phoenix/film.py}. The phoenix loses them on its flight, they hang in the dark, the singularity pulls
 * them down in spirals, and the explosion throws them out again.
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested. The ways are drawn once, see {@link #get}.
 */
final class PhoenixEmbers {
	/** Numbers for each ember: place and size, axis and angle it is turned by, how far it moved while the shutter was open, red, green, blue and how much of it is there. */
	static final int ROW = 15;
	/** The most embers there can be at a moment. */
	static final int MOST = 6200;

	private static final int SPARKS = 70;
	private static final int LOST = 3000;
	private static final int FED = 1700;
	private static final int BANG = 2600;
	private static final int GUST = 620;
	private static final int AIR = 420;
	private static final int BEADS = 22;

	/** From the hottest to the last glow. */
	private static final float[][] HOT = {{1.0F, 0.97F, 0.86F}, {1.0F, 0.88F, 0.50F}, {1.0F, 0.70F, 0.22F}, {1.0F, 0.46F, 0.09F}, {0.90F, 0.24F, 0.06F},
			{0.55F, 0.08F, 0.06F}, {0.20F, 0.02F, 0.03F}};

	/** Embers that belong together. Not every group uses every number. */
	private static final class Group {
		final int size;
		/** When each begins. */
		final double[] from;
		/** Where each begins, and which way and how fast it goes. */
		final double[][] at;
		final double[][] way;
		final double[] big;
		final double[][] axis;
		final double[] turns;
		final double[] shift;
		/** How long it glows, how far from the middle it begins, and one more number at random. */
		final double[] life;
		final double[] far;
		final double[] own;

		Group(int size) {
			this.size = size;
			from = new double[size];
			at = new double[size][3];
			way = new double[size][3];
			big = new double[size];
			axis = new double[size][];
			turns = new double[size];
			shift = new double[size];
			life = new double[size];
			far = new double[size];
			own = new double[size];
		}
	}

	private static final class Holder {
		static final PhoenixEmbers EMBERS = new PhoenixEmbers();
	}

	private final Random random = new Random(7L);
	private final Group sparks = sparks();
	private final Group lost = lost();
	private final Group fed = fed();
	private final Group bang = bang();
	private final Group gust = gust();
	private final Group air = air();
	/** The gust of the opening wings starts behind the phoenix as the camera sees it, so that it opens around it evenly. */
	private final double[] behind;

	private PhoenixEmbers() {
		double[] at = PhoenixStory.bird(PhoenixStory.WINGS + 0.12).at();
		double[] eye = PhoenixStory.camera(PhoenixStory.WINGS + 0.12).eye();
		double[] away = PhoenixStory.unit(at[0] - eye[0], at[1] - eye[1], at[2] - eye[2]);
		behind = new double[] {at[0] + 0.75 * away[0], at[1] + 0.75 * away[1], at[2] + 0.75 * away[2] + 0.04};
	}

	/** The embers; they are worked out when they are asked for the first time, which takes a few hundredths of a second. */
	static PhoenixEmbers get() {
		return Holder.EMBERS;
	}

	// ----- How they are drawn -----

	private double between(double a, double b) {
		return a + (b - a) * random.nextDouble();
	}

	/** A direction, any of them. */
	private double[] ball() {
		return PhoenixStory.unit(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
	}

	private void body(Group g, int i, double small, double big, double power, double slow, double fast) {
		g.big[i] = small + big * Math.pow(random.nextDouble(), power);
		g.axis[i] = ball();
		g.turns[i] = between(slow, fast);
		g.shift[i] = between(0.0, 6.28);
	}

	/** What the wind of the wings carries ahead. */
	private Group sparks() {
		Group g = new Group(SPARKS);
		for (int i = 0; i < g.size; i++) {
			g.from[i] = 3.15 + 0.75 * random.nextDouble();
			g.at[i] = new double[] {-4.3 - 0.9 * random.nextDouble(), between(-1.5, 1.3), between(-0.95, 1.15)};
			g.way[i] = new double[] {1.5 + 3.4 * Math.pow(random.nextDouble(), 1.5), between(-0.25, 0.25), between(0.10, 0.45)};
			body(g, i, 0.008, 0.012, 1.0, 1.0, 5.0);
		}
		return g;
	}

	/** What the phoenix loses on its way: as many on every stretch of it, however fast it flies. */
	private Group lost() {
		Group g = new Group(LOST);
		int steps = 400;
		double[] when = new double[steps];
		double[] where = new double[steps];
		for (int i = 0; i < steps; i++) {
			when[i] = 3.56 + (7.5 - 3.56) * i / (steps - 1.0);
			where[i] = PhoenixStory.crossing(when[i])[0];
		}
		double end = Math.min(where[steps - 1], 8.5);
		for (int i = 0; i < g.size; i++) {
			double x = between(where[0], end);
			int k = 1;
			while (k < steps - 1 && where[k] < x) {
				k++;
			}
			double t = when[k - 1] + (when[k] - when[k - 1]) * (x - where[k - 1]) / (where[k] - where[k - 1]);
			g.from[i] = t;
			double[] at = PhoenixStory.crossing(t);
			double[] before = PhoenixStory.crossing(t - 0.01);
			double[] after = PhoenixStory.crossing(t + 0.01);
			double[] v = {(after[0] - before[0]) / 0.02, (after[1] - before[1]) / 0.02, (after[2] - before[2]) / 0.02};
			double[] f = PhoenixStory.unit(v[0], v[1], v[2]);
			double[] l = PhoenixStory.unit(-f[1], f[0], 0.0);
			double[] u = {f[1] * l[2] - f[2] * l[1], f[2] * l[0] - f[0] * l[2], f[0] * l[1] - f[1] * l[0]};
			double side = between(-1.15, 1.15);
			double wing = Math.sin(Math.toRadians(9.0 + 36.0 * Math.sin(PhoenixStory.phase(t))));
			double high = Math.abs(side) * wing + 0.06 * random.nextGaussian();
			double back = 0.15 - 0.45 * Math.log(1.0 - random.nextDouble());
			double[] blown = ball();
			double force = between(0.05, 0.42);
			for (int a = 0; a < 3; a++) {
				g.at[i][a] = at[a] + l[a] * side + u[a] * high - f[a] * back;
				g.way[i][a] = v[a] * 0.055 + blown[a] * force + (a == 2 ? 0.10 : 0.0);
			}
			body(g, i, 0.009, 0.034, 3.0, 1.0, 7.0);
			g.life[i] = between(0.5, 1.0);
			g.far[i] = Math.sqrt(g.at[i][0] * g.at[i][0] + g.at[i][1] * g.at[i][1] + g.at[i][2] * g.at[i][2]);
			g.own[i] = random.nextDouble();
		}
		return g;
	}

	/** More of them come from everywhere while the singularity feeds. */
	private Group fed() {
		Group g = new Group(FED);
		for (int i = 0; i < g.size; i++) {
			g.from[i] = between(8.3, 12.5);
			double far = between(3.2, 9.5);
			double angle = between(0.0, 2.0 * Math.PI);
			g.at[i] = new double[] {far * Math.cos(angle), far * Math.sin(angle), 0.55 * random.nextGaussian()};
			g.far[i] = far;
			g.own[i] = angle;
			body(g, i, 0.006, 0.020, 4.0, 1.0, 8.0);
		}
		return g;
	}

	private Group bang() {
		Group g = new Group(BANG);
		for (int i = 0; i < g.size; i++) {
			g.way[i] = ball();
			g.way[i][2] *= 0.8;
			g.far[i] = 1.2 + 10.5 * Math.pow(random.nextDouble(), 1.7);
			body(g, i, 0.010, 0.052, 4.0, 2.0, 13.0);
			g.own[i] = between(0.75, 1.35);
			g.life[i] = between(0.6, 1.5);
		}
		return g;
	}

	/** What the opening wings blow away. */
	private Group gust() {
		Group g = new Group(GUST);
		for (int i = 0; i < g.size; i++) {
			double angle = between(0.0, 2.0 * Math.PI);
			g.way[i] = new double[] {Math.cos(angle), -0.15 + 0.35 * random.nextGaussian(), Math.sin(angle)};
			g.far[i] = 2.0 + 7.0 * Math.pow(random.nextDouble(), 1.3);
			body(g, i, 0.010, 0.045, 3.0, 2.0, 12.0);
			g.from[i] = between(0.75, 1.15);
			g.own[i] = between(1.2, 2.2);
			g.life[i] = between(0.7, 1.5);
		}
		return g;
	}

	/** What floats in the air afterwards. */
	private Group air() {
		Group g = new Group(AIR);
		for (int i = 0; i < g.size; i++) {
			g.at[i] = new double[] {between(-4.5, 4.5), between(-3.4, 2.5), between(-3.0, 3.0)};
			g.far[i] = between(0.10, 0.45);
			body(g, i, 0.006, 0.020, 3.0, 0.5, 4.0);
			g.life[i] = between(0.15, 0.7);
		}
		return g;
	}

	// ----- Where they are at a moment -----

	/** Takes what is seen at a moment: one row for each ember. */
	static final class Rows {
		final float[] rows = new float[MOST * ROW];
		int count;
		private double[] eye;
		private double close;
		private double thinned = 1.0;

		void add(double x, double y, double z, double size, double[] axis, double angle, double pullX, double pullY, double pullZ, double heat, double alpha) {
			double s = size * thinned;
			double px = pullX;
			double py = pullY;
			double pz = pullZ;
			if (close > 0.0) {
				// Nothing flies into the lens.
				double far = Math.sqrt((x - eye[0]) * (x - eye[0]) + (y - eye[1]) * (y - eye[1]) + (z - eye[2]) * (z - eye[2]));
				double seen = Math.max(0.0, Math.min(1.0, (far - close) / 0.9));
				s *= seen;
				px *= seen;
				py *= seen;
				pz *= seen;
			}
			if (s <= 0.0004 || alpha <= 0.01 || count >= MOST) {
				return;
			}
			int at = count++ * ROW;
			rows[at] = (float) x;
			rows[at + 1] = (float) y;
			rows[at + 2] = (float) z;
			rows[at + 3] = (float) s;
			rows[at + 4] = (float) axis[0];
			rows[at + 5] = (float) axis[1];
			rows[at + 6] = (float) axis[2];
			rows[at + 7] = (float) (angle % (2.0 * Math.PI));
			rows[at + 8] = (float) px;
			rows[at + 9] = (float) py;
			rows[at + 10] = (float) pz;
			color(heat, rows, at + 11);
			rows[at + 14] = (float) Math.min(1.0, alpha);
		}
	}

	/**
	 * Collects all embers of a moment.
	 *
	 * @param share how many of them, 0 to 1; the fewer, the bigger each of them
	 */
	void at(double t, double share, Rows to) {
		to.count = 0;
		to.eye = PhoenixStory.camera(t).eye();
		to.close = 0.0;
		to.thinned = Math.min(1.6, 1.0 / Math.cbrt(Math.max(0.05, share)));
		if (t > 3.1 && t < 7.4) {
			sparks(t, to);
		}
		if (t >= 3.5 && t < 13.2) {
			trail(t, share, to);
		}
		if (t > 8.3 && t < PhoenixStory.FALL + 0.82) {
			feed(t, share, to);
		}
		if (t > PhoenixStory.NOVA) {
			to.close = 0.7;
			burst(bang, t, share, PhoenixStory.NOVA, 0.0, 0.0, 0.0, 1.0, 1.0, to);
			to.close = 0.0;
		}
		if (t > PhoenixStory.WINGS) {
			burst(gust, t, share, PhoenixStory.WINGS, behind[0], behind[1], behind[2], 1.0, 1.15, to);
		}
		if (t > 16.4) {
			air(t, share, PhoenixStory.ss(t, 16.4, 19.0) * (1.0 - PhoenixStory.ss(t, 27.2, 28.3)), to);
		}
		if (t > PhoenixStory.DROP) {
			to.thinned = 1.0;
			halo(t, to);
		}
		if (t > PhoenixStory.LEAVE) {
			to.thinned = Math.min(1.6, 1.0 / Math.cbrt(Math.max(0.05, share)));
			burst(gust, t, share, PhoenixStory.LEAVE + 0.04, 0.0, 0.5, -0.35, 0.7, 1.3, to);
		}
	}

	private static int some(Group g, double share) {
		return (int) Math.ceil(g.size * Math.min(1.0, share));
	}

	/** The wind of the wings comes first and blows a few sparks in from the left. */
	private void sparks(double t, Rows to) {
		Group g = sparks;
		for (int i = 0; i < g.size; i++) {
			double age = t - g.from[i];
			if (age <= 0.0 || age > 3.4) {
				continue;
			}
			double run = (1.0 - Math.exp(-1.15 * age)) / 1.15;
			to.add(g.at[i][0] + g.way[i][0] * run, g.at[i][1] + g.way[i][1] * run, g.at[i][2] + g.way[i][2] * run + 0.05 * Math.sin(2.1 * age + g.shift[i]), g.big[i],
					g.axis[i], g.turns[i] * t + g.shift[i], 0.0, 0.0, 0.0, 0.30 + 0.16 * age / (0.6 + age) + 0.08 * Math.sin(t * 7.0 + g.shift[i]),
					Math.min(1.0, age * 9.0) * Math.min(1.0, (3.4 - age) / 1.4));
		}
	}

	/**
	 * Falls towards the middle: ever faster, ever closer around it, ever flatter, turning with the ring.
	 *
	 * @param to gets the place, how much of the fall is over and how far from the axis it is
	 */
	static void spiral(double x, double y, double z, double t, double start, double length, double[] to) {
		double s = Math.max(0.0, Math.min(0.9995, (t - start) / length));
		double r0 = Math.max(0.02, Math.hypot(x, y));
		double left = 1.0 - s;
		double r = r0 * Math.cbrt(left * left);
		double a = Math.atan2(y, x) + 2.3 * length / r0 * Math.log(left) - 0.8 * s * s;
		to[0] = r * Math.cos(a);
		to[1] = r * Math.sin(a);
		to[2] = z * Math.pow(left, 1.15);
		to[3] = s;
		to[4] = r;
	}

	/** What the phoenix lost: it hangs in the dark until the singularity takes it. */
	private void trail(double t, double share, Rows to) {
		Group g = lost;
		double[] now = new double[5];
		double[] was = new double[5];
		to.close = t > 8.6 ? 0.9 : 0.0;
		int many = some(g, share);
		for (int i = 0; i < many; i++) {
			if (t < g.from[i]) {
				continue;
			}
			double start = PhoenixStory.PULL + 0.10 * Math.min(g.far[i], 6.0) + 0.25 * g.own[i];
			boolean falling = t > PhoenixStory.PULL && t > start;
			double age = t - g.from[i];
			double free = falling ? Math.max(0.0, start - g.from[i]) : age;
			double run = (1.0 - Math.exp(-1.5 * free)) / 1.5;
			double x = g.at[i][0] + g.way[i][0] * run + 0.035 * Math.sin(free * 1.3 + 2.0 * g.shift[i]) * Math.min(1.0, free);
			double y = g.at[i][1] + g.way[i][1] * run;
			double z = g.at[i][2] + g.way[i][2] * run + 0.045 * Math.sin(free * 1.7 + g.shift[i]) * Math.min(1.0, free);
			double heat = 0.08 + 0.60 * (1.0 - Math.exp(-age * 1.25 / g.life[i])) + 0.08 * Math.sin(t * 9.0 * g.life[i] + g.shift[i]);
			double angle = g.turns[i] * t + g.shift[i];
			if (!falling) {
				to.add(x, y, z, g.big[i], g.axis[i], angle, 0.0, 0.0, 0.0, heat, 1.0);
				continue;
			}
			double length = 1.35 + 0.42 * Math.min(g.far[i], 9.0) + 0.9 * g.own[i];
			spiral(x, y, z, t, start, length, now);
			double seen = Math.max(0.0, Math.min(1.0, (now[4] - 0.85) / 0.45));
			if (seen <= 0.01) {
				continue;
			}
			spiral(x, y, z, t - 0.03, start, length, was);
			double u = now[3];
			pulled(to, now, was, 1.0, 0.55, g.big[i] * (1.0 - 0.55 * u), g.axis[i], angle, heat * (1.0 - u * u) + 0.16 * u * u, seen);
		}
		to.close = 0.0;
	}

	private void feed(double t, double share, Rows to) {
		Group g = fed;
		double[] now = new double[5];
		double[] was = new double[5];
		double rate = 1.0 + 0.9 * PhoenixStory.ramp(t, 11.0, 13.0);
		to.close = 0.9;
		// The collapse takes everything along that still circles around it: all of it falls into the shrinking hole.
		boolean collapse = t > PhoenixStory.FALL;
		double k = 1.0 - Math.pow(PhoenixStory.ramp(t, PhoenixStory.FALL, PhoenixStory.FALL + 0.80), 2.2);
		double before = 1.0 - Math.pow(PhoenixStory.ramp(t - 0.03, PhoenixStory.FALL, PhoenixStory.FALL + 0.80), 2.2);
		double hole = 1.0 - Math.pow(PhoenixStory.ramp(t, PhoenixStory.FALL, PhoenixStory.FALL + 0.82), 2.6);
		int many = some(g, share);
		for (int i = 0; i < many; i++) {
			if (t <= g.from[i]) {
				continue;
			}
			double length = 0.9 + 0.24 * g.far[i];
			double[] at = g.at[i];
			spiral(at[0], at[1], at[2], t, g.from[i], length, now);
			double s = now[3];
			if (s >= 0.99) {
				continue;
			}
			double seen = Math.min(1.0, s * 9.0) * Math.max(0.0, Math.min(1.0, (now[4] - 0.85) / 0.45));
			if (seen <= 0.01) {
				continue;
			}
			spiral(at[0], at[1], at[2], t - 0.03, g.from[i], length, was);
			if (collapse) {
				// Everything as it was, only closer, and it was farther away a moment ago.
				for (int a = 0; a < 3; a++) {
					was[a] = now[a] * k - ((now[a] - was[a]) * rate * k + now[a] * (k - before));
					now[a] *= k;
				}
				double far = Math.sqrt(now[0] * now[0] + now[1] * now[1] + now[2] * now[2]);
				seen *= Math.max(0.0, Math.min(1.0, (far - 0.85 * hole) / (0.45 * hole + 0.03)));
			}
			double heat = 0.80 - 0.62 * Math.pow(s, 1.6) + 0.10 * Math.sin(5.0 * g.own[i]);
			pulled(to, now, was, collapse ? 1.0 : rate, 0.6, g.big[i], g.axis[i], g.turns[i] * t, heat, seen);
		}
		to.close = 0.0;
	}

	/** Adds an ember drawn out along the way it came, but never longer than {@code most}. */
	private static void pulled(Rows to, double[] now, double[] was, double rate, double most, double size, double[] axis, double angle, double heat, double alpha) {
		double x = now[0] - was[0];
		double y = now[1] - was[1];
		double z = now[2] - was[2];
		double long_ = Math.sqrt(x * x + y * y + z * z);
		double k = Math.min(long_ * rate, most) / Math.max(long_, 1.0E-6);
		to.add(now[0], now[1], now[2], size, axis, angle, x * k, y * k, z * k, heat, alpha);
	}

	/** Thrown out from a place, slowed by the air, cooling as it goes. */
	private void burst(Group g, double t, double share, double at, double x, double y, double z, double speed, double cool, Rows to) {
		double age = t - at;
		if (age < 0.0 || age > 2.3 / cool * 1.5) {
			return;
		}
		double[] now = new double[3];
		double[] was = new double[3];
		int many = some(g, share);
		for (int i = 0; i < many; i++) {
			double seen = Math.min(1.0, (2.3 / cool * g.life[i] - age) / 0.7);
			if (seen <= 0.01) {
				continue;
			}
			double k = g.own[i];
			double far = g.from[i] + speed * g.far[i] * (1.0 - Math.exp(-k * age)) / k;
			double before = g.from[i] + speed * g.far[i] * (1.0 - Math.exp(-k * Math.max(0.0, age - 0.035))) / k;
			double[] way = g.way[i];
			now[0] = x + way[0] * far;
			now[1] = y + way[1] * far;
			now[2] = z + way[2] * far;
			was[0] = x + way[0] * before;
			was[1] = y + way[1] * before;
			was[2] = z + way[2] * before;
			double heat = Math.min(0.74, 0.02 + 0.60 * age * cool * g.life[i]) + 0.05 * Math.sin(t * 11.0 * g.life[i] + g.shift[i]);
			pulled(to, now, was, 1.0, 0.35, g.big[i] * Math.max(0.2, Math.min(1.0, age * 14.0)), g.axis[i], g.turns[i] * age / (1.0 + 0.5 * age) + g.shift[i], heat, seen);
		}
	}

	private void air(double t, double share, double much, Rows to) {
		if (much <= 0.01) {
			return;
		}
		Group g = air;
		int many = some(g, share);
		for (int i = 0; i < many; i++) {
			double[] at = g.at[i];
			double z = (at[2] + g.far[i] * t + 3.0) % 6.0 - 3.0;
			double x = at[0] + 0.12 * Math.sin(t * 0.8 + g.shift[i]);
			double seen = Math.min(1.0, 3.0 - Math.abs(z)) * much * (0.55 + 0.45 * Math.sin(t * 5.0 + 3.0 * g.shift[i]));
			if (at[1] < 0.4) {
				// Nothing floats in front of the phoenix.
				seen *= Math.max(0.0, Math.min(1.0, (Math.abs(x) - 0.75) / 0.35));
			}
			to.add(x, at[1], z, g.big[i], g.axis[i], g.turns[i] * t + g.shift[i], 0.0, 0.0, 0.0, g.life[i], seen);
		}
	}

	/** The ring of golden beads around the pet, as in 4.3. */
	private void halo(double t, Rows to) {
		double show = PhoenixStory.easeOut(t, PhoenixStory.DROP + 0.25, PhoenixStory.DROP + 0.85) * (1.0 - PhoenixStory.ss(t, PhoenixStory.LEAVE - 0.15, PhoenixStory.LEAVE + 0.2));
		if (show <= 0.0) {
			return;
		}
		double[] axis = {0.3, 1.0, 0.2};
		for (int i = 0; i < BEADS; i++) {
			double a = i * 2.0 * Math.PI / BEADS + t * 0.7;
			double r = 0.50 * show * (1.0 + 0.025 * Math.sin(t * 5.0 + i * 1.7));
			boolean odd = i % 2 == 1;
			to.add(r * Math.cos(a), PhoenixStory.PET_Y + 0.05 * Math.sin(a * 2.0 + t), PhoenixStory.PET_Z + r * Math.sin(a), (odd ? 0.034 : 0.021) * show, axis, t * 2.0 + i,
					0.0, 0.0, 0.0, odd ? 0.18 : 0.36, 1.0);
		}
	}

	/** Writes the colour of a heat, 0 white hot to 1 the last glow, as red, green and blue from 0 to 1. */
	private static void color(double heat, float[] to, int at) {
		float x = (float) Math.max(0.0, Math.min(0.9999, heat)) * (HOT.length - 1);
		int i = (int) x;
		for (int k = 0; k < 3; k++) {
			to[at + k] = HOT[i][k] + (HOT[i + 1][k] - HOT[i][k]) * (x - i);
		}
	}
}
