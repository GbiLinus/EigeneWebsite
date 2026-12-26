package dev.rngdropfx.fx;

/**
 * The player in the Tarantula film: the figure of the game with the player's own skin, only that its elbows and knees
 * bend, and with a sword in its right hand.
 *
 * <p>x looks to the figure's left, y up and z to where it faces; one unit is a block, the figure's feet stand on 0.
 */
final class TarantulaHero {
	/** One of the pixels of a skin. */
	private static final double P = 0.9375 / 16.0;

	/** The joints a pose tells the angles of, in degrees. */
	static final int LEAN = 0;
	static final int ROLL = 1;
	static final int TWIST = 2;
	static final int HEAD_TURN = 3;
	static final int HEAD_UP = 4;
	/** The right arm: forward and up, away from the body, turned around itself, the elbow; and the sword: 0 goes on straight from the arm, 90 stands out to the front. */
	static final int ARM = 5;
	static final int WRIST = 9;
	static final int LEFT_ARM = 10;
	/** The right leg: forward, away from the body, the knee; then the left one. */
	static final int LEG = 14;
	static final int LEFT_LEG = 17;
	static final int ANGLES = 20;

	/** Awake, the sword held low. */
	static final double[] STAND = pose(3, 0, -10, 6, 0, /**/ 14, 13, 0, 24, 38, /**/ -6, 9, 0, 16, /**/ 9, 5, 6, -12, 6, 10);
	/** Looks up to what throws the shadow. */
	static final double[] LOOK_UP = pose(-5, 0, -8, 4, 42, /**/ 16, 17, 0, 14, 22, /**/ -4, 14, 0, 26, /**/ 14, 7, 12, -16, 7, 14);
	/** Low, the sword drawn far back. */
	static final double[] READY = pose(20, 0, -34, 30, 22, /**/ -62, 26, 0, 36, -4, /**/ 58, 14, 0, 46, /**/ -26, 8, 34, 48, 8, 62);
	/** Off the ground, the sword high behind the head. */
	static final double[] LEAP = pose(8, 8, -34, 28, 20, /**/ 176, 16, 0, 62, 8, /**/ 122, 26, 0, 30, /**/ -34, 6, 58, 42, 8, 84);
	/** The blade has gone through. */
	static final double[] SLASH = pose(44, -10, 52, -38, 6, /**/ 34, -26, 0, 6, 14, /**/ -58, 34, 0, 34, /**/ 26, 6, 24, -42, 8, 52);
	/** On one knee, the sword stretched out to the side. */
	static final double[] LAND = pose(28, 0, -22, 10, -14, /**/ -26, 62, 0, 10, 10, /**/ 38, 12, 0, 14, /**/ 82, 8, 98, -14, 8, 74);
	/** Stands easily and looks at what hangs there. */
	static final double[] WATCH = pose(-2, 0, 8, 26, 24, /**/ 6, 14, 0, 14, 40, /**/ 10, 11, 0, 20, /**/ 6, 5, 5, -9, 6, 8);
	/** Thrown back, an arm before the eyes. */
	static final double[] DAZZLED = pose(-14, 0, -10, 18, -6, /**/ -24, 34, 0, 22, 34, /**/ 112, -10, 0, 76, /**/ 24, 7, 10, -24, 8, 22);
	/** The sword lifted to what hangs there. */
	static final double[] SALUTE = pose(-5, 0, 16, 14, 26, /**/ 158, -26, 0, 8, 6, /**/ 4, 12, 0, 22, /**/ 8, 6, 5, -11, 7, 9);

	private static final double[] STEEL = {0.52, 0.60, 0.78};
	private static final double[] EDGE = {0.36, 0.70, 1.0};

	private final BoxList to;
	/** Players with thin arms. */
	private final boolean slim;
	/** Where the blade begins and where its point is, once the figure is built. */
	final double[] hilt = new double[3];
	final double[] point = new double[3];

	TarantulaHero(BoxList to, boolean slim) {
		this.to = to;
		this.slim = slim;
	}

	BoxList to() {
		return to;
	}

	private static double[] pose(double... angles) {
		if (angles.length != ANGLES) {
			throw new IllegalArgumentException("A pose has " + ANGLES + " angles, not " + angles.length);
		}
		return angles;
	}

	/** On the way from one pose to another. */
	static double[] between(double[] from, double[] to, double much) {
		double[] a = new double[ANGLES];
		for (int i = 0; i < ANGLES; i++) {
			a[i] = from[i] + (to[i] - from[i]) * much;
		}
		return a;
	}

	/** How far the feet reach down from the hips in this pose, so that the lower one can stand on the ground. */
	static double reach(double[] pose) {
		double most = 0.0;
		for (int leg = LEG; leg <= LEFT_LEG; leg += 3) {
			double hip = Math.toRadians(pose[leg] - pose[LEAN] * 0.25);
			double knee = hip - Math.toRadians(pose[leg + 2]);
			double thigh = 6.0 * P * Math.cos(hip);
			most = Math.max(most, Math.max(thigh, thigh + 6.0 * P * Math.cos(knee) + 2.0 * P * Math.abs(Math.sin(knee))));
		}
		return most;
	}

	/** A part of the skin: how wide, high and deep it is in pixels and where it begins, with its second layer on top. */
	private void part(double x, double y, double z, int wide, int high, int deep, int u, int v, int overU, int overV, double more) {
		to.of(BoxList.PLAYER + u + 64 * v).paint(wide, high, deep).glow(0.0).box(x, y, z, wide * P / 2.0, high * P / 2.0, deep * P / 2.0);
		to.of(BoxList.PLAYER + overU + 64 * overV).paint(wide, high, deep).glow(1.0).box(x, y, z, (wide / 2.0 + more) * P, (high / 2.0 + more) * P, (deep / 2.0 + more) * P);
		to.glow(0.0);
	}

