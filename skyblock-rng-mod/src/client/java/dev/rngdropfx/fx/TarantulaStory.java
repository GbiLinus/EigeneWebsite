package dev.rngdropfx.fx;

import static dev.rngdropfx.fx.PhoenixStory.bump;
import static dev.rngdropfx.fx.PhoenixStory.curve;
import static dev.rngdropfx.fx.PhoenixStory.easeOut;
import static dev.rngdropfx.fx.PhoenixStory.ramp;
import static dev.rngdropfx.fx.PhoenixStory.ss;

/**
 * The story of the Tarantula film: what happens when, where everyone is, how the camera sees it and how it is lit.
 *
 * <p>In a dark cave red eyes open. Something moves before the light above, and the spider comes down on her thread. The
 * player jumps at her; one blow, and she curls up and falls. On the rest of her thread hangs a cocoon. It glows, it
 * kicks, its bands tear one after the other, and out of the last ones bursts the drop.
 *
 * <p>Everything is a function of the seconds of the film, plain arithmetic without Minecraft classes.
 */
final class TarantulaStory {
	/** The moments of the film, in seconds. */
	static final double SHADOW = 2.9;
	static final double DESCENT = 4.4;
	static final double BLOW = 6.6;
	static final double CLOSE = 7.06;
	static final double HIT = 7.30;
	static final double BEHIND = 7.66;
	static final double SNAP = 9.15;
	static final double FALLEN = 9.62;
	static final double COCOON = 10.1;
	static final double CLOSER = 11.35;
	static final double BURST = 13.2;
	static final double NAME = 13.75;
	static final double LEAVE = 17.9;
	static final double END = 19.2;
	/** When the outer bands of the cocoon tear, faster and faster. */
	static final double[] TEARS = {11.85, 12.22, 12.48, 12.67, 12.81, 12.91, 12.99, 13.06, 13.12};

	/** The picture jumps at these moments: an open shutter never reaches back over one of them. */
	private static final double[] CUTS = {0.0, SHADOW, DESCENT, BLOW, CLOSE, BEHIND, COCOON, CLOSER, BURST};

	/** How far to the side she falls: from the front, the cocoon must not cover her. */
	private static final double ASIDE = 0.40;
	/** How far the burst throws the player back, out of the way of the drop's name. */
	private static final double[] PUSHED = {-1.60, -0.50};

	/** Where the spider hangs before the player, and where the cocoon hangs. */
	static final double[] HANGS = {0.15, 0.85, 3.30};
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

	/** The seconds that pass in the cave: around the blow they pass slowly, and for a moment they stand still. */
	static double clock(double t) {
		return t - 0.80 * (ramp(t, 7.05, 7.62) * 0.57) - 0.19 * (ramp(t, HIT, HIT + 0.10) * 0.10);
	}

	/** The last cut before a moment. */
	static double cut(double t) {
		double last = 0.0;
		for (double cut : CUTS) {
			if (cut <= t) {
				last = cut;
			}
		}
		return last;
	}

	// ----- The player -----

	/** Where the player stands, how high its feet are, where it looks (0: into the cave), and its pose. */
	record Hero(double x, double y, double z, double facing, double[] pose, double shine) {
	}

