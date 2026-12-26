package dev.rngdropfx.fx;

/**
 * The long Phoenix film as a function of time: where the phoenix is and how it holds itself, the camera and the light.
 * It is {@code film/phoenix/film.py} number by number, so the film in the game is the one of the drafts.
 *
 * <p>The singularity sits at the origin; its ring lies in the plane z = 0. The phoenix crosses the picture along x, the
 * camera looks from the side of negative y.
 *
 * <p>Two clocks: the finished film counts its seconds from its first black picture. The story stands still for
 * {@link #WAIT} of them in the dark, while one hears the cry; all times in here count without that, and
 * {@link #told} turns the one into the other.
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class PhoenixStory {
	/** The end of the story. */
	static final double END = 28.5;
	/** The music runs in steps of half a second; the turns of the story lie on them. */
	static final double PULL = 7.5;
	static final double OPEN = 8.5;
	static final double RING = 9.0;
	static final double NEAR = 11.0;
	static final double FALL = 13.0;
	static final double NOVA = 15.0;
	static final double BIRTH = 16.5;
	static final double WINGS = 18.5;
	static final double DROP = 20.5;
	static final double LEAVE = 26.5;
	/** Here the story stands still, for so long. */
	static final double HOLD = 1.0;
	static final double WAIT = 2.0;
	/** The wings strike in this time; with the third stroke the phoenix comes into the picture. */
	static final double BEAT = 0.75;
	static final double ENTER = 4.0;
	/** Before this moment there is nothing to be seen but black. */
	static final double DARK = 2.5;

	/** Where the pet hangs, and half the length of its edges. */
	static final double PET_Y = -0.95;
	static final double PET_Z = -0.22;
	static final double PET_HALF = 0.190;

	/** The picture is laid out for this shape; on a wider screen more is seen beside it. */
	static final double ASPECT = 16.0 / 9.0;

	/** The moments a camera or a light jumps at: an open shutter never reaches back over one of them. */
	private static final double[] CUTS = {0.0, 4.0, 7.0, NEAR, FALL, NOVA, BIRTH};

	private PhoenixStory() {
	}

	/** When a moment of the story is seen in the finished film. */
	static double shown(double t) {
		return t < HOLD ? t : t + WAIT;
	}

	/** Which moment of the story is seen after so many seconds of the finished film. */
	static double told(double second) {
		return second < HOLD ? second : Math.max(HOLD, second - WAIT);
	}

	// ----- Curves -----

	static double ramp(double t, double a, double b) {
		return Math.max(0.0, Math.min(1.0, (t - a) / (b - a)));
	}

	static double ss(double t, double a, double b) {
		double u = ramp(t, a, b);
		return u * u * (3.0 - 2.0 * u);
	}

	static double easeOut(double t, double a, double b) {
		double u = 1.0 - ramp(t, a, b);
		return 1.0 - u * u * u;
	}

	/** A bell around a moment that rises and falls at different speeds. */
	static double bump(double t, double at, double rise, double fall) {
		double x = (t - at) / (t < at ? rise : fall);
		return Math.exp(-x * x);
	}

	/** A smooth way through points: a time and its value, a time and its value and so on. */
	static double curve(double t, double... keys) {
		int last = keys.length / 2 - 1;
		if (t <= keys[0]) {
			return keys[1];
		}
		if (t >= keys[last * 2]) {
			return keys[last * 2 + 1];
		}
		int i = 0;
		while (t >= keys[(i + 1) * 2]) {
			i++;
		}
		double h = keys[(i + 1) * 2] - keys[i * 2];
		double u = (t - keys[i * 2]) / h;
		double u2 = u * u;
		double u3 = u2 * u;
		return (2.0 * u3 - 3.0 * u2 + 1.0) * keys[i * 2 + 1] + (u3 - 2.0 * u2 + u) * h * slope(i, last, keys) + (3.0 * u2 - 2.0 * u3) * keys[(i + 1) * 2 + 1]
				+ (u3 - u2) * h * slope(i + 1, last, keys);
	}

	private static double slope(int i, int last, double[] keys) {
		return i == 0 || i == last ? 0.0 : (keys[(i + 1) * 2 + 1] - keys[(i - 1) * 2 + 1]) / (keys[(i + 1) * 2] - keys[(i - 1) * 2]);
	}

	/** Where the wings are in their beat: down with force, up with less. */
	static double phase(double t) {
		double p = 2.0 * Math.PI * (t - ENTER) / BEAT + 3.379;
		return p + 0.32 * Math.sin(p + 0.6);
	}

	/** 1 when the wings strike down, 0 in between. */
	static double stroke(double t) {
		double most = 0.0;
		for (int i = -2; i < 5; i++) {
			most = Math.max(most, bump(t, ENTER + BEAT * i, 0.10, 0.24));
		}
		return most;
	}

	// ----- The phoenix -----

	/** Where the phoenix is and where it looks, how far it leans, and how much of it is built (2: all of it). */
	record Bird(double[] at, double[] forward, double bank, PhoenixModel.Pose pose, double grown) {
	}

	/** Once through the whole picture, from the left to the right, at one speed. Outside it hurries off. */
	static double[] crossing(double t) {
		double x = curve(t, 1.5, -11.0, 4.0, -3.95, 6.55, 3.05, 7.0, 4.9, 7.5, 8.6, 8.3, 16.0);
		return new double[] {x, 0.10 * Math.sin(x * 0.8), 0.16 + 0.10 * Math.sin(x * 0.9 + 0.8)};
	}

	/** The phoenix at a moment, or null while there is none. */
	static Bird bird(double t) {
		if (t >= 3.0 && t < 7.4) {
			return flying(t);
		}
		return t >= NOVA + 0.9 ? risen(t) : null;
	}

	private static Bird flying(double t) {
		double flap = phase(t);
		double[] at = crossing(t);
		double[] ahead = crossing(t + 0.01);
		double[] behind = crossing(t - 0.01);
		PhoenixModel.Pose pose = new PhoenixModel.Pose();
		pose.flap = flap;
		pose.time = t;
		pose.sweep = 0.50;
		pose.lift = 9.0;
		// Once it glances over.
		pose.yaw = -0.45 * bump(t, 5.45, 0.42, 0.42);
		// Every stroke lifts it a little.
		at[2] += 0.045 * Math.cos(flap);
		return new Bird(at, unit(ahead[0] - behind[0], ahead[1] - behind[1], ahead[2] - behind[2]), -0.12, pose, 2.0);
	}

	private static Bird risen(double t) {
		double grown = ramp(t, NOVA + 0.95, WINGS - 0.15);
		double up = ss(t, WINGS - 0.6, WINGS);
		double calm = ss(t, WINGS + 0.7, WINGS + 1.7);
		double breath = Math.sin((t - WINGS - 0.4) * 1.9) * calm;
		double go = t - LEAVE;
		// Upright the wings rise by turning towards the head: from hanging at its sides, in a wide bow, to the V of 4.3.
		double sweep = curve(t - WINGS, -2.6, 1.10, -1.2, 1.02, -0.55, 0.62, 0.0, -1.02, 0.45, -0.52, 1.0, -0.68, 1.6, -0.60) + 0.10 * breath;
		double lift = curve(t - WINGS, -2.6, -34.0, -0.9, -30.0, -0.3, -8.0, 0.0, 16.0, 0.45, -4.0, 1.0, 6.0) + 5.0 * breath;
		if (go > -0.8) {
			sweep = curve(go, -0.8, sweep, -0.12, -1.10, 0.14, 0.75, 0.7, 0.3);
			lift = curve(go, -0.8, lift, -0.12, 24.0, 0.14, -36.0, 0.7, 0.0);
		}
		PhoenixModel.Pose pose = new PhoenixModel.Pose();
		pose.time = t;
		pose.sweep = sweep;
		pose.lift = lift;
		pose.beat = 0.0;
		pose.trail = 1.0 - 0.7 * ss(go, -0.1, 0.5);
		pose.fan = 0.35 + 0.65 * up;
		pose.mouth = 0.95 * ss(t, WINGS - 0.05, WINGS + 0.12) * (1.0 - ss(t, WINGS + 1.0, WINGS + 1.25));
		pose.pitch = -1.12 + 0.42 * bump(t, WINGS + 0.33, 0.25, 0.5) + 0.06 * breath;
		double rise = 0.05 * Math.sin(t * 2.6) * ss(t, WINGS + 0.4, WINGS + 1.4);
		double[] at = {0.0, 0.0, 0.10 + rise - 0.16 * bump(t, WINGS - 0.3, 0.35, 0.14) + 0.24 * bump(t, WINGS + 0.18, 0.14, 0.5)};
		double tilt = Math.toRadians(62.0);
		if (go > -0.05) {
			double u = ramp(go, -0.05, 1.05);
			at[1] -= 1.2 * u;
			at[2] += 7.5 * Math.pow(u, 2.4);
			tilt = Math.toRadians(62.0 + 20.0 * ss(go, -0.05, 0.45));
		}
		return new Bird(at, new double[] {0.0, -Math.cos(tilt), Math.sin(tilt)}, 0.0, pose, grown < 1.0 ? grown * 1.02 : 2.0);
	}

	/** How much of the pet is there, 0 to 1 and a little more while it springs up. */
	static double pet(double t) {
		if (t <= DROP) {
			return 0.0;
		}
		return Math.max(0.0, Math.min(1.0, 1.0 - Math.exp(-7.0 * (t - DROP)) * Math.cos(11.0 * (t - DROP)))) * (1.0 - ss(t, LEAVE - 0.05, LEAVE + 0.3));
	}

	/** How far the pet has turned (radians): it comes out spinning and then sways, so that its face stays in sight. */
	static double petTurn(double t) {
		return 0.55 * Math.sin(1.25 * (t - DROP - 1.3)) + 10.0 * Math.exp(-3.0 * (t - DROP));
	}

	static double[] petPlace(double t) {
		return new double[] {0.0, PET_Y, PET_Z + 0.03 * Math.sin(t * 2.1)};
	}

	// ----- The camera -----

	/** Where the camera is and what it looks at, how much of the height it sees (degrees), and how far it leans (radians). */
	record Camera(double[] eye, double[] target, double fov, double roll) {
		/** The directions to the right, up and back from the camera, three numbers each. */
		double[] basis() {
			double[] back = unit(eye[0] - target[0], eye[1] - target[1], eye[2] - target[2]);
			double[] right = unit(-back[1], back[0], 0.0);
			double[] up = {back[1] * right[2] - back[2] * right[1], back[2] * right[0] - back[0] * right[2], back[0] * right[1] - back[1] * right[0]};
			double cos = Math.cos(roll);
			double sin = Math.sin(roll);
			double[] all = new double[9];
			for (int k = 0; k < 3; k++) {
				all[k] = right[k] * cos + up[k] * sin;
				all[3 + k] = up[k] * cos - right[k] * sin;
				all[6 + k] = back[k];
			}
			return all;
		}

		/** What it sees above its middle, as the tangent of the angle. */
		double tangent() {
			return Math.tan(Math.toRadians(fov) / 2.0);
		}

		/**
		 * Where a place is seen: to the right of the middle and above it in halves of the picture's height, and how far
		 * before the camera it is.
		 */
		double[] see(double x, double y, double z) {
			double[] b = basis();
			double dx = x - eye[0];
			double dy = y - eye[1];
			double dz = z - eye[2];
			double far = -(b[6] * dx + b[7] * dy + b[8] * dz);
			double k = 1.0 / (tangent() * Math.max(0.01, far));
			return new double[] {(b[0] * dx + b[1] * dy + b[2] * dz) * k, (b[3] * dx + b[4] * dy + b[5] * dz) * k, far};
		}

		double distance(double[] at) {
			return Math.sqrt((at[0] - eye[0]) * (at[0] - eye[0]) + (at[1] - eye[1]) * (at[1] - eye[1]) + (at[2] - eye[2]) * (at[2] - eye[2]));
		}
	}

	private static double[] around(double down, double turn, double far, double x, double y, double z) {
		double a = Math.toRadians(turn);
		double b = Math.toRadians(down);
		return new double[] {x + far * Math.sin(a) * Math.cos(b), y - far * Math.cos(a) * Math.cos(b), z + far * Math.sin(b)};
	}

	private static void shake(double[] eye, double t, double much) {
		eye[0] += much * 0.6 * (Math.sin(t * 31.3) + 0.6 * Math.sin(t * 53.7 + 1.3));
		eye[1] += much * 0.6 * Math.sin(t * 27.1 + 2.1);
		eye[2] += much * 0.6 * (Math.sin(t * 37.9 + 0.7) + 0.6 * Math.sin(t * 61.1));
	}

	static Camera camera(double t) {
		if (t < 7.0) {
			// Beside the way and a little below; it rises, turns after the phoenix and settles.
			double rest = 1.0 - ss(t, 6.0, 7.0);
			double[] middle = {curve(t, 2.5, -0.45, 4.0, -0.40, 5.4, 0.10, 7.0, 0.0), 0.0, 0.10 * rest};
			double down = curve(t, 2.5, -20.0, 4.0, -18.0, 5.4, -9.0, 7.0, 6.0);
			double turn = curve(t, 2.5, -13.0, 4.0, -11.0, 5.4, 4.0, 6.5, 27.0, 7.0, 30.0);
			double far = curve(t, 2.5, 4.9, 4.0, 4.8, 5.4, 4.5, 7.0, 5.4);
			return new Camera(around(down, turn, far, middle[0], middle[1], middle[2]), middle, 40.0, 0.02 * Math.sin(t * 0.9) * rest);
		}
		if (t < 11.0) {
			return new Camera(around(curve(t, 7.0, 6.0, 8.4, 26.0, 9.6, 24.0, 11.0, 12.0), curve(t, 7.0, 30.0, 8.6, 14.0, 11.0, -16.0),
					curve(t, 7.0, 5.4, 8.6, 7.2, 11.0, 6.3), 0.0, 0.0, 0.0), new double[3], 40.0, 0.0);
		}
		if (t < 13.0) {
			double[] eye = around(curve(t, 11.0, 7.0, 13.0, 4.2), curve(t, 11.0, 62.0, 13.0, 84.0), curve(t, 11.0, 4.7, 13.0, 3.9), 0.0, 0.0, 0.0);
			double u = ramp(t, 11.4, 13.0);
			shake(eye, t, 0.004 + 0.018 * u * u);
			return new Camera(eye, new double[3], 52.0, 0.10);
		}
		if (t < 15.0) {
			double[] eye = around(curve(t, 13.0, 15.0, 15.0, 9.0), curve(t, 13.0, -20.0, 15.0, -10.0), curve(t, 13.0, 7.4, 13.8, 6.4, 15.0, 5.6), 0.0, 0.0, 0.0);
			shake(eye, t, 0.03 * bump(t, 13.75, 0.4, 0.06));
			return new Camera(eye, new double[3], 40.0, 0.0);
		}
		if (t < BIRTH) {
			double[] eye = around(curve(t, 15.0, 8.0, 16.6, -8.0), curve(t, 15.0, -8.0, 16.6, -34.0), 5.4 + 3.4 * easeOut(t, 15.0, 16.4), 0.0, 0.0, 0.0);
			shake(eye, t, 0.14 * Math.exp(-(t - 15.0) * 3.2));
			return new Camera(eye, new double[3], 44.0, 0.0);
		}
		if (t < 20.2) {
			double turn = curve(t, 16.5, -58.0, 18.2, -30.0, 18.9, -10.0, 20.2, 0.0);
			double down = curve(t, 16.5, -20.0, 18.2, -14.0, 18.9, -4.0, 20.2, 1.0);
			double far = curve(t, 16.5, 2.35, 17.4, 2.45, 18.2, 3.05, 18.45, 3.5, 18.95, 4.7, 20.0, 4.5);
			double[] at = {0.0, 0.0, curve(t, 16.5, 0.14, 17.5, 0.10, 18.3, 0.12, 19.0, -0.02, 20.2, -0.42)};
			double[] eye = around(down, turn, far, at[0], at[1], at[2]);
			shake(eye, t, 0.05 * bump(t, WINGS, 0.05, 0.25));
			return new Camera(eye, at, 42.0, 0.0);
		}
		double follow = ramp(t, LEAVE, LEAVE + 1.2);
		return new Camera(around(1.0 + 1.5 * Math.sin(t * 0.5), 5.5 * Math.sin((t - 20.0) * 0.55), curve(t, 20.0, 4.5, 26.3, 4.15, 28.0, 4.9), 0.0, 0.0, -0.42),
				new double[] {0.0, 0.0, -0.42 + 1.2 * follow * follow}, 42.0, 0.0);
	}

	/**
	 * How long the shutter stays open, for a film of thirty pictures a second; 0 while nothing moves fast.
	 */
	static double shutter(double t) {
		double fast = Math.max(t < 7.0 ? ss(t, 6.55, 6.8) : 0.0, Math.max(bump(t, WINGS, 0.08, 0.2), bump(t, LEAVE + 0.3, 0.25, 0.5)));
		return fast > 0.12 ? 0.028 * fast : 0.0;
	}

	/** The last cut before a moment. */
	static double cut(double t) {
		double last = 0.0;
		for (double cut : CUTS) {
			if (cut <= t + 1.0E-6) {
				last = cut;
			}
		}
		return last;
	}

	// ----- The light -----

	/** What the camera and the laboratory do with a moment. Places are shares of a picture of {@link #ASPECT}, from the left and from below. */
	static final class Look {
		/** At most so many soft lights at a time. */
		static final int GLOWS = 6;

		/** Where the light of the lamp and of the fire behind comes from, and their colours; the light from below. */
		final float[] keyWay = {0.35F, -0.50F, 0.80F};
		final float[] key = {0.60F, 0.56F, 0.50F};
		final float[] rimWay = {0.2F, 0.9F, 0.35F};
		final float[] rim = {0.55F, 0.22F, 0.06F};
		final float[] low = {0.32F, 0.05F, 0.02F};
		float glow = 0.62F;
		/** The flames around the phoenix: how strong, where they go on the picture (radians against the clock from the right) and how far. */
		float aura = 1.0F;
		float auraWay;
		float auraReach = 0.30F;
		/** The hole: its radius, how bright its ring, how white and how bright its beams. */
		float hole;
		float ring;
		float ringWhite;
		float beams;
		/** The cloud of the explosion: its radius and its light. */
		float cloud;
		float light;
		/** Soft lights behind everything: where on the picture (shares from the left and from below), how wide and high, colour and strength. */
		final float[][] glows = new float[GLOWS][];
		int lights;
		float bloom = 0.36F;
		float shafts;
		float shaftX = 0.5F;
		float shaftY = 0.5F;
		float shaftClear = 0.85F;
		float flare = 0.35F;
		float shockX = 0.5F;
		float shockY = 0.5F;
		float shockRadius;
		float shock;
		float exposure;
		float white;
		float black;
		/** How far away from its place a box starts, and how white hot the phoenix is. */
		float scatter = 0.65F;
		float heat;

		private void glow(double x, double y, double wide, double high, double r, double g, double b, double strength) {
			if (strength > 0.002 && lights < GLOWS) {
				glows[lights++] = new float[] {(float) x, (float) y, (float) wide, (float) high, (float) (r * strength), (float) (g * strength), (float) (b * strength)};
			}
		}

		/** The glow from below, as in 4.3. */
		private void low(double strength) {
			glow(0.5, -0.12, 1.0, 0.62, 0.30, 0.045, 0.02, strength);
		}

		private void shock(double y, double radius, double strength) {
			shockY = (float) y;
			shockRadius = (float) radius;
			shock = (float) strength;
		}
	}

	static Look look(double t) {
		Look k = new Look();
		if (t < 7.0) {
			before(k, t);
		} else if (t < 13.0) {
			singularity(k, t);
		} else if (t < 15.0) {
			collapse(k, t);
		} else {
			rebirth(k, t);
		}
		Bird bird = bird(t);
		if (bird != null) {
			// Against the flight, and always a little upwards.
			Bird was = bird(t - 0.02);
			Camera camera = camera(t);
			double[] b = camera.basis();
			double vx = 0.0;
			double vy = 0.0;
			for (int i = 0; was != null && i < 3; i++) {
				double v = (bird.at()[i] - was.at()[i]) / 0.02;
				vx += b[i] * v;
				vy += b[3 + i] * v;
			}
			k.auraWay = (float) Math.atan2(-vy + 1.6, -vx);
			double[] at = bird.at();
			double size = 1.0 / (2.0 * camera.tangent() * Math.max(0.5, camera.see(at[0], at[1], at[2])[2]));
			k.auraReach = (float) Math.max(0.015, Math.min(0.34, 0.40 * size * (0.75 + 0.05 * Math.min(Math.hypot(vx, vy), 8.0))));
		}
		return k;
	}

	private static void before(Look k, double t) {
		// Black until the light of the phoenix reaches the edge of the picture; it swells with every stroke.
		k.low(0.75 * ss(t, 3.4, 5.0));
		Bird bird = bird(t);
		if (bird != null) {
			double[] at = bird.at();
			Camera camera = camera(t);
			double[] seen = camera.see(at[0], at[1], at[2]);
			double r = Math.min(1.5, 2.6 / Math.max(0.6, camera.distance(at)));
			boolean ahead = seen[2] > 0.01;
			k.glow(ahead ? seen[0] / ASPECT * 0.5 + 0.5 : 0.5, ahead ? seen[1] * 0.5 + 0.5 : 0.5, r, r, 0.42, 0.15, 0.03, (0.44 + 0.20 * stroke(t)) * ss(t, 3.0, 3.6));
		}
		k.aura = 0.85F;
		k.flare = 0.4F;
		// Not even the grain of the film.
		k.black = (float) (1.0 - ss(t, DARK, 3.1));
	}

	private static void singularity(Look k, double t) {
		k.low(0.75 * (1.0 - ss(t, 7.2, 8.6)));
		double size = 0.0;
		if (t > OPEN) {
			double u = t - OPEN;
			size = 0.27 * (1.0 - Math.exp(-4.2 * u) * Math.cos(7.5 * u)) * (1.0 + 0.20 * ss(t, 11.0, 13.0)) * (1.0 + 0.012 * Math.sin(t * 23.0));
		}
		// The ring catches fire at one stroke.
		double fire = bump(t, RING + 0.05, 0.03, 0.26);
		if (size > 0.004) {
			k.hole = (float) size;
			k.ring = (float) ((1.0 - Math.exp(-9.0 * Math.max(0.0, t - RING + 0.015))) * (1.0 + 0.5 * fire));
			k.ringWhite = (float) (0.55 * fire + 0.10 * ss(t, 9.5, 11.0) + 0.75 * Math.pow(ramp(t, 11.2, 13.0), 1.5));
			k.beams = (float) (ss(t, 11.05, 12.2) * 0.95);
		}
		if (t > 7.4 && t < 9.2) {
			double g = 0.5 * bump(t, OPEN, 0.5, 0.25);
			k.glow(0.5, 0.5, 0.7, 0.7, 0.55, 0.16, 0.03, g);
			k.glow(0.5, 0.5, 0.10, 0.10, 1.0, 0.75, 0.4, g * 1.6);
			if (t > OPEN) {
				k.glow(0.5, 0.5, 1.2, 0.9, 0.62, 0.17, 0.035, 0.75 * fire);
			}
		}
		k.bloom = (float) (0.42 + 0.2 * ramp(t, 11.5, 13.0) + 0.35 * (t > OPEN ? fire : 0.0));
		k.flare = 0.5F;
		if (t > RING && t < RING + 0.9) {
			double u = ramp(t, RING, RING + 0.9);
			k.shock(0.5, 1.5 * u, 0.8 * (1.0 - u));
		}
	}

	private static void collapse(Look k, double t) {
		double u = ramp(t, 13.0, 13.82);
		double size = 0.33 * (1.0 - Math.pow(u, 2.6));
		if (size > 0.01) {
			k.hole = (float) size;
			k.ring = 1.0F;
			k.ringWhite = (float) (0.75 + 0.6 * u);
			k.beams = (float) (0.9 * Math.sqrt(1.0 - u));
		}
		k.bloom = 0.55F;
		// One last flash; then silence, in which a heart begins to beat.
		double g = bump(t, 13.84, 0.22, 0.10) * 1.3;
		double beat = bump(t, 14.0, 0.04, 0.16) + bump(t, 14.5, 0.04, 0.16);
		double dot = ss(t, 13.7, 13.84) * (0.35 + 0.65 * beat);
		k.glow(0.5, 0.5, 1.1, 1.1, 1.0, 0.45, 0.13, 0.75 * g);
		k.glow(0.5, 0.5, 0.55 * dot + 0.02, 0.55 * dot + 0.02, 0.8, 0.30, 0.07, 0.8 * dot);
		k.glow(0.5, 0.5, 0.05, 0.05, 1.0, 0.96, 0.86, 2.5 * dot);
		if (u > 0.02 && u < 1.0) {
			k.shock(0.5, 1.1 * (1.0 - u), 0.7 * u);
		}
		k.flare = (float) (0.5 + 1.0 * bump(t, 13.84, 0.1, 0.12));
	}

	private static void rebirth(Look k, double t) {
		double age = t - NOVA;
		k.cloud = (float) (0.35 + 2.7 * (1.0 - Math.exp(-1.5 * age)));
		k.light = (float) (Math.exp(-0.95 * age) * (1.0 - ss(t, 17.4, 18.4)));
		k.white = (float) (1.25 * Math.exp(-age * 7.5) + 0.30 * bump(t, WINGS, 0.04, 0.12));
		if (t < 15.9) {
			double u = ramp(t, NOVA, 15.9);
			k.shock(0.5, 2.0 * u, 1.0 - u);
		} else if (t > WINGS && t < WINGS + 0.75) {
			double u = ramp(t, WINGS, WINGS + 0.75);
			k.shock(0.52, 0.42 + 1.5 * u, 0.8 * (1.0 - u));
		}
		k.bloom = (float) (0.50 - 0.18 * ss(t, 16.0, 17.0));
		k.heat = (float) (0.75 * (1.0 - ss(t, 16.6, 18.5)) + 0.5 * bump(t, WINGS, 0.06, 0.25));
		k.flare = 0.6F;
		double warm = ss(t, 16.2, 18.4);
		double out = 1.0 - ss(t, LEAVE + 0.1, LEAVE + 1.1);
		double pulse = 1.0 + 0.06 * Math.sin(t * 3.1);
		double burst = 1.1 * bump(t, WINGS + 0.02, 0.05, 0.30);
		k.glow(0.5, 0.60, 1.05 * pulse, 0.95 * pulse, 0.46, 0.105, 0.022, (0.55 * warm + burst) * out);
		k.glow(0.5, 0.62, 0.42 * pulse, 0.42 * pulse, 0.80, 0.30 - 0.12 * Math.min(1.0, burst), 0.07 - 0.03 * Math.min(1.0, burst), (0.30 * warm + 0.42 * burst) * out);
		k.low(0.8 * warm * out);
		set(k.rimWay, 0.0F, 0.85F, 0.5F);
		set(k.rim, 0.95F, 0.42F, 0.12F);
		set(k.keyWay, 0.30F, -0.75F, 0.62F);
		set(k.key, 0.46F, 0.42F, 0.36F);
		set(k.low, 0.42F, 0.10F, 0.03F);
		k.glow = 0.46F;
		k.scatter = 2.7F;
		k.shafts = (float) (0.55 * ss(t, WINGS - 0.05, WINGS + 0.2) * (1.0 - 0.45 * ss(t, 19.2, 20.4)) * out);
		k.shaftY = 0.58F;
		k.shaftClear = 0.75F;
		k.aura = (float) (0.9 * ss(t, 16.6, 18.2));
		// The flash burns the film out to its corners.
		k.exposure = (float) (0.05 + 1.1 * Math.exp(-age * 11.0));
	}

	private static void set(float[] to, float x, float y, float z) {
		to[0] = x;
		to[1] = y;
		to[2] = z;
	}

	static double[] unit(double x, double y, double z) {
		double long_ = Math.max(1.0E-9, Math.sqrt(x * x + y * y + z * z));
		return new double[] {x / long_, y / long_, z / long_};
	}

	/**
	 * Puts the phoenix into the world: its directions forward, left and up, three numbers each.
	 */
	static double[] stand(Bird bird) {
		double[] f = bird.forward();
		// Up is up, unless it flies straight there.
		double[] up = Math.abs(f[2]) < 0.95 ? new double[] {0.0, 0.0, 1.0} : new double[] {0.0, 1.0, 0.0};
		double[] left = unit(up[1] * f[2] - up[2] * f[1], up[2] * f[0] - up[0] * f[2], up[0] * f[1] - up[1] * f[0]);
		double[] top = {f[1] * left[2] - f[2] * left[1], f[2] * left[0] - f[0] * left[2], f[0] * left[1] - f[1] * left[0]};
		double cos = Math.cos(bird.bank());
		double sin = Math.sin(bird.bank());
		double[] all = new double[9];
		for (int k = 0; k < 3; k++) {
			all[k] = f[k];
			all[3 + k] = left[k] * cos + top[k] * sin;
			all[6 + k] = top[k] * cos - left[k] * sin;
		}
		return all;
	}
}
