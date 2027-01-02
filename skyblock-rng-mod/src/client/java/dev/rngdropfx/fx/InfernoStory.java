package dev.rngdropfx.fx;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The story of the Inferno film: what happens when, and how its dice move.
 *
 * <p>An altar of obsidian over a lake of lava, and silence. A burning die falls out of the sky, strikes, rolls on in slow
 * motion and stands on its edge, leans to one number, then to the other, and falls. After a six everything holds its
 * breath: does another one come? At last the numbers burst the dice open, and out of the embers comes the drop.
 *
 * <p>A die is moved like an animator would: its last pose is known, and from there every bounce before is worked out
 * backwards. Between two bounces it flies as a thrown body does.
 *
 * <p>Everything is a function of the seconds of the film, plain arithmetic without Minecraft classes.
 */
final class InfernoStory {
	/** Half the edge of a die, in blocks. */
	static final double HALF = 1.0;
	private static final double GRAVITY = 48.0;
	/** How slow slow motion is. */
	private static final double SLOW = 0.36;
	/** The first die: when it strikes, stands on its edge and falls. The same in every film, so nobody knows before what comes. */
	static final double STRIKE = 0.85;
	static final double EDGE = 2.00;
	static final double FALL = 3.20;
	/** Does another one come? */
	static final double ASK = 3.62;

	/** The cameras: the whole arena, the floor the dice roll over, close to the first die and to the second, and from above. */
	static final int WIDE = 0;
	static final int TABLE = 1;
	static final int FIRST = 2;
	static final int SECOND = 3;
	static final int TOP = 4;

	private InfernoStory() {
	}

	/** The four films. Each has its own sound, which is cut to these moments; they stand in {@code film/inferno/music/cues.py} as well. */
	enum Course {
		/** One to five: that was it. */
		LOW("inferno_low", new double[] {STRIKE}, new double[] {EDGE}, new double[] {FALL}, 3.32, 3.66, 4.10, 6.30, 6.80),
		/** A six, and nobody comes. */
		SIX("inferno_six", new double[] {STRIKE}, new double[] {EDGE}, new double[] {FALL}, 4.72, 5.00, 5.45, 7.95, 8.45),
		/** A six, and the second die. */
		TWO("inferno_two", new double[] {STRIKE, 4.55}, new double[] {EDGE, 5.65}, new double[] {FALL, 6.85}, 6.98, 7.36, 7.84, 10.44, 10.94),
		/** Three times the number that is on no die. */
		DEVIL("inferno_devil", new double[] {STRIKE, 4.95, 7.85}, new double[] {EDGE, 6.05, 8.25}, new double[] {FALL, 7.25, 8.35}, 8.50, 9.10, 9.66, 12.60, 13.10);

		/** The name of its sound. */
		final String sound;
		/** For each die: when it strikes, when it stands on its edge, and when it falls and lies. */
		final double[] strikes;
		final double[] stands;
		final double[] falls;
		/** The number slams into the picture; the dice crack, and burst; the film fades out. */
		final double number;
		final double crack;
		final double burst;
		final double leave;
		final double end;

		Course(String sound, double[] strikes, double[] stands, double[] falls, double number, double crack, double burst, double leave, double end) {
			this.sound = sound;
			this.strikes = strikes;
			this.stands = stands;
			this.falls = falls;
			this.number = number;
			this.crack = crack;
			this.burst = burst;
			this.leave = leave;
			this.end = end;
		}

		static Course of(InfernoThrow numbers) {
			return numbers.devil() ? DEVIL : numbers.dice() == 2 ? TWO : numbers.shown(0) == InfernoThrow.SIX ? SIX : LOW;
		}

		int dice() {
			return strikes.length;
		}

		/** When the last die lies. */
		double lies() {
			return falls[falls.length - 1];
		}

		/** When the camera goes back to the whole arena, where the second die falls out of the sky. */
		double call() {
			return dice() > 1 ? strikes[1] - 0.52 : Double.MAX_VALUE;
		}

		/** After the burst: the whole arena again. */
		double arena() {
			return burst + 0.10;
		}

		/** When a die can be seen first. */
		double seen(int die) {
			return die == 0 ? 0.0 : strikes[die] - 0.50;
		}

