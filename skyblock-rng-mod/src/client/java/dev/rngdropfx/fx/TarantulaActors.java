package dev.rngdropfx.fx;

import static dev.rngdropfx.fx.BoxList.chance;
import static dev.rngdropfx.fx.PhoenixStory.bump;
import static dev.rngdropfx.fx.PhoenixStory.easeOut;
import static dev.rngdropfx.fx.PhoenixStory.ramp;
import static dev.rngdropfx.fx.PhoenixStory.ss;

/**
 * Everything that moves in the Tarantula film, built out of boxes for one moment: the player, the spider and her
 * thread, the cocoon, the eyes in the dark, the trace of the blade, what flies around after the blow, and the dust.
 *
 * <p>Plain arithmetic without Minecraft classes. One object builds one moment after the other into the same boxes.
 */
final class TarantulaActors {
	private static final double[] EYES = {1.0, 0.040, 0.030};
	private static final double[] BLADE = {0.42, 0.72, 1.0};
	private static final double[] INSIDE = {0.95, 0.16, 0.66};

	/**
	 * The small ones that watch from the walls: where, how big, when they open their eyes, and how they are turned, in
	 * degrees.
	 */
	private static final double[][] BROOD = {{-4.6, 6.6, 2.9, 1.0, 0.75, 8}, {4.9, 6.9, 3.6, 0.95, 1.15, -14}, {-6.4, 2.6, 4.7, 0.85, 1.40, 40}, {6.9, 3.4, 2.4, 0.9, 1.62, -50}, {-2.9, 8.6, 5.4, 0.8, 1.80, 6},
			{2.9, 9.2, 1.5, 0.8, 1.95, -6}, {-7.3, 0.6, 2.2, 0.9, 2.08, 62}, {6.5, 6.0, 5.9, 0.75, 2.18, -22}, {-5.3, 7.4, 1.1, 0.7, 2.27, 16}, {0.3, 9.9, 3.2, 0.7, 2.35, 0}, {7.6, 0.5, 4.4, 0.85, 2.42, -68},
			{-3.9, 7.7, 7.1, 0.6, 2.48, 12}, {4.0, 8.4, 6.9, 0.6, 2.53, -10}, {-8.0, 3.9, 6.4, 0.65, 2.58, 46}, {1.7, 9.4, 5.0, 0.6, 2.62, -4}, {8.0, 3.0, 6.9, 0.6, 2.66, -48}};

	/** The parts of the scene, see {@link BoxList#part}. Each of the small ones is two, its left half and its right one. */
	private static final int PLAYER = 0;
	private static final int SPIDER = 1;
	private static final int WOUND = SPIDER + TarantulaSpider.PARTS;
	private static final int THREAD = WOUND + 1;
	private static final int COCOON = WOUND + 2;
	private static final int SMALL = WOUND + 3;
	private static final int TRACE = SMALL + 2 * BROOD.length;
	private static final int THREADS = TRACE + 1;
	private static final int SPARKS = TRACE + 2;
	private static final int SPLINTERS = TRACE + 3;
	private static final int IMPACT = TRACE + 4;
	private static final int GRIT = TRACE + 5;
	private static final int MOTES = TRACE + 6;

	final BoxList to = new BoxList(3600);
	/** So many boxes from the first one on are big enough to throw a shadow; after them come threads, grit and dust. */
	int solid;
	private final TarantulaSpider spider = new TarantulaSpider(to);
	private final TarantulaCocoon cocoon = new TarantulaCocoon(to);
	private final TarantulaHero hero;
	private final TarantulaHero shadow;

	/**
	 * @param slim whether the player has thin arms
	 */
	TarantulaActors(boolean slim) {
		hero = new TarantulaHero(to, slim);
		shadow = new TarantulaHero(new BoxList(64), slim);
	}

