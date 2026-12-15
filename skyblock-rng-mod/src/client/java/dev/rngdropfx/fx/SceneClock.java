package dev.rngdropfx.fx;

import java.util.Arrays;

/**
 * The schedule of a scene, in seconds of animation time: a row of named parts that play one after
 * another. One part is the reveal of the drop; the last part is always the outro, in which the scene
 * fades back into the game.
 *
 * <p>Another animation waiting shortens the reveal (never below {@code minReveal}); the skip key
 * starts the outro at once. Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class SceneClock {
	private final String[] names;
	private final float[] starts;
	private final float[] lengths;
	private final int reveal;
	private final int outro;
	private final float minReveal;
	private float outroStart;

	/**
	 * @param names     the parts in order; the last one is the outro
	 * @param lengths   seconds per part, as many as names
	 * @param reveal    index of the part in which the drop is shown
	 * @param minReveal a hurried reveal still lasts this long
	 */
	SceneClock(String[] names, float[] lengths, int reveal, float minReveal) {
		if (names.length != lengths.length || names.length < 2) {
			throw new IllegalArgumentException("Every part needs a length, and there must be an outro");
		}
		if (reveal < 0 || reveal >= names.length - 1) {
			throw new IllegalArgumentException("The reveal must come before the outro");
		}
		this.names = names.clone();
		this.lengths = lengths.clone();
		this.starts = new float[names.length];
		float at = 0.0F;
		for (int i = 0; i < names.length; i++) {
			starts[i] = at;
			at += Math.max(0.0F, lengths[i]);
		}
		this.reveal = reveal;
		this.outro = names.length - 1;
		this.minReveal = minReveal;
		this.outroStart = starts[outro];
	}

	/** Index of the part playing at {@code t}; the number of parts once the scene is over. */
	int partAt(float t) {
		if (t >= outroStart + lengths[outro]) {
			return names.length;
		}
		if (t >= outroStart) {
			return outro;
		}
		int part = 0;
		for (int i = 0; i < outro; i++) {
			if (t >= starts[i]) {
				part = i;
			}
		}
		return part;
	}

	/** Name of the part playing at {@code t}, or "DONE". */
	String phaseAt(float t) {
		int part = partAt(t);
		return part >= names.length ? "DONE" : names[part];
	}

	/** Index of a part by its name, or -1. */
	int indexOf(String name) {
		return Arrays.asList(names).indexOf(name);
	}

	boolean isDone(float t) {
		return partAt(t) >= names.length;
	}

	/** Seconds since the part began; negative before it. The outro counts from its (maybe moved) start. */
	float since(int part, float t) {
		return t - start(part);
	}

	/** Share of the part that has played, 0..1. */
	float local(int part, float t) {
		float length = part == outro ? lengths[outro] : lengths[part];
		return length <= 0.0F ? (t >= start(part) ? 1.0F : 0.0F) : FxMath.clamp01((t - start(part)) / length);
	}

	float start(int part) {
		return part == outro ? outroStart : starts[part];
	}

	float length(int part) {
		return lengths[part];
	}

	/** How strongly the scene covers the game: it fades in over the first part and out in the outro. */
	float cover(float t) {
		if (t < 0.0F) {
			return 0.0F;
		}
		if (t < outroStart) {
			return lengths[0] <= 0.0F ? 1.0F : FxMath.clamp01(t / lengths[0]);
		}
		return 1.0F - FxMath.clamp01((t - outroStart) / lengths[outro]);
	}

	/** 1 while the drop is shown, falling to 0 in the outro; 0 before the reveal. */
	float revealVisibility(float t) {
		if (t < starts[reveal]) {
			return 0.0F;
		}
		return 1.0F - FxMath.clamp01((t - outroStart) / lengths[outro]);
	}

	float sinceReveal(float t) {
		return t - starts[reveal];
	}

	/** Another animation is waiting: play on, but shorten the reveal. */
	void hurry(float t) {
		if (t >= outroStart) {
			return;
		}
		outroStart = Math.min(outroStart, Math.max(t + 1.0F, starts[reveal] + minReveal));
	}

	/** The skip key: fade out now. */
	void skip(float t) {
		if (t < outroStart) {
			outroStart = Math.max(0.0F, t);
		}
	}

	float duration() {
		return outroStart + lengths[outro];
	}

	float progress(float t) {
		return FxMath.clamp01(t / duration());
	}
}
