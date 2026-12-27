package dev.rngdropfx.fx;

import java.util.Arrays;

/**
 * Boxes of a film in real 3D, written one after the other as rows of numbers, the way the graphics card wants them: the
 * middle of the box, its three half axes, its colour and how much it shines, what it is made of, and a random number.
 *
 * <p>Boxes are built onto joints. A joint is a place and three directions; {@link #move}, {@link #turnX} and the others
 * go on from the last one, {@link #push} remembers where one was and {@link #pop} goes back there. So a foot hangs on a
 * leg and the leg on a hip, and none of them needs to know where in the cave it is.
 *
 * <p>Plain arithmetic without Minecraft classes. One object builds one picture after the other into the same arrays.
 */
final class BoxList {
	/** Numbers for each box. */
	static final int ROW = 18;
	static final int TINT = 12;
	static final int GLOW = 15;
	static final int MADE_OF = 16;
	static final int SEED = 17;

	/** What a box can be made of: the squares of the picture with the materials, see {@code film/tarantula/textures.py}. */
	static final int ROCK = 0;
	static final int CRACKED = 1;
	static final int SLAB = 2;
	static final int WORN = 3;
	static final int SILK = 4;
	static final int WOVEN = 5;
	static final int FUR = 6;
	static final int SHELL = 7;
	static final int BONE = 8;
	static final int STEEL = 9;
	static final int LEATHER = 10;
	static final int FLESH = 11;
	static final int EMBER = 12;
	/** Nothing but its own light. */
	static final int GLARE = 15;
	/** A part of the player's skin: this plus the column plus 64 times the row where the part begins there. */
	static final int PLAYER = 1000;

	private static final int DEPTH = 32;

	float[] rows;
	int count;
	/** Of every joint: the directions x, y and z as they are in the cave, and the place. */
	private final double[][] joints = new double[DEPTH][12];
	private int depth;
	private double[] j = joints[0];

	private float red = 1.0F;
	private float green = 1.0F;
	private float blue = 1.0F;
	private float glow;
	private float madeOf;
	private int dice;
	private int part;
	private final double[] scratch = new double[3];

	BoxList(int room) {
		rows = new float[room * ROW];
		clear();
	}

	/** Throws everything away; the next joint is the middle of the cave's floor. */
	void clear() {
		count = 0;
		dice = 0;
		part = 0;
		depth = 0;
		j = joints[0];
		Arrays.fill(j, 0.0);
		j[0] = 1.0;
		j[4] = 1.0;
		j[8] = 1.0;
		paint(1.0, 1.0, 1.0).glow(0.0).of(ROCK);
	}

	// ----- Joints -----

	BoxList push() {
		double[] from = j;
		j = joints[++depth];
		System.arraycopy(from, 0, j, 0, 12);
		return this;
	}

	BoxList pop() {
		j = joints[--depth];
		return this;
	}

	BoxList move(double x, double y, double z) {
		for (int k = 0; k < 3; k++) {
			j[9 + k] += j[k] * x + j[3 + k] * y + j[6 + k] * z;
		}
		return this;
	}

	/** Turns y towards z. */
	BoxList turnX(double angle) {
		return turn(3, 6, angle);
	}

	/** Turns z towards x. */
	BoxList turnY(double angle) {
		return turn(6, 0, angle);
	}

	/** Turns x towards y. */
	BoxList turnZ(double angle) {
		return turn(0, 3, angle);
	}

	private BoxList turn(int a, int b, double angle) {
		double cos = Math.cos(angle);
		double sin = Math.sin(angle);
		for (int k = 0; k < 3; k++) {
			double p = j[a + k];
			double q = j[b + k];
			j[a + k] = p * cos + q * sin;
			j[b + k] = q * cos - p * sin;
		}
		return this;
	}

	/** Turns around a way of its own that need not be one long. */
	BoxList turn(double x, double y, double z, double angle) {
		double length = Math.sqrt(x * x + y * y + z * z);
		if (length < 1.0E-9) {
			return this;
		}
		x /= length;
		y /= length;
		z /= length;
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		double t = 1.0 - c;
		double[][] m = {{c + x * x * t, y * x * t + z * s, z * x * t - y * s}, {x * y * t - z * s, c + y * y * t, z * y * t + x * s},
				{x * z * t + y * s, y * z * t - x * s, c + z * z * t}};
		double[] old = Arrays.copyOf(j, 9);
		for (int a = 0; a < 3; a++) {
			for (int k = 0; k < 3; k++) {
				j[a * 3 + k] = old[k] * m[a][0] + old[3 + k] * m[a][1] + old[6 + k] * m[a][2];
			}
		}
		return this;
	}