	/**
	 * Builds the cave, and what moves in it at some moments of the film. Java is slow at everything it does for the first
	 * time: without this the first picture of the first film took a twentieth of a second. Any thread.
	 */
	static void warmUp() {
		BoxList cave = TarantulaCave.set();
		TarantulaActors actors = new TarantulaActors(false);
		BoxSmear smear = new BoxSmear();
		BoxSight sight = new BoxSight(cave.count);
		BoxSmear.Moment now = new BoxSmear.Moment();
		BoxSmear.Moment then = new BoxSmear.Moment();
		TarantulaStory.Glow glow = TarantulaStory.Glow.gold(1.0);
		for (double t : new double[] {1.0, 3.6, 5.3, 7.3, 7.42, 8.4, 9.65, 10.8, 12.86, 13.6, 16.0, 18.6}) {
			TarantulaStory.light(t, glow);
			PhoenixStory.Camera camera = TarantulaStory.camera(t);
			double high = camera.tangent();
			double wide = high * 16.0 / 9.0;
			now.take(actors.build(t, glow), actors.solid);
			then.take(actors.build(t - 0.003, t, glow), actors.solid);
			if (smear.smear(now, then, camera, wide, high, 6000)) {
				sight.near(smear.rows, 0, smear.count, camera.eye());
			}
			sight.near(now.rows, 0, now.count, camera.eye());
			sight.seen(cave.rows, 0, cave.count, camera, wide, high, 0.35);
		}
	}

	BoxList build(double t, TarantulaStory.Glow glow) {
		return build(t, t, glow);
	}

	/**
	 * @param t    the moment that is built
	 * @param now  the moment of the picture: while the shutter is open several moments make one of them, but the trace of
	 *             the blade is the same in all
	 * @param glow the light in the cocoon
	 */
	BoxList build(double t, double now, TarantulaStory.Glow glow) {
		to.clear();
		to.part(PLAYER);
		player(t);
		theSpider(t);
		if (t >= TarantulaStory.COCOON) {
			to.part(COCOON);
			theCocoon(t, glow);
		}
		brood(t);
		to.part(TRACE);
		solid = to.count;
		trace(now);
		if (t >= TarantulaStory.BURST) {
			to.part(THREADS);
			threads(t, glow);
		}
		to.part(SPLINTERS);
		splinters(t);
		to.part(IMPACT);
		impact(t);
		to.part(GRIT);
		grit(t);
		to.part(MOTES);
		motes(t);
		return to;
	}

	// ----- The player -----

	private static double[] facing(double angle) {
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		// Left, up and forward.
		return new double[] {-c, -s, 0.0, 0.0, 0.0, 1.0, -s, c, 0.0};
	}

	private static void player(TarantulaHero figure, BoxList to, TarantulaStory.Hero h) {
		to.push().stand(h.x(), h.y(), h.z(), facing(h.facing()));
		figure.build(h.pose(), TarantulaHero.reach(h.pose()), h.shine());
		to.pop();
	}

	private void player(double t) {
		player(hero, to, TarantulaStory.hero(t));
	}

	// ----- The spider -----