	static Hero hero(double t) {
		double breath = 1.2 * Math.sin(t * 2.6);
		if (t < DESCENT) {
			double[] pose = TarantulaHero.between(TarantulaHero.STAND, TarantulaHero.LOOK_UP, ss(t, 3.35, 3.95));
			pose[TarantulaHero.HEAD_TURN] += curve(t, 0.0, 0.0, 0.7, 4.0, 1.15, 34.0, 1.7, 30.0, 2.15, -34.0, 2.7, -28.0, 3.2, 0.0);
			pose[TarantulaHero.LEAN] += breath;
			return new Hero(-0.80, -3.90, 0.0, 0.0, pose, 0.12);
		}
		if (t < BLOW) {
			double low = ss(t, 6.05, 6.5);
			double[] pose = TarantulaHero.between(TarantulaHero.LOOK_UP, TarantulaHero.READY, low);
			pose[TarantulaHero.HEAD_UP] += 8.0 * bump(t, 4.95, 0.12, 0.3) * (1.0 - low);
			pose[TarantulaHero.LEAN] += breath - 7.0 * bump(t, 5.12, 0.08, 0.35);
			return new Hero(-0.80, -3.90 - 0.35 * ss(t, 5.05, 5.45), 0.0, 0.0, pose, 0.12 + 0.55 * ss(t, 6.0, 6.5));
		}
		if (t < COCOON) {
			return blow(t);
		}
		if (t < BURST) {
			double[] pose = TarantulaHero.WATCH.clone();
			pose[TarantulaHero.LEAN] += breath;
			pose[TarantulaHero.HEAD_UP] -= 8.0 * ss(t, COCOON, 11.3);
			// The nearer it comes to bursting, the more the player braces for it.
			pose[TarantulaHero.LEAN] -= 5.0 * torn(t);
			return new Hero(-2.55, 1.05, 0.0, Math.PI + 0.66, pose, 0.10);
		}
		return after(t, breath);
	}

	/**
	 * The burst throws the player back a few steps, one arm before the eyes. Then the player looks at what hangs there,
	 * and lifts the sword to it. In the end the eyes are back, and the player turns around to them.
	 */
	private static Hero after(double t, double breath) {
		double pushed = easeOut(t, BURST, BURST + 0.62);
		double[] pose = TarantulaHero.between(TarantulaHero.WATCH, TarantulaHero.DAZZLED, ss(t, BURST - 0.02, BURST + 0.12) * (1.0 - ss(t, BURST + 0.62, BURST + 1.35)));
		// The feet catch up in three short steps.
		double steps = ss(t, BURST + 0.05, BURST + 0.15) * (1.0 - ss(t, BURST + 0.55, BURST + 0.72));
		double swing = Math.sin((t - BURST) * 19.0) * steps;
		pose[TarantulaHero.LEG] += 24.0 * swing;
		pose[TarantulaHero.LEG + 2] += 20.0 * Math.max(0.0, -swing);
		pose[TarantulaHero.LEFT_LEG] -= 24.0 * swing;
		pose[TarantulaHero.LEFT_LEG + 2] += 20.0 * Math.max(0.0, swing);
		double up = ss(t, 15.05, 15.65) * (1.0 - ss(t, 16.85, 17.5));
		pose = TarantulaHero.between(pose, TarantulaHero.SALUTE, up);
		pose[TarantulaHero.LEAN] += breath;
		double back = ss(t, LEAVE + 0.30, LEAVE + 0.62);
		pose = TarantulaHero.between(pose, TarantulaHero.READY, back);
		return new Hero(-2.55 + PUSHED[0] * pushed, 1.05 + PUSHED[1] * pushed, 0.0, Math.PI + 0.66 + 0.22 * pushed - 1.35 * back, pose, 0.10 + 0.45 * up + 0.5 * back);
	}

	private static Hero blow(double t) {
		double off = 6.80;
		double down = 7.98;
		double u = ramp(t, off, down);
		// Around the blow everything is slow: the way through the air is stretched there.
		double way = curve(u, 0.0, 0.0, 0.24, 0.34, 0.50, 0.52, 0.72, 0.68, 1.0, 1.0);
		double x = -0.80 + 1.90 * ss(way, 0.0, 0.5);
		double y = -4.25 + 7.15 * way + 0.75 * easeOut(t, down, down + 0.75);
		double z = 9.6 * way * (1.0 - way);
		double[] pose;
		if (t < 7.02) {
			pose = TarantulaHero.between(TarantulaHero.READY, TarantulaHero.LEAP, ss(t, 6.70, 7.02));
			double crouch = bump(t, 6.74, 0.10, 0.07);
			pose[TarantulaHero.LEAN] += 14.0 * crouch;
		} else if (t < 7.62) {
			// Late, and then at once.
			double through = ramp(t, 7.14, 7.44);
			pose = TarantulaHero.between(TarantulaHero.LEAP, TarantulaHero.SLASH, through * through * (3.0 - 2.0 * through));
		} else {
			pose = TarantulaHero.between(TarantulaHero.SLASH, TarantulaHero.LAND, ss(t, 7.62, down + 0.06));
			pose[TarantulaHero.LEAN] += 9.0 * bump(t, down + 0.08, 0.05, 0.25);
		}
		pose[TarantulaHero.LEAN] += 1.4 * Math.sin(t * 3.1) * ramp(t, down + 0.5, down + 1.0);
		return new Hero(x, y, z, 0.0, pose, 0.7 + 1.1 * bump(t, HIT, 0.18, 0.35) - 0.55 * ss(t, 7.7, 8.6));
	}

