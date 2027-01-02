package dev.rngdropfx.fx;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The story of the Inferno film: what happens when, and how its two dice move.
 *
 * <p>An altar of obsidian over a lake of lava, and silence. Two burning dice fall out of the sky, strike and roll on in
 * slow motion. One lies. The other stands on its edge, leans to one number, then to the other, and falls. Their numbers
 * burst them open, and out of the embers comes the drop.
 *
 * <p>A die is moved like an animator would: its last pose is known, and from there every bounce before is worked out
 * backwards. Between two bounces it flies as a thrown body does.
 *
 * <p>Everything is a function of the seconds of the film, plain arithmetic without Minecraft classes.
 */
final class InfernoStory {
	/** The moments of the film, in seconds. The first die strikes, the second one; the first one lies. */
	static final double STRIKE = 0.85;
	static final double STRIKE_SECOND = 1.02;
	static final double LIES = 2.12;
	/** The second die stands on its edge, until it falls. */
	static final double EDGE = 2.24;
	static final double SLAP = 3.52;
	/** The dice crack and burst. */
	static final double CRACK = 4.02;
	static final double BURST = 4.50;
	static final double LEAVE = 7.10;
	static final double END = 7.60;
	/** The cuts: down to the floor as the first die strikes, close to the edge, up over both, back to the whole arena. */
	static final double TABLE = STRIKE + 0.02;
	static final double CLOSE = EDGE;
	static final double ABOVE = SLAP + 0.05;
	static final double ARENA = BURST + 0.10;

	/** Half the edge of a die, in blocks. */
	static final double HALF = 1.0;
	private static final double GRAVITY = 48.0;
	/** How slow slow motion is. */
	private static final double SLOW = 0.36;

	private InfernoStory() {
	}

	// ----- Time -----

	static double smooth(double u) {
		u = Math.max(0.0, Math.min(1.0, u));
		return u * u * (3.0 - 2.0 * u);
	}

	/** The area under {@link #smooth} from 0 to {@code u}. */
	private static double smoothed(double u) {
		return u <= 0.0 ? 0.0 : u >= 1.0 ? u - 0.5 : u * u * u - u * u * u * u / 2.0;
	}

	/** The time in the world of the dice: it starts with the first strike, and after that it nearly stands still for a while. */
	static double world(double t) {
		double since = t - STRIKE;
		double brake = 0.09;
		double go = 0.28;
		return since - (1.0 - SLOW) * brake * smoothed(since / brake) + (1.06 - SLOW) * go * smoothed((since - 0.46) / go);
	}

	/** How fast that time runs against the film's. */
	static double pace(double t) {
		return (world(t + 1.0E-3) - world(t - 1.0E-3)) / 2.0E-3;
	}

	// ----- A die -----

	/** Where a die is and how it is turned. */
	record Pose(Vector3d at, Quaterniond turn) {
	}

	/** The side of a die that shows a number, as a direction from its middle; opposite sides make seven. */
	static Vector3d side(int number) {
		return switch (number) {
			case 1 -> new Vector3d(0, 1, 0);
			case 2 -> new Vector3d(0, 0, 1);
			case 3 -> new Vector3d(1, 0, 0);
			case 4 -> new Vector3d(-1, 0, 0);
			case 5 -> new Vector3d(0, 0, -1);
			default -> new Vector3d(0, -1, 0);
		};
	}

	/** How high the middle of a die is above the ground it touches. */
	static double support(Quaterniond turn) {
		Vector3d up = new Vector3d(0, 1, 0).rotate(new Quaterniond(turn).conjugate());
		return HALF * (Math.abs(up.x) + Math.abs(up.y) + Math.abs(up.z));
	}

	/** The number on top. */
	static int top(Quaterniond turn) {
		int best = 1;
		for (int number = 2; number <= 6; number++) {
			if (side(number).rotate(turn).y > side(best).rotate(turn).y) {
				best = number;
			}
		}
		return best;
	}

