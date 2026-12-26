package dev.rngdropfx.fx;

import java.util.Arrays;

/**
 * Finds the boxes of a film the camera can see and puts the near ones first. Then the graphics card works out hardly a
 * point of the picture twice: whatever lies behind comes later and is left out.
 *
 * <p>The order is a rough one, in steps of a few centimetres, which is all it takes. Plain arithmetic without Minecraft
 * classes.
 */
final class BoxSight {
	/** From the eye to {@link #FAR} there are so many steps. */
	private static final int STEPS = 512;
	private static final double FAR = 36.0;

	/** The boxes found the last time, by their number in the list. */
	int[] order;
	private int[] step;
	private final int[] starts = new int[STEPS + 1];

	/**
	 * @param room for so many boxes; it grows if there are more
	 */
	BoxSight(int room) {
		order = new int[room];
		step = new int[room];
	}

	/**
	 * Finds what the camera sees among a part of a list.
	 *
	 * @param from  the first box
	 * @param until the one after the last
	 * @param wide  what the camera sees beside its middle, as the tangent of the angle
	 * @param high  the same above its middle
	 * @param spare a box that lies so far beside the picture counts as well, in blocks
	 * @return how many boxes that are; {@link #order} says which
	 */
	int seen(float[] rows, int from, int until, PhoenixStory.Camera camera, double wide, double high, double spare) {
		start(until - from);
		double[] b = camera.basis();
		double[] eye = camera.eye();
		double wider = Math.sqrt(1.0 + wide * wide);
		double higher = Math.sqrt(1.0 + high * high);
		for (int i = from; i < until; i++) {
			int row = i * BoxList.ROW;
			double x = rows[row] - eye[0];
			double y = rows[row + 1] - eye[1];
			double z = rows[row + 2] - eye[2];
			double reach = reach(rows, row);
			double room = reach + spare;
			double far = -(b[6] * x + b[7] * y + b[8] * z);
			if (far > -room && Math.abs(b[0] * x + b[1] * y + b[2] * z) < wide * far + room * wider
					&& Math.abs(b[3] * x + b[4] * y + b[5] * z) < high * far + room * higher) {
				put(i - from, Math.sqrt(x * x + y * y + z * z) - reach);
			} else {
				step[i - from] = -1;
			}
		}
		return finish(from, until);
	}

	/** Puts all boxes of a part of a list into {@link #order}, the ones near the eye first. */
	int near(float[] rows, int from, int until, double[] eye) {
		start(until - from);
		for (int i = from; i < until; i++) {
			int row = i * BoxList.ROW;
			double x = rows[row] - eye[0];
			double y = rows[row + 1] - eye[1];
			double z = rows[row + 2] - eye[2];
			put(i - from, Math.sqrt(x * x + y * y + z * z) - reach(rows, row));
		}
		return finish(from, until);
	}

	/** From the middle of a box to its corners. */
	private static double reach(float[] rows, int row) {
		double sum = 0.0;
		for (int k = row + 3; k < row + 12; k++) {
			sum += (double) rows[k] * rows[k];
		}
		return Math.sqrt(sum);
	}

	private void start(int count) {
		if (order.length < count) {
			order = new int[count];
			step = new int[count];
		}
		Arrays.fill(starts, 0);
	}

	private void put(int box, double far) {
		int at = (int) Math.max(0.0, Math.min(STEPS - 1.0, far * (STEPS / FAR)));
		step[box] = at;
		starts[at + 1]++;
	}

	private int finish(int from, int until) {
		for (int i = 0; i < STEPS; i++) {
			starts[i + 1] += starts[i];
		}
		int count = starts[STEPS];
		for (int i = from; i < until; i++) {
			int at = step[i - from];
			if (at >= 0) {
				order[starts[at]++] = i;
			}
		}
		return count;
	}
}