	// ----- The spider -----

	/** Where the spider is, how she is turned, and how she holds herself. */
	static final class Spider {
		final double[] at = new double[3];
		/** How far her head points down (0: level, 90: straight down), her turn around her thread and her roll, in degrees. */
		double down;
		double turn;
		double roll;
		final TarantulaSpider.Pose pose = new TarantulaSpider.Pose();
		/** Whether her thread still holds her. */
		boolean hangs = true;
		/** The glowing cut: 0 there is none, 1 it has just been made. */
		double wound;
	}

	/** When each pair of her eyes lights up. */
	private static final double[] AWAKE = {5.62, 5.74, 5.48, 5.36};

	static Spider spider(double t) {
		if (t < SHADOW || t >= BURST) {
			return null;
		}
		Spider s = new Spider();
		TarantulaSpider.Pose p = s.pose;
		p.time = clock(t);
		if (t < DESCENT) {
			// Only her shadow is seen: she creeps over the hole in the ceiling.
			double u = ramp(t, SHADOW, DESCENT);
			set(s.at, -7.2 + 4.3 * easeOut(t, SHADOW - 0.3, DESCENT), 1.45 - 0.9 * u, 9.6);
			s.down = 4.0;
			s.turn = 78.0 - 14.0 * u;
			p.threat = 0.5 * ss(t, 3.7, 4.3);
			p.time = t * 2.2;
			return s;
		}
		double free = 4.52;
		double caught = 5.10;
		double fall = ramp(t, free, caught);
		double after = Math.max(0.0, t - caught);
		double spring = t < caught ? 9.4 * (1.0 - fall * fall) : -1.10 * Math.exp(-3.0 * after) * Math.sin(9.5 * after);
		double calm = 1.0 - ss(t, BLOW, HIT);
		set(s.at, HANGS[0] + 0.05 * Math.sin(t * 1.7) * calm, HANGS[1] + 0.05 * Math.sin(t * 1.3 + 1.0) * calm, HANGS[2] + spring);
		s.down = 54.0 - 14.0 * ss(t, 5.7, 6.2);
		s.turn = 3.0 * Math.sin(t * 1.1) * calm + 26.0 * Math.exp(-2.2 * after) * Math.sin(3.4 * after);
		p.drag = 46.0 * fall * (t < caught ? 1.0 : Math.exp(-7.0 * after) * Math.cos(12.0 * after));
		for (int i = 0; i < 4; i++) {
			double on = ss(t, AWAKE[i], AWAKE[i] + 0.10);
			p.eyes[i] = on * (1.0 + 1.2 * bump(t, AWAKE[i] + 0.06, 0.05, 0.16));
		}
		p.mark = 0.10 + 0.90 * ss(t, 5.3, 5.8);
		p.threat = ss(t, 5.72, 6.08);
		p.mouth = ss(t, 5.86, 6.05) * (0.86 + 0.14 * Math.sin(t * 24.0));
		if (t >= 6.35) {
			struck(s, p, t);
		}
		return s;
	}