	private void theSpider(double t) {
		TarantulaStory.Spider s = TarantulaStory.spider(t);
		if (s == null) {
			return;
		}
		double down = Math.toRadians(s.down);
		// Level she looks towards the camera; the head sinks towards the ground.
		double c = Math.cos(down);
		double d = Math.sin(down);
		to.push().stand(s.at[0], s.at[1], s.at[2], new double[] {-1.0, 0.0, 0.0, 0.0, -c, -d, 0.0, -d, c});
		// Around her thread, which is up and down in the cave, and around the way she looks.
		to.turn(0.0, -d, c, Math.toRadians(s.turn)).turnY(Math.toRadians(s.roll));
		spider.build(s.pose, SPIDER);
		if (s.wound > 0.02) {
			to.part(WOUND);
			wound(s.wound);
		}
		to.pop();
		to.part(THREAD);
		double[] end = spider.thread;
		to.of(BoxList.SILK).paint(0.80, 0.78, 0.90).glow(0.06);
		if (s.hangs) {
			to.bar(end[0], end[1], end[2], TarantulaStory.HANGS[0], TarantulaStory.HANGS[1], 14.5, 0.026, 0.026);
		} else {
			// What is left of the thread whips up, and a short end stays with her.
			double after = t - TarantulaStory.SNAP;
			double low = TarantulaStory.HANGS[2] + 1.2 + 9.0 * easeOut(t, TarantulaStory.SNAP, TarantulaStory.SNAP + 1.0);
			double x = TarantulaStory.HANGS[0];
			double y = TarantulaStory.HANGS[1];
			double lastX = x;
			double lastZ = 14.5;
			for (int k = 1; k <= 14; k++) {
				double u = k / 14.0;
				double nextZ = 14.5 + (low - 14.5) * u;
				double nextX = x + 0.55 * u * u * Math.sin(u * 9.0 - after * 17.0) * Math.exp(-1.2 * after);
				if (low < 14.0) {
					to.bar(lastX, y, lastZ, nextX, y, nextZ, 0.026, 0.026);
				}
				lastX = nextX;
				lastZ = nextZ;
			}
			to.bar(end[0], end[1], end[2], end[0] + 0.16, end[1] - 0.12, end[2] + 0.42 * Math.exp(-3.0 * after) + 0.02, 0.022, 0.022);
		}
		to.glow(0.0);
	}

	/** The glowing cut across her: as white as the blade at first, then the colour of what is inside her, until it closes. */
	private void wound(double much) {
		double open = ss(much, 0.20, 0.62);
		double old = 1.0 - ss(much, 0.45, 0.95);
		if (open <= 0.0) {
			return;
		}
		to.push().move(0.0, 0.12, 0.33).turnZ(0.62).of(BoxList.GLARE).glow(1.7 + 3.3 * much * much);
		to.paint(BLADE[0] + (INSIDE[0] - BLADE[0]) * old, BLADE[1] + (INSIDE[1] - BLADE[1]) * old, BLADE[2] + (INSIDE[2] - BLADE[2]) * old);
		for (int k = -6; k <= 6; k++) {
			// It closes from its ends to the middle.
			double wide = open * 1.15 - Math.abs(k) / 7.0;
			if (wide > 0.0) {
				to.thing(k + 6).box(k * 0.082, 0.0, -0.10 * Math.pow(k / 6.0, 2.0) + 0.03, 0.043, 0.032 * Math.min(1.0, wide) + 0.004, 0.030);
			}
		}
		to.glow(0.0).pop();
	}

	// ----- The cocoon -----

	private void theCocoon(double t, TarantulaStory.Glow glow) {
		double[] place = TarantulaStory.cocoonPlace(t);
		TarantulaCocoon.State s = TarantulaStory.cocoon(t);
		s.light *= glow.much();
		s.core = glow.core();
		s.middle = glow.middle();
		boolean whole = t < TarantulaStory.BURST;
		if (whole) {
			to.of(BoxList.SILK).paint(0.80, 0.78, 0.90).glow(0.05).bar(place[0], place[1], place[2] + TarantulaCocoon.HIGH + 0.5, TarantulaStory.PLACE[0], TarantulaStory.PLACE[1], 14.5, 0.026, 0.026).glow(0.0);
		}
		to.push().move(place[0], place[1], place[2]).turnZ(place[3]).turnX(place[4] * 0.5).turnY(place[4]);
		cocoon.build(s);
		to.pop();
	}