	BoxList grow(double much) {
		return grow(much, much, much);
	}

	BoxList grow(double x, double y, double z) {
		for (int k = 0; k < 3; k++) {
			j[k] *= x;
			j[3 + k] *= y;
			j[6 + k] *= z;
		}
		return this;
	}

	/**
	 * Lets the joint stand anywhere in the cave: its place and its directions x, y and z, three numbers each. They must
	 * form a right hand, or every box is seen from its inside.
	 */
	BoxList stand(double x, double y, double z, double[] axes) {
		System.arraycopy(axes, 0, j, 0, 9);
		j[9] = x;
		j[10] = y;
		j[11] = z;
		return this;
	}

	/** Where in the cave a place of this joint is. */
	double[] at(double x, double y, double z) {
		double[] to = new double[3];
		at(x, y, z, to);
		return to;
	}

	void at(double x, double y, double z, double[] to) {
		for (int k = 0; k < 3; k++) {
			to[k] = j[9 + k] + j[k] * x + j[3 + k] * y + j[6 + k] * z;
		}
	}

	/** The directions x, y and z of this joint as they are in the cave. */
	double[] axes() {
		return Arrays.copyOf(j, 9);
	}

	// ----- Boxes -----

	/**
	 * Begins a part of the scene. Its boxes always get the same random numbers, whatever comes or goes before them. So they
	 * keep showing the same piece of their material, and {@link BoxSmear} finds them again a moment later.
	 */
	BoxList part(int number) {
		part = number * 4096;
		dice = part;
		return this;
	}

	/** The same within a part, for things that come and go one by one. There is room for eight boxes in each. */
	BoxList thing(int number) {
		dice = part + number * 8;
		return this;
	}

	/** The colour of the next boxes as light: twice the number is twice as bright. */
	BoxList paint(double r, double g, double b) {
		red = (float) r;
		green = (float) g;
		blue = (float) b;
		return this;
	}

	BoxList paint(double[] color) {
		return paint(color[0], color[1], color[2]);
	}

	/** A colour between two. */
	BoxList paint(double[] from, double[] to, double much) {
		return paint(from[0] + (to[0] - from[0]) * much, from[1] + (to[1] - from[1]) * much, from[2] + (to[2] - from[2]) * much);
	}

	/** How much the next boxes shine by themselves; silk: how much light shines through it. */
	BoxList glow(double much) {
		glow = (float) much;
		return this;
	}

	BoxList of(int material) {
		madeOf = material;
		return this;
	}

	/** A box around a place of this joint, by half its size. */
	BoxList box(double x, double y, double z, double halfX, double halfY, double halfZ) {
		float[] to = next();
		int row = (count - 1) * ROW;
		for (int k = 0; k < 3; k++) {
			to[row + k] = (float) (j[9 + k] + j[k] * x + j[3 + k] * y + j[6 + k] * z);
			to[row + 3 + k] = (float) (j[k] * halfX);
			to[row + 6 + k] = (float) (j[3 + k] * halfY);
			to[row + 9 + k] = (float) (j[6 + k] * halfZ);
		}
		return this;
	}

