package dev.rngdropfx.fx;

/**
 * Smears the boxes of a film that rush past. While the shutter is open only a few pictures are taken, and a leg that
 * jumps a hand's breadth from one of them to the next would be seen several times side by side, like a comb.
 *
 * <p>Such a box is drawn as several copies instead, spread over its way to where it is in the next picture, and every
 * pixel shows only one of them, see {@code share} in {@code tarantula_box.fsh}. Which one, differs from pixel to pixel, so
 * that a few pictures together make one even smear. That costs a few boxes more, but no further picture.
 *
 * <p>Plain arithmetic without Minecraft classes.
 */
final class BoxSmear {
	/** What jumps less than this from one picture to the next, in heights of the picture, looks good without help. */
	static final double FAST = 0.003;
	/** So far apart two copies of a box may lie. */
	static final double STEP = 0.003;
	/** But there are never more of them than this. The shader can count to 31. */
	static final int MOST = 31;
	/** A box that small, together with a jump no longer than itself, draws an even line without help. */
	private static final double SPECK = 0.012;
	/**
	 * What jumps farther than this from one picture to the next does not fly, it is somewhere else all of a sudden: a mote
	 * of dust that begins its way again. With only two pictures the fastest leg jumps half as far.
	 */
	private static final double OTHER = 0.4;
	/** The number of a copy is written before the number of what the box is made of. */
	static final int COPY = 8192;
	static final int COPIES = 32;

	/** The boxes of one moment. */
	static final class Moment {
		float[] rows = new float[0];
		int count;
		/** So many from the first one on are big enough to throw a shadow. */
		int solid;

		Moment take(BoxList from, int solid) {
			int length = from.count * BoxList.ROW;
			if (rows.length < length) {
				rows = new float[from.rows.length];
			}
			System.arraycopy(from.rows, 0, rows, 0, length);
			count = from.count;
			this.solid = solid;
			return this;
		}
	}

	/**
	 * The boxes to draw. First come those that rush past and throw a shadow, just as they are, because the lamps see them
	 * as they are; then all that do not rush past; then the copies.
	 */
	float[] rows = new float[0];
	/** So many at the start are only there for the lamps. */
	int hidden;
	/** So many from the first one on throw a shadow. */
	int solid;
	/** So many come before the copies. */
	int still;
	int count;
	/** The part of the picture in which something rushes past: -1 is its left and its lower side, 1 the right and the upper one. */
	double left;
	double low;
	double right;
	double up;

	private int[] copies = new int[0];
	private int[] partners = new int[0];

	/**
	 * Spreads what rushes past.
	 *
	 * @param now  the boxes in one picture
	 * @param then the boxes in the next one, a little earlier
	 * @param wide what the camera sees beside its middle, as the tangent of the angle
	 * @param high the same above its middle
	 * @param room there may be so many boxes at most
	 * @return whether anything rushes past; if not, nothing is made
	 */
	boolean smear(Moment now, Moment then, PhoenixStory.Camera camera, double wide, double high, int room) {
		if (copies.length < now.count) {
			copies = new int[now.rows.length / BoxList.ROW];
			partners = new int[copies.length];
		}
		double[] basis = camera.basis();
		double[] eye = camera.eye();
		left = 1.0;
		low = 1.0;
		right = -1.0;
		up = -1.0;
		int all = 0;
		int fast = 0;
		int next = 0;
		for (int i = 0; i < now.count; i++) {
			int row = i * BoxList.ROW;
			int same = find(now.rows, row, then, next);
			copies[i] = 1;
			if (same < 0) {
				continue;
			}
			next = same + 1;
			partners[i] = same;
			double jump = look(now.rows, row, then.rows, same * BoxList.ROW, basis, eye, wide, high);
			if (jump >= FAST && jump <= OTHER) {
				copies[i] = (int) Math.clamp(Math.ceil(jump / STEP), 2.0, MOST);
				cover(now.rows, row, then.rows, same * BoxList.ROW, basis, eye, wide, high);
				fast++;
				all += copies[i];
			}
		}
		if (fast == 0) {
			return false;
		}
		// The originals of those that throw a shadow are kept as well.
		int spare = Math.max(0, room - now.count);
		if (all > spare) {
			fast = 0;
			all = 0;
			double less = Math.max(0.0, (spare - 1.0) / sum(now.count));
			for (int i = 0; i < now.count; i++) {
				if (copies[i] > 1) {
					copies[i] = Math.max(1, (int) (copies[i] * less));
					if (copies[i] > 1) {
						fast++;
						all += copies[i];
					}
				}
			}
			if (fast == 0) {
				return false;
			}
		}
		int length = (now.count + all) * BoxList.ROW;
		if (rows.length < length) {
			rows = new float[length + length / 2];
		}
		count = 0;
		keep(now, 0, now.solid, true);
		hidden = count;
		keep(now, 0, now.solid, false);
		solid = count;
		keep(now, now.solid, now.count, false);
		still = count;
		for (int i = 0; i < now.count; i++) {
			if (copies[i] > 1) {
				spread(now.rows, i * BoxList.ROW, then.rows, partners[i] * BoxList.ROW, copies[i]);
			}
		}
		return true;
	}

	private int sum(int until) {
		int sum = 0;
		for (int i = 0; i < until; i++) {
			sum += copies[i] > 1 ? copies[i] : 0;
		}
		return sum;
	}