	/** What is left in the air once it has burst: fine threads that float down for a long time, and sparks. */
	private void threads(double t, TarantulaStory.Glow glow) {
		double[] place = TarantulaStory.PLACE;
		// Fine threads float down for a long time.
		double after = t - TarantulaStory.BURST;
		double there = 1.0 - ss(t, TarantulaStory.LEAVE, TarantulaStory.END);
		for (int i = 0; i < 46 && there > 0.02; i++) {
			double a = i * 2.39996;
			double speed = chance(i + 20.0, 1.0, 5.2);
			double far = 0.35 + speed * (1.0 - Math.exp(-2.6 * after)) / 2.0;
			double x = place[0] + Math.cos(a) * far + 0.22 * Math.sin(after * 1.1 + i);
			double y = place[1] + Math.sin(a) * far * 0.8 + 0.18 * Math.sin(after * 0.9 + i * 2.0);
			double z = place[2] + chance(i + 21.0, -0.6, 1.9) + chance(i + 22.0, 0.1, 1.6) * (1.0 - Math.exp(-3.0 * after)) - chance(i + 23.0, 0.12, 0.34) * after;
			if (z < 0.05) {
				continue;
			}
			double turned = after * chance(i + 24.0, -1.6, 1.6) + i;
			double long_ = chance(i + 25.0, 0.10, 0.30) * there;
			double dx = Math.cos(turned) * long_;
			double dz = Math.sin(turned * 0.7) * long_ * 0.6;
			double dy = Math.sin(turned) * long_;
			to.thing(i).of(BoxList.SILK).paint(0.72, 0.68, 0.76).glow(0.03).bar(x - dx, y - dy, z - dz, x, y, z + 0.04, 0.0075, 0.0075).bar(x, y, z + 0.04, x + dx, y + dy, z - dz * 0.3, 0.0075, 0.0075);
		}
		// Sparks: the rarer, the more.
		to.part(SPARKS);
		int sparks = (int) (70 * Math.min(1.4, glow.much()));
		double[] hot = glow.core();
		for (int i = 0; i < sparks; i++) {
			double a = i * 2.39996 + 1.0;
			double up = chance(i + 41.0, -0.35, 1.0);
			double speed = chance(i + 42.0, 2.0, 7.5);
			double life = chance(i + 43.0, 0.7, 2.4);
			if (after > life) {
				continue;
			}
			double far = speed * (1.0 - Math.exp(-2.2 * after)) / 2.2;
			double z = place[2] + up * far - 0.9 * after * after;
			if (z < 0.03) {
				continue;
			}
			double size = 0.026 * (1.0 - after / life) + 0.004;
			to.thing(i).of(BoxList.GLARE).paint(hot[0], hot[1] * 0.8, hot[2] * 0.7).glow(3.6 * (1.0 - after / life)).box(place[0] + Math.cos(a) * far, place[1] + Math.sin(a) * far, z, size, size, size);
		}
		to.glow(0.0);
	}

	// ----- The eyes in the dark -----

	private void brood(double t) {
		for (int i = 0; i < BROOD.length; i++) {
			double[] b = BROOD[i];
			double open = ss(t, b[4], b[4] + 0.09);
			// They blink, each when it wants to.
			double blink = Math.sin(t * chance(i + 3.0, 0.9, 1.7) + i * 2.1);
			open *= 1.0 - Math.max(0.0, Math.min(1.0, (blink - 0.985) * 90.0));
			// When the big one is dead, they flee; in the end they are back.
			double gone = 9.62 + 0.055 * ((i * 7) % 16);
			open *= 1.0 - ss(t, gone, gone + 0.10);
			double back = TarantulaStory.LEAVE + 0.12 + 0.045 * ((i * 5) % 16);
			open = Math.max(open, ss(t, back, back + 0.07));
			double away = ss(t, gone, gone + 0.5) * (1.0 - ss(t, back - 0.6, back));
			small(b, i, open, away, t);
		}
	}