	private static Vector3d flat(double degrees) {
		double a = Math.toRadians(degrees);
		return new Vector3d(Math.cos(a), 0, -Math.sin(a));
	}

	/** A turn around an axis. */
	private static Quaterniond around(Vector3d axis, double angle) {
		return new Quaterniond().setAngleAxis(angle, axis.x, axis.y, axis.z);
	}

	/**
	 * A die that leans on one edge.
	 *
	 * @param x     the middle of that edge on the ground
	 * @param left  the number on its upper left, seen along the edge: on top once it has fallen to the right
	 * @param right the number on its upper right
	 * @param to    which way right is, in degrees around the upright axis
	 * @param lean  how far it has fallen: 0 upright on the edge, half a right angle when it lies to the right, minus that to the left
	 */
	static Pose leaning(double x, double z, int left, int right, double to, double lean) {
		Vector3d s = flat(to);
		Vector3d up = new Vector3d(0, 1, 0);
		// The two upper sides, where they look when it stands upright.
		Vector3d nl = new Vector3d(up).sub(s).normalize();
		Vector3d nr = new Vector3d(up).add(s).normalize();
		Vector3d ll = side(left);
		Vector3d lr = side(right);
		org.joml.Matrix3d from = new org.joml.Matrix3d(ll, lr, new Vector3d(ll).cross(lr));
		org.joml.Matrix3d there = new org.joml.Matrix3d(nl, nr, new Vector3d(nl).cross(nr));
		Quaterniond turn = there.mul(from.transpose()).getNormalizedRotation(new Quaterniond());
		turn.premul(around(new Vector3d(up).cross(s), lean));
		double high = HALF * Math.sqrt(2.0);
		return new Pose(new Vector3d(x, high * Math.cos(lean), z).fma(high * Math.sin(lean), s), turn);
	}

	/** One flight between two touches of the ground: how long in the world's time, how far, how far it turns and around what. */
	private record Hop(double lasts, double dx, double dz, double angle, Vector3d axis) {
	}

	/** One of the two dice, from the sky to where it lies. */
	static final class Die {
		/** When it strikes first, in the world's time. */
		private final double strikes;
		private final Hop[] hops;
		/** The poses at the touches: before each hop, and the last one, on its edge. */
		private final Pose[] touches;
		private final double[] times;
		private final java.util.function.DoubleFunction<Pose> ending;
		/** When it is on its edge, in the film's time. */
		private final double stands;

		private Die(double strikes, double stands, Hop[] hops, java.util.function.DoubleFunction<Pose> ending) {
			this.strikes = strikes;
			this.hops = hops;
			this.ending = ending;
			this.stands = stands;
			this.touches = new Pose[hops.length + 1];
			this.times = new double[hops.length + 1];
			double wanted = 0.0;
			for (Hop hop : hops) {
				wanted += hop.lasts;
			}
			// Stretched so that it is on its edge exactly when it has to.
			double stretch = (world(stands) - strikes) / wanted;
			times[hops.length] = world(stands);
			touches[hops.length] = ending.apply(stands);
			for (int i = hops.length - 1; i >= 0; i--) {
				Hop hop = hops[i];
				Pose after = touches[i + 1];
				Quaterniond turn = around(hop.axis, -hop.angle).mul(after.turn);
				touches[i] = new Pose(new Vector3d(after.at.x - hop.dx, support(turn), after.at.z - hop.dz), turn);
				times[i] = times[i + 1] - hop.lasts * stretch;
			}
		}

