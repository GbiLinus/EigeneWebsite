package dev.rngdropfx.fx;

import java.util.List;

/**
 * Turns film time (what the clock says) into story time (how far the action has moved). Outside
 * its segments the two run at the same speed. Inside a segment the action slows down to a given
 * speed and comes back, with soft ramps, the way an editor ramps the speed of a shot: 0 holds the
 * action still for a moment (the stop on a hit), 0.25 is slow motion.
 */
final class TimeWarp {
	/**
	 * @param start   film time the slowest speed is reached
	 * @param end     film time the slowest speed ends
	 * @param speed   story seconds per film second in between
	 * @param rampIn  seconds before {@code start} in which the speed falls
	 * @param rampOut seconds after {@code end} in which it comes back
	 */
	record Segment(float start, float end, float speed, float rampIn, float rampOut) {
		/** A stop on a hit: the action holds still for {@code length} seconds. */
		static Segment hold(float at, float length) {
			return new Segment(at, at + length, 0.0F, 0.0F, 0.0F);
		}
	}

	private static final float STEP = 0.001F;

	private final List<Segment> segments;
	private final float[] table;

	TimeWarp(List<Segment> segments, float length) {
		this.segments = List.copyOf(segments);
		int steps = Math.max(1, (int) Math.ceil(length / STEP)) + 1;
		this.table = new float[steps + 1];
		// Before the first segment the story runs like the clock; no need to ask in each of the thousands of steps.
		float first = Float.MAX_VALUE;
		for (Segment segment : segments) {
			first = Math.min(first, segment.start() - segment.rampIn());
		}
		float story = 0.0F;
		for (int i = 1; i <= steps; i++) {
			// The middle of the step, so a hold that starts on a step boundary is not half missed.
			float t = (i - 0.5F) * STEP;
			story += t < first ? STEP : STEP * speed(t);
			table[i] = story;
		}
	}

	/** Lets Java see the long loop of the table once, so that it runs at full speed when a film needs one. Any thread. */
	static void warmUp() {
		for (int i = 0; i < 4; i++) {
			new TimeWarp(List.of(new Segment(1.0F, 21.0F, 0.08F, 0.3F, 0.0F), Segment.hold(0.5F, 0.1F)), 16.0F);
		}
	}

	/** How fast the story runs at film time {@code t}: 1 normally, less inside a segment. */
	float speed(float t) {
		float speed = 1.0F;
		for (Segment segment : segments) {
			float weight;
			if (t >= segment.start() && t < segment.end()) {
				weight = 1.0F;
			} else if (t < segment.start() && t >= segment.start() - segment.rampIn()) {
				weight = smooth((t - (segment.start() - segment.rampIn())) / segment.rampIn());
			} else if (t >= segment.end() && t < segment.end() + segment.rampOut()) {
				weight = 1.0F - smooth((t - segment.end()) / segment.rampOut());
			} else {
				continue;
			}
			speed = Math.min(speed, 1.0F + (segment.speed() - 1.0F) * weight);
		}
		return speed;
	}

	/** Story time at film time {@code t}. Past the end of the table it runs on at full speed. */
	float story(float t) {
		if (t <= 0.0F) {
			return t;
		}
		float index = t / STEP;
		int i = (int) index;
		if (i >= table.length - 1) {
			return table[table.length - 1] + (t - (table.length - 1) * STEP);
		}
		float f = index - i;
		return table[i] + (table[i + 1] - table[i]) * f;
	}

	private static float smooth(float x) {
		x = Math.max(0.0F, Math.min(1.0F, x));
		return x * x * (3.0F - 2.0F * x);
	}
}