	private void small(double[] b, int i, double open, double away, double t) {
		if (away > 0.98) {
			return;
		}
		to.part(SMALL + 2 * i);
		double size = 0.80 * b[3];
		double turned = Math.toRadians(b[5]) + 0.10 * Math.sin(t * 0.7 + i);
		to.push().move(b[0], b[1] + away * 1.5, b[2] + 0.02 * Math.sin(t * 2.0 + i)).turnZ(Math.PI + turned).grow(size);
		to.of(BoxList.FUR).paint(0.040, 0.026, 0.040).box(0.0, 0.0, 0.0, 0.34, 0.36, 0.24).box(0.0, -0.62, 0.10, 0.44, 0.40, 0.38);
		for (int side = -1; side <= 1; side += 2) {
			if (side > 0) {
				to.part(SMALL + 2 * i + 1);
			}
			for (int leg = 0; leg < 4; leg++) {
				double a = Math.toRadians(58.0 - 38.0 * leg);
				double twitch = 0.05 * Math.sin(t * 3.0 + i * 1.7 + leg * 2.0);
				double x = side * Math.cos(a);
				double y = Math.sin(a);
				to.bar(side * 0.30, 0.20 - 0.13 * leg, 0.0, side * 0.30 + x * 0.62, 0.20 - 0.13 * leg + y * 0.62, 0.42 + twitch, 0.052, 0.052);
				to.bar(side * 0.30 + x * 0.62, 0.20 - 0.13 * leg + y * 0.62, 0.42 + twitch, side * 0.30 + x * 1.30, 0.20 - 0.13 * leg + y * 1.30, -0.36, 0.036, 0.036);
			}
			if (open > 0.01) {
				double[][] eyes = {{0.085, 0.10, 0.052}, {0.215, 0.07, 0.038}, {0.10, 0.20, 0.030}, {0.225, 0.17, 0.026}};
				to.of(BoxList.GLARE).paint(EYES).glow(3.4 * open);
				for (double[] e : eyes) {
					// The lids open from the middle.
					to.box(side * e[0], 0.365, e[1], e[2], 0.012, e[2] * Math.min(1.0, open * 1.1));
				}
				to.glow(0.0).of(BoxList.FUR).paint(0.040, 0.026, 0.040);
			}
		}
		to.pop();
	}

	// ----- The blow -----

	/** The light the blade leaves in the air. It stays bright and gets narrower: light that gets dark is only a hoop. */
	private void trace(double t) {
		double end = 7.72;
		if (t < 7.12 || t > end) {
			return;
		}
		int parts = 30;
		double now = Math.min(t, 7.47);
		double[] lastHilt = null;
		double[] lastPoint = null;
		double fade = 1.0 - ss(t, 7.42, end);
		for (int k = 0; k <= parts; k++) {
			double u = (double) k / parts;
			double at = now - 0.27 * (1.0 - u);
			if (at < 7.12) {
				continue;
			}
			shadow.to().clear();
			player(shadow, shadow.to(), TarantulaStory.hero(at));
			double[] hilt = shadow.hilt.clone();
			double[] point = shadow.point.clone();
			if (lastHilt != null) {
				double much = Math.pow(u, 1.6) * fade;
				double wide = ss(Math.pow(u, 0.8) * fade, 0.05, 0.55);
				to.thing(k);
				// From the middle of the blade to its point; the outer edge is brightest.
				ribbon(lastHilt, lastPoint, hilt, point, 1.04 - 0.18 * wide, 1.04, 2.6 + 2.9 * much, 0.022 * wide, BLADE[0], BLADE[1], BLADE[2]);
				ribbon(lastHilt, lastPoint, hilt, point, 1.04 - 0.42 * wide, 1.04 - 0.16 * wide, 1.7 * much, 0.008 * wide, 0.26, 0.52, 1.0);
				ribbon(lastHilt, lastPoint, hilt, point, 1.04 - 0.70 * wide, 1.04 - 0.40 * wide, 0.55 * much, 0.006 * wide, 0.20, 0.36, 1.0);
			}
			lastHilt = hilt;
			lastPoint = point;
		}
	}

	private void ribbon(double[] hilt0, double[] point0, double[] hilt1, double[] point1, double from, double until, double glow, double thin, double r, double g, double b) {
		if (glow < 0.05 || thin < 0.0015) {
			return;
		}
		double middle = (from + until) / 2.0;
		double[] a = new double[3];
		double[] c = new double[3];
		double[] side = new double[3];
		double wide = 0.0;
		for (int k = 0; k < 3; k++) {
			a[k] = hilt0[k] + (point0[k] - hilt0[k]) * middle;
			c[k] = hilt1[k] + (point1[k] - hilt1[k]) * middle;
			side[k] = point1[k] - hilt1[k];
			wide += side[k] * side[k];
		}
		to.of(BoxList.GLARE).paint(r, g, b).glow(glow).strip(a, c, side, Math.sqrt(wide) * (until - from) / 2.0, thin).glow(0.0);
	}