	/**
	 * Builds the figure onto the joint between its feet.
	 *
	 * @param hips  how high the hips are; {@link #reach} lets it stand
	 * @param shine how much the sword glows
	 */
	void build(double[] pose, double hips, double shine) {
		to.push().move(0.0, hips, 0.0);
		// The hips take part in a lean only a little: the back bends.
		to.turnX(rad(pose[LEAN]) * 0.25).turnZ(-rad(pose[ROLL]) * 0.5);
		leg(pose, LEG, -1.0, 0, 16, 0, 32);
		leg(pose, LEFT_LEG, 1.0, 16, 48, 0, 48);
		to.turnX(rad(pose[LEAN]) * 0.75).turnZ(-rad(pose[ROLL]) * 0.5).turnY(rad(pose[TWIST]));
		part(0.0, 6.0 * P, 0.0, 8, 12, 4, 16, 16, 16, 32, 0.25);
		to.push().move(0.0, 12.0 * P, 0.0).turnY(rad(pose[HEAD_TURN])).turnX(-rad(pose[HEAD_UP]));
		part(0.0, 4.0 * P, 0.0, 8, 8, 8, 0, 0, 32, 0, 0.5);
		to.pop();
		arm(pose, LEFT_ARM, 1.0, 32, 48, 48, 48, false, 0.0);
		arm(pose, ARM, -1.0, 40, 16, 40, 32, true, shine);
		to.pop();
	}

	private static double rad(double degrees) {
		return Math.toRadians(degrees);
	}

	private void leg(double[] pose, int at, double side, int u, int v, int overU, int overV) {
		to.push().move(side * 1.98 * P, 0.0, 0.0).turnZ(side * rad(pose[at + 1])).turnX(-rad(pose[at]));
		part(0.0, -3.0 * P, 0.0, 4, 6, 4, u, v, overU, overV, 0.25);
		to.move(0.0, -6.0 * P, -1.0 * P).turnX(rad(pose[at + 2])).move(0.0, 0.0, 1.0 * P);
		part(0.0, -3.0 * P, 0.0, 4, 6, 4, u, v + 6, overU, overV + 6, 0.24);
		to.pop();
	}

	private void arm(double[] pose, int at, double side, int u, int v, int overU, int overV, boolean sword, double shine) {
		int wide = slim ? 3 : 4;
		to.push().move(side * (4.0 + wide / 2.0) * P, 10.0 * P, 0.0).turnZ(side * rad(pose[at + 1])).turnX(-rad(pose[at])).turnY(rad(pose[at + 2]));
		part(0.0, -1.0 * P, 0.0, wide, 6, 4, u, v, overU, overV, 0.25);
		to.move(0.0, -4.0 * P, 1.0 * P).turnX(-rad(pose[at + 3])).move(0.0, 0.0, -1.0 * P);
		part(0.0, -3.0 * P, 0.0, wide, 6, 4, u, v + 6, overU, overV + 6, 0.24);
		if (sword) {
			to.move(0.0, -5.2 * P, 0.0).turnX(Math.PI - rad(pose[WRIST]));
			sword(shine);
		}
		to.pop();
	}

	/** A long blade with a light in it. It points along y. */
	private void sword(double shine) {
		double p = P * 0.62;
		to.of(BoxList.LEATHER).paint(0.055, 0.040, 0.065).box(0.0, 0.6 * p, 0.0, 0.72 * p, 3.1 * p, 0.90 * p);
		to.of(BoxList.STEEL).paint(0.20, 0.22, 0.34).box(0.0, -3.0 * p, 0.0, 1.0 * p, 0.75 * p, 1.15 * p).box(0.0, 4.3 * p, 0.0, 0.95 * p, 0.85 * p, 3.6 * p);
		to.box(0.0, 5.0 * p, 3.5 * p, 0.85 * p, 0.95 * p, 0.85 * p).box(0.0, 5.0 * p, -3.5 * p, 0.85 * p, 0.95 * p, 0.85 * p);
		to.of(BoxList.GLARE).paint(EDGE).glow(0.5 + 2.2 * shine).box(0.0, 4.4 * p, 0.0, 1.02 * p, 0.55 * p, 0.55 * p).glow(0.0);
		// The blade gets narrower in steps.
		double y = 5.1 * p;
		double[] wide = {1.75, 1.60, 1.45, 1.25, 0.95, 0.55};
		double[] long_ = {5.6, 5.2, 4.6, 3.6, 2.0, 1.1};
		to.at(0.0, y, 0.0, hilt);
		for (int i = 0; i < wide.length; i++) {
			double half = long_[i] * p / 2.0;
			y += half;
			to.of(BoxList.STEEL).paint(STEEL).glow(0.04 + 0.30 * shine).box(0.0, y, -0.25 * wide[i] * p, 0.30 * p, half, 0.75 * wide[i] * p);
			// The edge glows.
			to.of(BoxList.GLARE).paint(EDGE).glow(0.55 + 3.2 * shine).box(0.0, y, 0.62 * wide[i] * p, 0.16 * p, half, 0.16 * wide[i] * p).glow(0.0);
			y += half;
		}
		to.at(0.0, y, 0.0, point);
	}
}