	/** Copies the boxes of a stretch that rush past, or those that do not. */
	private void keep(Moment now, int from, int until, boolean fast) {
		for (int i = from; i < until; i++) {
			if (copies[i] > 1 == fast) {
				System.arraycopy(now.rows, i * BoxList.ROW, rows, count++ * BoxList.ROW, BoxList.ROW);
			}
		}
	}

	private void spread(float[] now, int a, float[] then, int b, int many) {
		for (int copy = 0; copy < many; copy++) {
			int to = count++ * BoxList.ROW;
			System.arraycopy(now, a, rows, to, BoxList.ROW);
			float much = (float) copy / many;
			for (int part = 0; part < BoxList.TINT; part += 3) {
				float way = part == 0 ? 1.0F : way(now, a + part, then, b + part);
				for (int k = part; k < part + 3; k++) {
					rows[to + k] = now[a + k] + (way * then[b + k] - now[a + k]) * much;
				}
			}
			rows[to + BoxList.MADE_OF] += COPY * (copy + COPIES * many);
		}
	}

	/** The same box in the next picture: both lists have the same order, but in each some may be missing. -1 if it is not there. */
	static int find(float[] rows, int row, Moment then, int from) {
		for (int i = from; i < then.count; i++) {
			if (then.rows[i * BoxList.ROW + BoxList.SEED] == rows[row + BoxList.SEED]) {
				return i;
			}
		}
		return -1;
	}

	/** How far a box jumps, in heights of the picture; 0 if it is not to be seen or needs no help. */
	private static double look(float[] now, int row, float[] then, int same, double[] basis, double[] eye, double wide, double high) {
		double x = now[row] - eye[0];
		double y = now[row + 1] - eye[1];
		double z = now[row + 2] - eye[2];
		double far = -(basis[6] * x + basis[7] * y + basis[8] * z);
		double a = reach(now, row, 3);
		double b = reach(now, row, 6);
		double c = reach(now, row, 9);
		double reach = a + b + c;
		if (far < -reach || Math.abs(basis[0] * x + basis[1] * y + basis[2] * z) > wide * Math.max(0.0, far) + reach * (1.0 + wide)
				|| Math.abs(basis[3] * x + basis[4] * y + basis[5] * z) > high * Math.max(0.0, far) + reach * (1.0 + high)) {
			return 0.0;
		}
		double jump = jump(now, row, then, same);
		double seen = 1.0 / (2.0 * high * Math.max(0.4, far));
		return reach * seen < SPECK && jump < 2.0 * Math.min(a, Math.min(b, c)) ? 0.0 : jump * seen;
	}

	/** Makes the part of the picture in which something rushes past big enough for a box and its way. */
	private void cover(float[] now, int row, float[] then, int same, double[] basis, double[] eye, double wide, double high) {
		double x = now[row] - eye[0];
		double y = now[row + 1] - eye[1];
		double z = now[row + 2] - eye[2];
		double reach = reach(now, row, 3) + reach(now, row, 6) + reach(now, row, 9) + jump(now, row, then, same);
		double far = -(basis[6] * x + basis[7] * y + basis[8] * z);
		double near = Math.max(1.0E-3, far - reach);
		far += reach;
		double beside = basis[0] * x + basis[1] * y + basis[2] * z;
		double above = basis[3] * x + basis[4] * y + basis[5] * z;
		left = Math.min(left, Math.max(-1.0, side(beside - reach, near, far, wide)));
		right = Math.max(right, Math.min(1.0, -side(-beside - reach, near, far, wide)));
		low = Math.min(low, Math.max(-1.0, side(above - reach, near, far, high)));
		up = Math.max(up, Math.min(1.0, -side(-above - reach, near, far, high)));
	}

	/** Where something is seen at most that is so far to the left and somewhere between near and far. */
	private static double side(double left, double near, double far, double wide) {
		return left / ((left < 0.0 ? near : far) * wide);
	}

	/** A box looks the same if an axis points the other way: 1, or -1 if it does. */
	static float way(float[] now, int a, float[] then, int b) {
		return now[a] * then[b] + now[a + 1] * then[b + 1] + now[a + 2] * then[b + 2] < 0.0F ? -1.0F : 1.0F;
	}

	/** How far the middle of a side moves at most, in blocks. */
	private static double jump(float[] now, int a, float[] then, int b) {
		double x = then[b] - now[a];
		double y = then[b + 1] - now[a + 1];
		double z = then[b + 2] - now[a + 2];
		double most = 0.0;
		for (int axis = 3; axis < BoxList.TINT; axis += 3) {
			float way = way(now, a + axis, then, b + axis);
			double p = way * then[b + axis] - now[a + axis];
			double q = way * then[b + axis + 1] - now[a + axis + 1];
			double r = way * then[b + axis + 2] - now[a + axis + 2];
			most = Math.max(most, p * p + q * q + r * r + 2.0 * Math.abs(x * p + y * q + z * r));
		}
		return Math.sqrt(x * x + y * y + z * z + most);
	}

	private static double reach(float[] rows, int row, int axis) {
		double x = rows[row + axis];
		double y = rows[row + axis + 1];
		double z = rows[row + axis + 2];
		return Math.sqrt(x * x + y * y + z * z);
	}
}