	/** What flies out of the spider when the blade goes through. */
	private void splinters(double t) {
		double after = TarantulaStory.clock(t) - TarantulaStory.clock(TarantulaStory.HIT);
		if (after < 0.0 || after > 2.4 || t >= TarantulaStory.COCOON) {
			return;
		}
		for (int i = 0; i < 84; i++) {
			double a = chance(i + 700.0, 0.0, Math.PI * 2.0);
			double up = chance(i + 701.0, -0.5, 1.0);
			double speed = chance(i + 702.0, 1.4, 6.4);
			double life = chance(i + 703.0, 0.7, 2.3);
			if (after > life) {
				continue;
			}
			double far = 0.35 + speed * (1.0 - Math.exp(-1.5 * after)) / 1.5;
			double flat = Math.sqrt(Math.max(0.05, 1.0 - up * up));
			double x = 0.12 + Math.cos(a) * flat * far;
			double y = -0.35 + Math.sin(a) * flat * far + 0.5 * after;
			double z = 2.85 + up * far - 3.4 * after * after;
			if (z < 0.05) {
				z = 0.05;
			}
			double size = chance(i + 704.0, 0.022, 0.075) * (1.0 - 0.7 * after / life);
			boolean hot = i % 3 == 0;
			to.thing(i).push().move(x, y, z).turn(chance(i + 705.0, -1.0, 1.0), chance(i + 706.0, -1.0, 1.0), 0.6, after * chance(i + 707.0, 3.0, 13.0));
			if (hot) {
				to.of(BoxList.GLARE).paint(INSIDE).glow(2.4 * Math.exp(-1.4 * after)).box(0.0, 0.0, 0.0, size * 0.7, size * 0.7, size * 0.7).glow(0.0);
			} else {
				to.of(i % 3 == 1 ? BoxList.FUR : BoxList.SHELL).paint(i % 3 == 1 ? 0.055 : 0.24, 0.022, 0.040).box(0.0, 0.0, 0.0, size, size, size * 0.8);
			}
			to.pop();
		}
		// Sparks of the blade.
		for (int i = 0; i < 44; i++) {
			double life = chance(i + 803.0, 0.16, 0.60);
			if (after > life) {
				continue;
			}
			double a = chance(i + 800.0, 0.0, Math.PI * 2.0);
			double up = chance(i + 801.0, -0.7, 1.0);
			double speed = chance(i + 802.0, 4.0, 12.0);
			double far = 0.2 + speed * (1.0 - Math.exp(-4.0 * after)) / 4.0;
			double flat = Math.sqrt(Math.max(0.05, 1.0 - up * up));
			double x = Math.cos(a) * flat;
			double y = Math.sin(a) * flat;
			double long_ = 0.10 + 0.22 * Math.exp(-6.0 * after);
			double left = 1.0 - after / life;
			double thick = 0.011 * Math.min(1.0, 0.15 + 2.5 * left);
			to.thing(100 + i).of(BoxList.GLARE).paint(0.62, 0.84, 1.0).glow(1.0 + 4.0 * left).bar(0.10 + x * far, -0.40 + y * far, 2.85 + up * far, 0.10 + x * (far + long_), -0.40 + y * (far + long_),
					2.85 + up * (far + long_), thick, thick).glow(0.0);
		}
	}

	// ----- Dust and stones -----