		/** The pose at a moment of the film. */
		Pose at(double t) {
			if (t >= stands) {
				return ending.apply(t);
			}
			double w = world(t);
			if (w <= strikes) {
				return falling(w - strikes);
			}
			int i = 0;
			while (i < hops.length - 1 && w >= times[i + 1]) {
				i++;
			}
			double lasts = times[i + 1] - times[i];
			double since = w - times[i];
			double u = Math.min(1.0, since / lasts);
			Pose a = touches[i];
			Pose b = touches[i + 1];
			Quaterniond turn = around(hops[i].axis, hops[i].angle * (u - 1.0)).mul(b.turn);
			double rise = (b.at.y - a.at.y) / lasts + GRAVITY * lasts / 2.0;
			double y = a.at.y + rise * since - GRAVITY * since * since / 2.0;
			return new Pose(new Vector3d(a.at.x + (b.at.x - a.at.x) * u, Math.max(y, support(turn)), a.at.z + (b.at.z - a.at.z) * u), turn);
		}

		/** Out of the sky, on a straight line, before it strikes. */
		private Pose falling(double before) {
			Pose first = touches[0];
			Hop hop = hops[0];
			double far = Math.hypot(hop.dx, hop.dz);
			Vector3d at = new Vector3d(hop.dx / far * 15.0, -31.0, hop.dz / far * 15.0).mul(before).add(first.at);
			return new Pose(at, around(hop.axis, before * 11.0).mul(first.turn));
		}

		/** When it touches the ground, in the film's time: the first strike, every bounce, and the last one onto its edge. */
		double[] touches() {
			double[] out = new double[times.length];
			for (int i = 0; i < out.length; i++) {
				double low = STRIKE - 1.0;
				double high = END;
				for (int step = 0; step < 40; step++) {
					double middle = (low + high) / 2.0;
					if (world(middle) < times[i]) {
						low = middle;
					} else {
						high = middle;
					}
				}
				out[i] = high;
			}
			return out;
		}

		/** Where it touched. */
		Vector3d touch(int i) {
			return new Vector3d(touches[i].at.x, 0.0, touches[i].at.z);
		}
	}

	private static Hop hop(double lasts, double dx, double dz, double turns, double tilt, double swirl) {
		// It rolls the way it flies, a little askew and with some spin.
		Vector3d axis = new Vector3d(0, 1, 0).cross(new Vector3d(dx, 0, dz).normalize());
		axis.rotateY(tilt).add(0, swirl, 0).normalize();
		return new Hop(lasts, dx, dz, turns * Math.PI * 2.0, axis);
	}

	/** A die that falls flat rocks back once more, a few degrees. */
	private static double rock(double since) {
		return since <= 0.0 || since >= 0.13 ? 0.0 : Math.toRadians(4.5) * Math.sin(Math.PI * since / 0.13);
	}

	/** The die that lies first. */
	static Die first(InfernoThrow numbers) {
		double onEdge = LIES - 0.20;
		return new Die(0.0, onEdge, new Hop[] {hop(0.42, 2.5, 1.7, 0.86, 0.35, 0.25), hop(0.27, 1.5, 1.05, 0.52, -0.25, -0.15)}, t -> {
			double u = Math.max(0.0, Math.min(1.0, (t - onEdge) / (LIES - onEdge)));
			double lean = Math.toRadians(7.0 + 38.0 * u * u) - rock(t - LIES);
			return leaning(-2.75, 0.25, numbers.first, numbers.beside, -17.0, lean);
		});
	}

	/** The leaning of the second die: when, how far towards the side it will fall to (degrees), how fast. */
	private static final double[][] SWAY = {{EDGE, 15, -95}, {2.50, -6, -70}, {2.84, -23, 0}, {3.06, -17, 52}, {3.26, -2, 90}, {3.40, 15, 170}, {SLAP, 45, 330}};