	private static void struck(Spider s, TarantulaSpider.Pose p, double t) {
		// She draws back and then lunges into the blow.
		double back = bump(t, 6.62, 0.16, 0.16);
		double lunge = ss(t, 6.72, HIT);
		double thrown = easeOut(t, HIT + 0.02, 8.6);
		s.at[0] += -0.05 * lunge - 0.15 * thrown;
		s.at[1] += 0.30 * back - 1.30 * lunge + 1.25 * thrown;
		s.at[2] += 0.20 * back - 0.62 * lunge + 0.35 * thrown;
		s.down += -10.0 * lunge + 22.0 * thrown;
		p.mouth = Math.max(p.mouth * (1.0 - ss(t, HIT, HIT + 0.3)), 0.0);
		double limp = ss(t, HIT, HIT + 0.35);
		p.threat *= 1.0 - limp;
		p.limp = limp;
		p.alive = 1.0 - 0.85 * limp;
		s.wound = t < HIT ? 0.0 : Math.exp(-1.1 * (t - HIT));
		// The blow turns her around her thread, so that she looks after the one who struck her.
		s.turn += 158.0 * easeOut(t, HIT + 0.03, 8.9) + 5.0 * Math.sin((t - HIT) * 2.0) * thrown;
		if (t > HIT) {
			// Her eyes go out one after the other, not without a flicker.
			for (int i = 0; i < 4; i++) {
				double out = 8.30 + 0.13 * i;
				double flicker = t > HIT + 0.05 && t < out ? 0.55 + 0.45 * Math.signum(Math.sin(t * (31.0 + 9.0 * i))) * bump(t, out, 0.35, 0.1) : 1.0;
				p.eyes[i] = (1.0 - ss(t, out, out + 0.12)) * flicker * 0.9;
			}
			p.mark = 1.0 - 0.94 * ss(t, 8.35, 9.0);
		}
		if (t > 8.5) {
			// The legs of a dead spider curl up, one a little after the other.
			p.curl = 0.0;
			for (int leg = 0; leg < 8; leg++) {
				double start = 8.52 + 0.055 * ((leg * 5) % 8);
				p.ahead[leg] = easeOut(t, start, start + 0.52);
			}
			p.limp = 1.0 - ss(t, 8.52, 9.0);
			p.alive = 0.0;
		}
		if (t > SNAP) {
			fallen(s, t);
		}
	}

	/** Her thread tears, she falls, bounces once and stays where she is. */
	private static void fallen(Spider s, double t) {
		s.hangs = false;
		double[] from = {s.at[0], s.at[1], s.at[2]};
		double low = 0.46;
		double u = ramp(t, SNAP, FALLEN);
		double z = from[2] + (low - from[2]) * u * u;
		double after = Math.max(0.0, t - FALLEN);
		if (after > 0.0) {
			z = low + (after < 0.30 ? 1.35 * after * (0.30 - after) * 4.0 : after < 0.44 ? 0.5 * (after - 0.30) * (0.44 - after) * 4.0 : 0.0);
		}
		set(s.at, from[0] + ASIDE * easeOut(t, SNAP, FALLEN + 0.45), from[1] - 0.10 * u, z);
		// She lands on her back.
		s.down += 74.0 * u + 46.0 * easeOut(t, FALLEN, FALLEN + 0.3);
		s.roll = 12.0 * easeOut(t, SNAP + 0.1, FALLEN + 0.3);
		s.turn -= 44.0 * easeOut(t, SNAP, FALLEN + 0.35);
		s.wound = 0.0;
		s.pose.bend = 12.0 * (1.0 - ss(t, SNAP, FALLEN + 0.2));
		s.pose.dead = ss(t, SNAP + 0.15, FALLEN + 0.25);
	}

	// ----- The cocoon -----

	/** The kicks from inside: when, from where around it, how high, how far. */
	private static final double[][] KICKS = {{11.50, -1.35, 0.15, 0.10}, {11.83, -2.20, -0.25, 0.13}, {12.20, -0.80, 0.30, 0.15}, {12.46, -1.70, -0.10, 0.15}, {12.66, -2.50, 0.2, 0.16},
			{12.82, -1.20, -0.3, 0.17}, {12.96, -1.90, 0.1, 0.18}, {13.08, -1.0, 0.0, 0.20}};

	/** How much of the bands has torn, 0 to 1. */
	static double torn(double t) {
		double sum = 0.0;
		for (double tear : TEARS) {
			sum += ss(t, tear, tear + 0.08);
		}
		return sum / TEARS.length;
	}