	/** A box from one place of this joint to another one; the grain of its material runs along it. */
	BoxList bar(double x0, double y0, double z0, double x1, double y1, double z1, double wide, double thick) {
		double[] a = scratch;
		a[0] = x1 - x0;
		a[1] = y1 - y0;
		a[2] = z1 - z0;
		double nx = j[0] * a[0] + j[3] * a[1] + j[6] * a[2];
		double ny = j[1] * a[0] + j[4] * a[1] + j[7] * a[2];
		double nz = j[2] * a[0] + j[5] * a[1] + j[8] * a[2];
		double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (length < 1.0E-9) {
			return this;
		}
		nx /= length;
		ny /= length;
		nz /= length;
		// Any way across it will do, only not one that jumps.
		double sx;
		double sy;
		double sz;
		if (Math.abs(nz) < 0.9) {
			sx = ny;
			sy = -nx;
			sz = 0.0;
		} else {
			sx = 0.0;
			sy = nz;
			sz = -ny;
		}
		double s = Math.sqrt(sx * sx + sy * sy + sz * sz);
		sx /= s;
		sy /= s;
		sz /= s;
		double scale = Math.sqrt(j[0] * j[0] + j[1] * j[1] + j[2] * j[2]);
		float[] to = next();
		int row = (count - 1) * ROW;
		double mx = (x0 + x1) / 2.0;
		double my = (y0 + y1) / 2.0;
		double mz = (z0 + z1) / 2.0;
		for (int k = 0; k < 3; k++) {
			to[row + k] = (float) (j[9 + k] + j[k] * mx + j[3 + k] * my + j[6 + k] * mz);
		}
		put(to, row + 3, sx * wide * scale, sy * wide * scale, sz * wide * scale);
		put(to, row + 6, nx * length / 2.0, ny * length / 2.0, nz * length / 2.0);
		put(to, row + 9, (sy * nz - sz * ny) * thick * scale, (sz * nx - sx * nz) * thick * scale, (sx * ny - sy * nx) * thick * scale);
		return this;
	}

	/**
	 * A flat piece of a ribbon from one place of this joint to another one.
	 *
	 * @param side the way across the ribbon; it need not stand exactly across
	 */
	BoxList strip(double[] from, double[] end, double[] side, double wide, double thin) {
		double nx = 0.0;
		double ny = 0.0;
		double nz = 0.0;
		double sx = 0.0;
		double sy = 0.0;
		double sz = 0.0;
		for (int a = 0; a < 3; a++) {
			double d = end[a] - from[a];
			nx += j[a * 3] * d;
			ny += j[a * 3 + 1] * d;
			nz += j[a * 3 + 2] * d;
			sx += j[a * 3] * side[a];
			sy += j[a * 3 + 1] * side[a];
			sz += j[a * 3 + 2] * side[a];
		}
		double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (length < 1.0E-9) {
			return this;
		}
		nx /= length;
		ny /= length;
		nz /= length;
		double along = sx * nx + sy * ny + sz * nz;
		sx -= along * nx;
		sy -= along * ny;
		sz -= along * nz;
		double s = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (s < 1.0E-6) {
			return this;
		}
		sx /= s;
		sy /= s;
		sz /= s;
		double scale = Math.sqrt(j[0] * j[0] + j[1] * j[1] + j[2] * j[2]);
		float[] to = next();
		int row = (count - 1) * ROW;
		for (int k = 0; k < 3; k++) {
			to[row + k] = (float) (j[9 + k] + j[k] * (from[0] + end[0]) / 2.0 + j[3 + k] * (from[1] + end[1]) / 2.0 + j[6 + k] * (from[2] + end[2]) / 2.0);
		}
		put(to, row + 3, sx * wide * scale, sy * wide * scale, sz * wide * scale);
		// A little longer, so that no gap opens where the ribbon bends.
		double half = length * 0.5 + thin * scale;
		put(to, row + 6, nx * half, ny * half, nz * half);
		put(to, row + 9, (sy * nz - sz * ny) * thin * scale, (sz * nx - sx * nz) * thin * scale, (sx * ny - sy * nx) * thin * scale);
		return this;
	}

	private static void put(float[] to, int at, double x, double y, double z) {
		to[at] = (float) x;
		to[at + 1] = (float) y;
		to[at + 2] = (float) z;
	}

	private float[] next() {
		if ((count + 1) * ROW > rows.length) {
			rows = Arrays.copyOf(rows, rows.length * 2);
		}
		int row = count * ROW;
		rows[row + TINT] = red;
		rows[row + TINT + 1] = green;
		rows[row + TINT + 2] = blue;
		rows[row + GLOW] = glow;
		rows[row + MADE_OF] = madeOf;
		rows[row + SEED] = (float) chance(dice++ * 0.731 + 0.17);
		count++;
		return rows;
	}

	/** The random number of the last box: boxes with the same one show the same piece of their material. */
	BoxList seed(double number) {
		rows[(count - 1) * ROW + SEED] = (float) number;
		return this;
	}

	/** A number between 0 and 1 that looks random and is always the same for the same place in a row. */
	static double chance(double place) {
		double x = Math.sin(place * 127.1 + 311.7) * 43758.5453;
		return x - Math.floor(x);
	}

	/** The same between two numbers. */
	static double chance(double place, double from, double to) {
		return from + (to - from) * chance(place);
	}
}