	/** How far the second die leans towards the side it will fall to, in degrees. */
	static double sway(double t) {
		if (t >= SLAP) {
			return 45.0 - Math.toDegrees(rock(t - SLAP));
		}
		int i = 0;
		while (i < SWAY.length - 2 && t >= SWAY[i + 1][0]) {
			i++;
		}
		double[] a = SWAY[i];
		double[] b = SWAY[i + 1];
		double h = b[0] - a[0];
		double u = Math.max(0.0, Math.min(1.0, (t - a[0]) / h));
		double uu = u * u;
		double uuu = uu * u;
		double tremble = 0.9 * Math.sin(t * 21.0) * smooth((t - 2.5) / 0.2) * (1.0 - smooth((t - 3.1) / 0.2));
		return (2 * uuu - 3 * uu + 1) * a[1] + (uuu - 2 * uu + u) * h * a[2] + (3 * uu - 2 * uuu) * b[1] + (uuu - uu) * h * b[2] + tremble;
	}

	/** The die that stands on its edge. */
	static Die second(InfernoThrow numbers) {
		return new Die(world(STRIKE_SECOND), EDGE, new Hop[] {hop(0.44, -1.7, 2.6, 0.92, -0.3, -0.25), hop(0.32, -1.0, 1.6, 0.66, 0.3, 0.2), hop(0.22, -0.45, 0.8, 0.30, -0.2, 0.1)}, t -> {
			double to = numbers.left ? -1.0 : 1.0;
			double turned = 24.0 + 16.0 * (1.0 - smooth((t - EDGE) / (SLAP - EDGE)));
			return leaning(1.55, 2.25, numbers.left ? numbers.nearly : numbers.second, numbers.left ? numbers.second : numbers.nearly, turned, Math.toRadians(to * sway(t)));
		});
	}

	// ----- The camera -----

	/**
	 * Where the camera looks: between the two dice, but calmly. A die changes its speed with every bounce; a camera that
	 * does the same drags the whole set along in jerks.
	 */
	static final class Gaze {
		/** So many places a second are kept, and a place is the mean of this long before and after it, in seconds. */
		private static final int RATE = 120;
		private static final double CALM = 0.26;

		/** x and z of the one die, x and z of the other, for every place from the first strike on. */
		private final float[][] calm = new float[4][];

		Gaze(Die... dice) {
			int count = (int) Math.ceil((BURST - STRIKE) * RATE) + 1;
			int reach = (int) Math.round(CALM * RATE);
			double[] weights = new double[reach * 2 + 1];
			double all = 0.0;
			for (int i = 0; i < weights.length; i++) {
				weights[i] = 1.0 + Math.cos(Math.PI * (i - reach) / (reach + 1.0));
				all += weights[i];
			}
			for (int die = 0; die < 2; die++) {
				double[] x = new double[count];
				double[] z = new double[count];
				for (int i = 0; i < count; i++) {
					Vector3d at = dice[die].at(STRIKE + (double) i / RATE).at();
					x[i] = at.x;
					z[i] = at.z;
				}
				calm[die * 2] = mean(x, weights, all);
				calm[die * 2 + 1] = mean(z, weights, all);
			}
		}

		private static float[] mean(double[] raw, double[] weights, double all) {
			float[] out = new float[raw.length];
			int reach = weights.length / 2;
			for (int i = 0; i < raw.length; i++) {
				double sum = 0.0;
				for (int k = 0; k < weights.length; k++) {
					sum += weights[k] * raw[Math.max(0, Math.min(raw.length - 1, i + k - reach))];
				}
				out[i] = (float) (sum / all);
			}
			return out;
		}

		/**
		 * The place on the floor it looks at.
		 *
		 * @param second 0 for the first die, 1 for the second, in between for a place between them
		 * @param out    gets x and z
		 */
		void at(double t, double second, double[] out) {
			double place = Math.max(0.0, Math.min(calm[0].length - 1.001, (t - STRIKE) * RATE));
			int i = (int) place;
			double u = place - i;
			for (int k = 0; k < 2; k++) {
				double a = calm[k][i] + (calm[k][i + 1] - calm[k][i]) * u;
				double b = calm[k + 2][i] + (calm[k + 2][i + 1] - calm[k + 2][i]) * u;
				out[k] = a + (b - a) * second;
			}
		}
	}
}