	/** The heart that beats in it: slow, then faster. */
	static double beat(double t) {
		double sum = 0.0;
		double at = 10.45;
		double step = 0.62;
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
		for (int i = 0; i < TarantulaCocoon.OUTER; i++) {
			s.torn[i] = t - TEARS[i];
		}
		s.burst = t - BURST;
		s.light = 0.30 + 0.35 * beat(t) + 0.7 * torn(t);
		for (double[] kick : KICKS) {
			double much = kick[3] * bump(t, kick[0], 0.045, 0.10);
			if (much > s.kick) {
				s.kick = much;
				s.kickAngle = kick[1];
				s.kickHigh = kick[2];
			}
		}
		return s;
	}

	/** Where the cocoon hangs, and how it is turned: it comes down softly, sways, and jerks when something kicks. */
	static double[] cocoonPlace(double t) {
		double u = t - COCOON;
		double down = 4.6 * Math.exp(-4.0 * u) * (1.0 + 4.0 * u) + 0.10 * Math.sin(u * 5.0) * Math.exp(-1.0 * u);
		double jerk = 0.0;
		for (double[] kick : KICKS) {
			double after = t - kick[0];
			if (after > 0.0) {
				jerk += kick[3] * Math.exp(-5.0 * after) * Math.sin(after * 21.0);
			}
		}
		double tremble = 0.012 * ss(t, 12.6, BURST) * Math.sin(t * 71.0);
		return new double[] {PLACE[0] + 0.05 * Math.sin(u * 1.6) + jerk * 0.45 + tremble, PLACE[1] + 0.03 * Math.sin(u * 1.3), PLACE[2] + down + jerk * 0.15, 0.5 * u + jerk * 1.6, jerk * 0.5 + 0.03 * Math.sin(u * 1.6)};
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
		return 0.05 * bump(t, 5.12, 0.02, 0.22) + 0.040 * ss(t, 5.88, 5.98) * (1.0 - ss(t, 6.35, 6.6)) + 0.050 * bump(t, HIT, 0.015, 0.16) + 0.060 * bump(t, FALLEN, 0.015, 0.20)
				+ 0.016 * torn(t) * (t < BURST ? 1.0 : 0.0) + 0.070 * bump(t, BURST, 0.015, 0.25);
	}

	private static double[] at(double x, double y, double z) {
		return new double[] {x, y, z};
	}