		/** Which camera films this moment. */
		int camera(double t) {
			if (t >= arena()) {
				return WIDE;
			}
			if (dice() > 1 && t >= call()) {
				return t < strikes[1] + 0.02 ? WIDE : t < stands[1] ? TABLE : t < falls[1] + 0.05 ? SECOND : TOP;
			}
			return t < STRIKE + 0.02 ? WIDE : t < EDGE ? TABLE : t < FALL + 0.05 ? FIRST : TOP;
		}

		/** When the camera that films this moment started. */
		double cut(double t) {
			int camera = camera(t);
			if (t >= arena()) {
				return arena();
			}
			int die = dice() > 1 && t >= call() ? 1 : 0;
			return switch (camera) {
				case WIDE -> die == 0 ? 0.0 : call();
				case TABLE -> strikes[die] + 0.02;
				case TOP -> falls[die] + 0.05;
				default -> stands[die];
			};
		}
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

	/** The time in the world of a die, {@code since} seconds after it struck: from then on it nearly stands still for a while. */
	static double slow(double since) {
		double brake = 0.09;
		double go = 0.28;
		return since - (1.0 - SLOW) * brake * smoothed(since / brake) + (1.06 - SLOW) * go * smoothed((since - 0.46) / go);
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

	/** One of the dice, from the sky to where it lies. */
	static final class Die {
		/** When it strikes first, in the film's time; its own time starts there. */
		private final double strikes;
		/** Whether its time slows down after that. */
		private final boolean slow;
		private final Hop[] hops;
		/** The poses at the touches: before each hop, and the last one, on its edge. */
		private final Pose[] touches;
		private final double[] times;
		private final java.util.function.DoubleFunction<Pose> ending;
		/** When it is on its edge, in the film's time. */
		private final double stands;

		private Die(double strikes, double stands, boolean slow, Hop[] hops, java.util.function.DoubleFunction<Pose> ending) {
			this.strikes = strikes;
			this.slow = slow;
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
			double stretch = world(stands) / wanted;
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

		/** Its own time at a moment of the film: 0 when it strikes. */
		double world(double t) {
			return slow ? slow(t - strikes) : t - strikes;
		}

		/** The pose at a moment of the film. */
		Pose at(double t) {
			if (t >= stands) {
				return ending.apply(t);
			}
			double w = world(t);
			if (w <= 0.0) {
				return falling(w);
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
				double low = strikes - 1.0;
				double high = stands + 1.0;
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

	/** The dice of a throw. */
	static Die[] dice(InfernoThrow numbers) {
		Course course = Course.of(numbers);
		Die[] dice = new Die[course.dice()];
		for (int i = 0; i < dice.length; i++) {
			dice[i] = die(numbers, course, i);
		}
		return dice;
	}

	private static Die die(InfernoThrow numbers, Course course, int die) {
		double stands = course.stands[die];
		double falls = course.falls[die];
		int shown = numbers.side(die);
		int nearly = numbers.nearly(die);
		boolean left = numbers.left(die);
		double to = left ? -1.0 : 1.0;
		return switch (die) {
			// The first one rolls in from the left.
			case 0 -> new Die(course.strikes[0], stands, true, new Hop[] {hop(0.44, 2.1, 1.4, 0.90, 0.32, 0.25), hop(0.32, 1.15, 0.8, 0.64, -0.28, -0.2), hop(0.22, 0.45, 0.3, 0.30, 0.2, 0.1)}, t -> {
				double turned = -26.0 - 15.0 * (1.0 - smooth((t - stands) / (falls - stands)));
				return leaning(-2.75, 0.25, left ? nearly : shown, left ? shown : nearly, turned, Math.toRadians(to * sway(FIRST_SWAY, t - stands, falls - stands)));
			});
			// The second one from behind, to the right of it.
			case 1 -> new Die(course.strikes[1], stands, true, new Hop[] {hop(0.44, -1.7, 2.6, 0.92, -0.3, -0.25), hop(0.32, -1.0, 1.6, 0.66, 0.3, 0.2), hop(0.22, -0.45, 0.8, 0.30, -0.2, 0.1)}, t -> {
				double turned = 24.0 + 16.0 * (1.0 - smooth((t - stands) / (falls - stands)));
				return leaning(1.55, 2.25, left ? nearly : shown, left ? shown : nearly, turned, Math.toRadians(to * sway(SECOND_SWAY, t - stands, falls - stands)));
			});
			// The third one does not wait: it comes down behind them on the right, rolls over once towards the camera and lies.
			default -> new Die(course.strikes[2], stands, false, new Hop[] {hop(0.26, -0.65, 1.50, 0.55, 0.25, 0.2), hop(0.16, -0.30, 0.70, 0.27, -0.2, -0.1)}, t -> {
				double u = Math.max(0.0, Math.min(1.0, (t - stands) / (falls - stands)));
				return leaning(4.00, -1.25, shown, nearly, -115.0, Math.toRadians(10.0 + 35.0 * u * u) - rock(t - falls));
			});
		};
	}

	/** How a die leans on its edge: when, how far towards the side it will fall to (degrees), how fast. For a second and a bit. */
	private static final double[][] FIRST_SWAY = {{0.0, -15, 95}, {0.20, 3, 70}, {0.46, 18, 0}, {0.70, 5, -78}, {0.92, -15, -40}, {1.03, -16, 30}, {1.20, 45, 560}};
	private static final double[][] SECOND_SWAY = {{0.0, 15, -95}, {0.26, -6, -70}, {0.60, -23, 0}, {0.82, -17, 52}, {1.02, -2, 90}, {1.16, 15, 170}, {1.28, 45, 330}};

	/**
	 * How far a die leans towards the side it will fall to, in degrees.
	 *
	 * @param since seconds since it stands on its edge
	 * @param lasts so long until it has fallen
	 */
	private static double sway(double[][] how, double since, double lasts) {
		if (since >= lasts) {
			return 45.0 - Math.toDegrees(rock(since - lasts));
		}
		double full = how[how.length - 1][0];
		double t = since * full / lasts;
		int i = 0;
		while (i < how.length - 2 && t >= how[i + 1][0]) {
			i++;
		}
		double[] a = how[i];
		double[] b = how[i + 1];
		double h = b[0] - a[0];
		double u = Math.max(0.0, Math.min(1.0, (t - a[0]) / h));
		double uu = u * u;
		double uuu = uu * u;
		double tremble = 0.9 * Math.sin(since * 21.0) * smooth((t - 0.26) / 0.2) * (1.0 - smooth((t - full + 0.42) / 0.2));
		return (2 * uuu - 3 * uu + 1) * a[1] + (uuu - 2 * uu + u) * h * a[2] + (3 * uu - 2 * uuu) * b[1] + (uuu - uu) * h * b[2] + tremble;
	}

	// ----- The camera -----

	/**
	 * Where the camera looks: at a die, but calmly. A die changes its speed with every bounce; a camera that does the same
	 * drags the whole set along in jerks.
	 */
	static final class Gaze {
		/** So many places a second are kept, and a place is the mean of this long before and after it, in seconds. */
		private static final int RATE = 120;
		private static final double CALM = 0.26;

		private final Course course;
		/** x and z of each die, for every place from its first strike on. */
		private final float[][] calm;

		Gaze(Course course, Die... dice) {
			this.course = course;
			this.calm = new float[dice.length * 2][];
			int reach = (int) Math.round(CALM * RATE);
			double[] weights = new double[reach * 2 + 1];
			double all = 0.0;
			for (int i = 0; i < weights.length; i++) {
				weights[i] = 1.0 + Math.cos(Math.PI * (i - reach) / (reach + 1.0));
				all += weights[i];
			}
			for (int die = 0; die < dice.length; die++) {
				int count = (int) Math.ceil((course.burst - course.strikes[die]) * RATE) + 1;
				double[] x = new double[count];
				double[] z = new double[count];
				for (int i = 0; i < count; i++) {
					Vector3d at = dice[die].at(course.strikes[die] + (double) i / RATE).at();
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
		 * The place on the floor below a die.
		 *
		 * @param out gets x and z
		 */
		void at(double t, int die, double[] out) {
			double place = Math.max(0.0, Math.min(calm[die * 2].length - 1.001, (t - course.strikes[die]) * RATE));
			int i = (int) place;
			double u = place - i;
			for (int k = 0; k < 2; k++) {
				float[] line = calm[die * 2 + k];
				out[k] = line[i] + (line[i + 1] - line[i]) * u;
			}
		}
	}
}