	/** Chips that her weight strikes out of the floor, until the next cut. */
	private void impact(double t) {
		double after = t - TarantulaStory.FALLEN;
		if (after <= 0.0 || t >= TarantulaStory.COCOON) {
			return;
		}
		for (int i = 0; i < 90; i++) {
			double up = chance(i + 900.0, 0.9, 3.3);
			double z = 0.05 + up * after - 5.2 * after * after;
			if (z < 0.03) {
				continue;
			}
			double a = chance(i + 901.0, 0.0, Math.PI * 2.0);
			double far = chance(i + 902.0, 0.35, 0.95) + chance(i + 903.0, 1.2, 4.6) * after;
			double size = chance(i + 904.0, 0.018, 0.085) * chance(i + 905.0, 0.4, 1.0);
			to.thing(i).push().move(0.35 + Math.cos(a) * far * 1.25, 0.70 + Math.sin(a) * far, z)
					.turn(chance(i + 906.0, -1.0, 1.0), chance(i + 907.0, -1.0, 1.0), 0.5, i + after * chance(i + 908.0, 6.0, 22.0))
					.of(BoxList.ROCK).paint(0.42, 0.39, 0.56).box(0.0, 0.0, 0.0, size, size * 0.8, size * 0.5).pop();
		}
	}

	/** Little stones that come loose above: when she drops, when she falls, when it bursts. */
	private void grit(double t) {
		double[][] falls = {{4.75, -0.5, -0.5, 46}, {TarantulaStory.FALLEN, 0.35, 0.7, 30}, {TarantulaStory.BURST + 0.05, 0.0, 0.3, 40}};
		for (int n = 0; n < falls.length; n++) {
			double after = t - falls[n][0];
			if (after < 0.0 || after > 2.6) {
				continue;
			}
			for (int i = 0; i < falls[n][3]; i++) {
				int own = n * 100 + i;
				double late = chance(own + 60.0, 0.0, 0.9);
				double u = after - late;
				if (u < 0.0) {
					continue;
				}
				double z = chance(own + 61.0, 6.5, 10.5) - 5.2 * u * u;
				if (z < 0.03) {
					continue;
				}
				double size = chance(own + 62.0, 0.009, 0.030);
				double x = falls[n][1] + chance(own + 63.0, -4.2, 4.2);
				double y = falls[n][2] + chance(own + 64.0, -3.6, 4.6);
				to.thing(own).push().move(x, y, z).turn(chance(own + 65.0, -1.0, 1.0), 0.4, 1.0, u * chance(own + 66.0, 2.0, 9.0)).of(BoxList.ROCK).paint(0.24, 0.22, 0.32).box(0.0, 0.0, 0.0, size, size, size * 0.8).pop();
			}
		}
	}

	/** Specks that float through the light. */
	private void motes(double t) {
		double time = TarantulaStory.clock(t);
		double thrown = t < TarantulaStory.BURST ? 0.0 : 1.6 * (1.0 - Math.exp(-2.0 * (t - TarantulaStory.BURST)));
		to.of(BoxList.BONE).paint(0.85, 0.85, 0.95);
		for (int i = 0; i < 240; i++) {
			double high = chance(i + 5000.0) * 9.0 + time * chance(i + 5001.0, -0.16, 0.05) + 0.12 * Math.sin(time * 0.8 + i);
			high = high - 9.0 * Math.floor(high / 9.0);
			double[] beam = TarantulaCave.beam(high);
			double a = chance(i + 5002.0, 0.0, Math.PI * 2.0);
			double far = 3.7 * Math.sqrt(chance(i + 5003.0));
			double x = beam[0] + Math.cos(a) * far + 0.30 * Math.sin(time * chance(i + 5004.0, 0.2, 0.6) + i * 1.3);
			double y = beam[1] + Math.sin(a) * far + 0.30 * Math.sin(time * chance(i + 5005.0, 0.2, 0.6) + i * 2.1);
			if (thrown > 0.0) {
				double dx = x - TarantulaStory.PLACE[0];
				double dy = y - TarantulaStory.PLACE[1];
				double away = Math.max(0.4, Math.hypot(dx, dy));
				x += dx / away * thrown;
				y += dy / away * thrown;
			}
			double size = chance(i + 5006.0, 0.004, 0.010);
			to.push().move(x, y, high).turnZ(i + time * 0.9).turnX(time * 0.7 + i).box(0.0, 0.0, 0.0, size, size, size * 0.5).pop();
		}
	}
}