	private static double[] between(double[] a, double[] b, double u) {
		return at(a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u);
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
		double hand = 0.022;
		if (t < SHADOW) {
			double u = t / SHADOW;
			eye = between(at(0.95, -10.7, 1.75), at(0.60, -8.6, 1.60), u * (0.7 + 0.3 * u));
			to = between(at(0.15, 0.0, 2.75), at(-0.05, 0.0, 2.50), u);
			fov = 50.0;
		} else if (t < DESCENT) {
			double u = ramp(t, SHADOW, DESCENT);
			eye = between(at(-0.05, -2.20, 1.02), at(-0.22, -2.36, 0.92), u);
			to = between(at(-0.80, -3.90, 1.50), at(-0.80, -3.90, 1.60), u);
			fov = 50.0;
			roll = -0.03;
		} else if (t < BLOW) {
			double u = ramp(t, DESCENT, BLOW);
			double near = ss(t, 5.75, 6.15);
			eye = between(at(1.05, -7.10, 0.55), at(0.95, -6.75, 0.62), u);
			eye = between(eye, at(0.62, -6.15, 0.80), near);
			double high = 4.3 - 1.25 * ss(t, 4.95, 5.6);
			to = at(-0.35, 0.6, high);
			fov = 55.0 - 4.0 * near;
			roll = 0.03;
		} else if (t < CLOSE) {
			double u = ramp(t, BLOW, CLOSE);
			eye = between(at(3.75, -7.30, 0.55), at(3.95, -6.70, 0.62), u);
			to = between(at(-0.55, -2.90, 1.85), at(-0.20, -1.80, 2.35), ss(t, 6.75, CLOSE));
			fov = 47.0;
			roll = 0.05;
		} else if (t < BEHIND) {
			// Close by, and slowly.
			double u = ramp(t, CLOSE, BEHIND);
			eye = between(at(3.05, -4.05, 1.55), at(3.30, -3.15, 1.75), u);
			to = between(at(0.25, -1.20, 2.75), at(0.55, -0.35, 2.60), u);
			fov = 56.0 - 5.0 * bump(t, HIT, 0.12, 0.3);
			roll = -0.07 + 0.05 * u;
		} else if (t < COCOON) {
			// The player before her, its back to her.
			double u = ramp(t, BEHIND, COCOON);
			eye = between(at(-0.75, 6.35, 0.62), at(-0.50, 6.00, 0.70), u);
			double follow = ss(t, SNAP + 0.05, FALLEN + 0.1);
			to = between(at(1.10, 1.0, 2.05), at(0.85, 1.0, 1.35), follow);
			fov = 52.0;
			roll = -0.02;
		} else if (t < CLOSER) {
			double u = ramp(t, COCOON, CLOSER);
			eye = between(at(1.90, -5.10, 1.05), at(1.45, -4.70, 1.35), u);
			to = between(at(-0.15, 0.5, 3.35), at(-0.25, 0.5, 2.35), ss(u, 0.0, 0.9));
			fov = 50.0;
		} else if (t < BURST) {
			double u = ramp(t, CLOSER, BURST);
			eye = between(at(0.75, -3.75, 2.45), at(0.40, -2.75, 2.62), u * u * 0.6 + u * 0.4);
			to = at(-0.02, 0.3, 2.72);
			fov = 46.0;
			roll = 0.03 * Math.sin(t * 0.9);
			hand = 0.016;
		} else {
			double u = easeOut(t, BURST, BURST + 1.0);
			double drift = ramp(t, BURST, END);
			eye = at(0.55 - 0.75 * drift, -4.10 - 1.75 * u, 2.15 - 0.15 * u);
			// The light where the drop comes out stays in the same place of the picture, see FilmDrop.
			to = at(0.0, PLACE[1], 2.26 - 0.19 * u);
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
		/** Dust that has been thrown up: where, how wide, and how thick. */
		final double[] puff = new double[4];
		double dust;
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

	private static void spot(double[] to, double[] at, double lift, double reach, double r, double g, double b) {
		to[0] = at[0];
		to[1] = at[1];
		to[2] = at[2] + lift;
		to[3] = reach;
		to[4] = r;
		to[5] = g;
		to[6] = b;
	}

	/** @param glow the light in the cocoon */
	static Light light(double t, Glow glow) {
		Light k = new Light();
		double warmth = ss(t, 10.6, 12.6);
		double moon = 1.0 - 0.62 * warmth;
		set(k.lamp, 2.7 * moon, 3.1 * moon, 4.5 * moon);
		double calm = 1.0 - 0.35 * warmth;
		set(k.above, 0.105 * calm, 0.110 * calm, 0.205 * calm);
		set(k.below, 0.060 * calm, 0.050 * calm, 0.100 * calm);
		double edge = calm * (1.0 + 0.9 * ss(t, BEHIND, BEHIND + 0.1) * (1.0 - ss(t, 10.0, 10.8)));
		set(k.rim, 0.28 * edge, 0.33 * edge, 0.62 * edge);
		if (t >= BEHIND && t < COCOON) {
			set(k.rimWay, -0.45, -0.80, 0.42);
		}
		Spider s = spider(t);
		if (s != null && t >= DESCENT) {
			// Her eyes throw red light on what is before them.
			double much = (s.pose.eyes[0] + s.pose.eyes[1] + s.pose.eyes[2] + s.pose.eyes[3]) / 4.0;
			double face = Math.toRadians(s.turn);
			spot(k.spots[0], at(s.at[0] + 1.45 * Math.sin(face), s.at[1] - 1.45 * Math.cos(face), s.at[2]), -1.05, 5.0, 1.1 * much, 0.045 * much, 0.045 * much);
			spot(k.spots[1], at(s.at[0] + 0.9 * Math.sin(face), s.at[1] - 0.9 * Math.cos(face), s.at[2]), 1.85, 3.4, 0.40 * s.pose.mark, 0.016 * s.pose.mark, 0.016 * s.pose.mark);
		}
		Hero h = hero(t);
		double blade = h.shine() + 5.0 * bump(t, HIT, 0.05, 0.14);
		spot(k.spots[2], at(h.x() + 0.55, h.y() + 0.45, h.z()), 1.05, 4.2, 0.22 * blade, 0.42 * blade, 0.70 * blade);
		if (t >= SHADOW && t < DESCENT) {
			// A little light for the face in the shadow.
			spot(k.spots[3], at(0.35, -2.3, 1.2), 0.0, 4.0, 0.20, 0.20, 0.36);
		} else if (t >= DESCENT && t < COCOON) {
			// And for the side of the spider that looks at the camera.
			double much = t < HIT ? ss(t, 5.0, 5.6) : 0.8;
			spot(k.spots[3], t < BLOW ? at(-1.6, -2.6, 2.2) : t < BEHIND ? at(2.6, -3.2, 2.4) : at(-1.6, 4.4, 2.3), 0.0, 8.0, 1.7 * much, 1.75 * much, 2.9 * much);
		}
		if (t >= COCOON) {
			double[] c = cocoonPlace(t);
			double after = t - BURST;
			double much = after < 0.0 ? 0.55 * ss(t, 10.25, 10.8) + 0.75 * beat(t) + 2.6 * torn(t) + 3.0 * ss(t, 13.06, BURST) : 3.4 + 9.0 * Math.exp(-3.2 * after);
			much *= glow.much * (1.0 - 0.92 * ss(t, LEAVE, END - 0.35));
			set(k.heart, after < 0.0 ? c[0] : PLACE[0], after < 0.0 ? c[1] : PLACE[1], after < 0.0 ? c[2] : PLACE[2]);
			set(k.warm, glow.warm[0] * much, glow.warm[1] * much, glow.warm[2] * much);
			k.closed = after < 0.0 ? 1.0 : 1.0 - ss(after, 0.0, 0.25);
		}
		k.white = 0.30 * bump(t, HIT + 0.01, 0.018, 0.045) + 0.92 * bump(t, BURST + 0.02, 0.03, 0.080);
		if (t > HIT - 0.2 && t < HIT + 0.5) {
			set(k.whiteColor, 0.86, 0.94, 1.0);
		}
		k.exposure = 1.0 + 3.6 * bump(t, HIT + 0.01, 0.02, 0.075) + 2.4 * bump(t, BURST, 0.06, 0.16);
		// What the camera looks at is sharp; close up, the rest gets soft.
		if (t >= SHADOW && t < DESCENT) {
			k.focus = 1.85;
			k.soft = 0.012;
			k.deep = 0.45;
		} else if (t >= CLOSER && t < BURST) {
			k.focus = 4.1 - 1.0 * ramp(t, CLOSER, BURST);
			k.soft = 0.010;
			k.deep = 0.95;
		} else if (t >= BEHIND && t < COCOON) {
			// First the player, then her.
			double over = ss(t, 8.25, 8.65);
			k.focus = 3.1 + 2.6 * over;
			k.soft = 0.008;
			k.deep = 0.7 + 1.1 * over;
		}
		double landed = t - FALLEN;
		double jumped = t - 7.98;
		if (landed > 0.0) {
			set(k.puff, 0.35, 0.70, 0.15);
			k.puff[3] = 1.0 + 3.9 * (1.0 - Math.exp(-4.5 * landed));
			// A cloud at first, a haze by the next cut.
			k.dust = 9.0 * Math.exp(-1.0 * landed) * ss(landed, 0.0, 0.1) + 95.0 * Math.exp(-3.2 * landed) * ss(landed, 0.0, 0.05) * (1.0 - ss(t, 9.90, COCOON));
		} else if (jumped > 0.0) {
			set(k.puff, 0.95, 3.1, 0.1);
			k.puff[3] = 0.6 + 1.6 * (1.0 - Math.exp(-3.0 * jumped));
			k.dust = 5.0 * Math.exp(-2.0 * jumped);
		}
		return k;
	}
}
