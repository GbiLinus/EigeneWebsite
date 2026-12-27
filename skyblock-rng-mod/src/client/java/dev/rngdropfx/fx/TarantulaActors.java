package dev.rngdropfx.fx;

import static dev.rngdropfx.fx.BoxList.chance;
import static dev.rngdropfx.fx.PhoenixStory.ss;

/**
 * Everything that moves in the Tarantula film, built out of boxes for one moment: the cocoon on its thread, what floats
 * around after the burst, little stones and the dust.
 *
 * <p>Plain arithmetic without Minecraft classes. One object builds one moment after the other into the same boxes.
 */
final class TarantulaActors {
	/** The parts of the scene, see {@link BoxList#part}. */
	private static final int COCOON = 0;
	private static final int THREADS = 1;
	private static final int SPARKS = 2;
	private static final int GRIT = 3;
	private static final int MOTES = 4;

	final BoxList to = new BoxList(1600);
	/** So many boxes from the first one on are big enough to throw a shadow; after them come threads, grit and dust. */
	int solid;
	private final TarantulaCocoon cocoon = new TarantulaCocoon(to);

	/**
	 * Builds the cave, and what moves in it at some moments of the film. Java is slow at everything it does for the first
	 * time: without this the first picture of the first film took a twentieth of a second. Any thread.
	 */
	static void warmUp() {
		BoxList cave = TarantulaCave.set();
		TarantulaActors actors = new TarantulaActors();
		BoxSmear smear = new BoxSmear();
		BoxSight sight = new BoxSight(cave.count);
		BoxSmear.Moment now = new BoxSmear.Moment();
		BoxSmear.Moment then = new BoxSmear.Moment();
		TarantulaStory.Glow glow = TarantulaStory.Glow.gold(1.0);
		for (double t : new double[] {0.3, 0.74, 1.2, 1.6, 1.95, 2.45, 2.75, 3.1, 5.0, 6.4}) {
			TarantulaStory.light(t, glow);
			PhoenixStory.Camera camera = TarantulaStory.camera(t);
			double high = camera.tangent();
			double wide = high * 16.0 / 9.0;
			now.take(actors.build(t, glow), actors.solid);
			then.take(actors.build(t - 0.003, glow), actors.solid);
			if (smear.smear(now, then, camera, wide, high, 6000)) {
				sight.near(smear.rows, 0, smear.count, camera.eye());
			}
			sight.near(now.rows, 0, now.count, camera.eye());
			sight.seen(cave.rows, 0, cave.count, camera, wide, high, 0.35);
		}
	}

	/** @param glow the light in the cocoon */
	BoxList build(double t, TarantulaStory.Glow glow) {
		to.clear();
		to.part(COCOON);
		theCocoon(t, glow);
		solid = to.count;
		if (t >= TarantulaStory.BURST) {
			to.part(THREADS);
			threads(t, glow);
		}
		to.part(GRIT);
		grit(t);
		to.part(MOTES);
		motes(t);
		return to;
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

	// ----- Dust and stones -----

	/** Little stones that come loose above when it bursts. */
	private void grit(double t) {
		double after = t - TarantulaStory.BURST - 0.05;
		if (after < 0.0 || after > 2.6) {
			return;
		}
		for (int i = 0; i < 40; i++) {
			double u = after - chance(i + 260.0, 0.0, 0.9);
			double z = chance(i + 261.0, 6.5, 10.5) - 5.2 * u * u;
			if (u < 0.0 || z < 0.03) {
				continue;
			}
			double size = chance(i + 262.0, 0.009, 0.030);
			to.thing(i).push().move(chance(i + 263.0, -4.2, 4.2), 0.3 + chance(i + 264.0, -3.6, 4.6), z).turn(chance(i + 265.0, -1.0, 1.0), 0.4, 1.0, u * chance(i + 266.0, 2.0, 9.0))
					.of(BoxList.ROCK).paint(0.24, 0.22, 0.32).box(0.0, 0.0, 0.0, size, size, size * 0.8).pop();
		}
	}

	/** Specks that float through the light. */
	private void motes(double t) {
		double thrown = t < TarantulaStory.BURST ? 0.0 : 1.6 * (1.0 - Math.exp(-2.0 * (t - TarantulaStory.BURST)));
		to.of(BoxList.BONE).paint(0.85, 0.85, 0.95);
		for (int i = 0; i < 240; i++) {
			double high = chance(i + 5000.0) * 9.0 + t * chance(i + 5001.0, -0.16, 0.05) + 0.12 * Math.sin(t * 0.8 + i);
			high = high - 9.0 * Math.floor(high / 9.0);
			double[] beam = TarantulaCave.beam(high);
			double a = chance(i + 5002.0, 0.0, Math.PI * 2.0);
			double far = 3.7 * Math.sqrt(chance(i + 5003.0));
			double x = beam[0] + Math.cos(a) * far + 0.30 * Math.sin(t * chance(i + 5004.0, 0.2, 0.6) + i * 1.3);
			double y = beam[1] + Math.sin(a) * far + 0.30 * Math.sin(t * chance(i + 5005.0, 0.2, 0.6) + i * 2.1);
			if (thrown > 0.0) {
				double dx = x - TarantulaStory.PLACE[0];
				double dy = y - TarantulaStory.PLACE[1];
				double away = Math.max(0.4, Math.hypot(dx, dy));
				x += dx / away * thrown;
				y += dy / away * thrown;
			}
			double size = chance(i + 5006.0, 0.004, 0.010);
			to.push().move(x, y, high).turnZ(i + t * 0.9).turnX(t * 0.7 + i).box(0.0, 0.0, 0.0, size, size, size * 0.5).pop();
		}
	}
}
