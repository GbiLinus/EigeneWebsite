package dev.rngdropfx.fx;

/**
 * The schedule of the Phoenix flight, in seconds of animation time:
 *
 * <ol>
 * <li>DARKEN: the screen goes black.</li>
 * <li>FLIGHT: a burning phoenix flies across the screen on a rising and falling arc. It enters fast,
 * glides slowly through the middle and leaves fast.</li>
 * <li>IGNITE: the embers it left behind gather in the middle and catch fire.</li>
 * <li>REVEAL: the pet rises from the flames.</li>
 * <li>OUTRO: the black fades back into the game.</li>
 * </ol>
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class PhoenixTimeline {
	enum Phase {
		DARKEN, FLIGHT, IGNITE, REVEAL, OUTRO, DONE
	}

	static final float DARKEN = 0.7F;
	static final float FLIGHT = 3.4F;
	static final float IGNITE = 0.8F;
	static final float REVEAL = 5.2F;
	/** A hurried reveal still lasts this long. */
	static final float MIN_REVEAL = 2.2F;
	static final float OUTRO = 0.9F;

	private final float flightStart = DARKEN;
	private final float igniteStart = flightStart + FLIGHT;
	private final float revealStart = igniteStart + IGNITE;
	private float outroStart = revealStart + REVEAL;

	Phase phaseAt(float t) {
		if (t >= outroStart + OUTRO) {
			return Phase.DONE;
		}
		if (t >= outroStart) {
			return Phase.OUTRO;
		}
		if (t >= revealStart) {
			return Phase.REVEAL;
		}
		if (t >= igniteStart) {
			return Phase.IGNITE;
		}
		if (t >= flightStart) {
			return Phase.FLIGHT;
		}
		return Phase.DARKEN;
	}

	boolean isDone(float t) {
		return phaseAt(t) == Phase.DONE;
	}

	/** Share of the flight that has passed, 0..1 (in time, not in distance). */
	float flightProgress(float t) {
		return FxMath.clamp01((t - flightStart) / FLIGHT);
	}

	float sinceFlight(float t) {
		return t - flightStart;
	}

	float sinceIgnite(float t) {
		return t - igniteStart;
	}

	float sinceReveal(float t) {
		return t - revealStart;
	}

	float flightStart() {
		return flightStart;
	}

	/** How black the screen is, 0..1: it darkens at the start and lightens in the outro. */
	float darkness(float t) {
		if (t < 0.0F) {
			return 0.0F;
		}
		if (t < outroStart) {
			return FxMath.clamp01(t / DARKEN);
		}
		return 1.0F - FxMath.clamp01((t - outroStart) / OUTRO);
	}

	/** Fade of the reveal: 1 while it is shown, falling to 0 in the outro. */
	float revealVisibility(float t) {
		if (t < revealStart) {
			return 0.0F;
		}
		return 1.0F - FxMath.clamp01((t - outroStart) / OUTRO);
	}

	/** Another animation is waiting: keep the flight, but shorten the reveal. */
	void hurry(float t) {
		if (t >= outroStart) {
			return;
		}
		outroStart = Math.min(outroStart, Math.max(t + 1.0F, revealStart + MIN_REVEAL));
	}

	/** The skip key: fade out now. */
	void skip(float t) {
		if (t < outroStart) {
			outroStart = Math.max(0.0F, t);
		}
	}

	float duration() {
		return outroStart + OUTRO;
	}

	float progress(float t) {
		return FxMath.clamp01(t / duration());
	}

	// ----- The flight path, in shares of the screen -----

	/**
	 * Horizontal share of the screen at flight progress {@code p}: from left of the screen to right of
	 * it, fast at the edges and slow in the middle.
	 */
	static float pathX(float p) {
		float eased = p + 0.08F * (float) Math.sin(Math.PI * 2.0 * p);
		return -0.2F + 1.4F * eased;
	}

	/** Vertical share of the screen: an arc that rises to its top in the middle. */
	static float pathY(float p) {
		return 0.64F - 0.3F * (float) Math.sin(Math.PI * p) + 0.025F * (float) Math.sin(Math.PI * 4.0 * p);
	}

	/** Direction of flight in radians on a screen of this size (0 = right, positive = downwards). */
	static float heading(float p, float width, float height) {
		float step = 0.004F;
		float a = Math.max(0.0F, p - step);
		float b = Math.min(1.0F, p + step);
		float dx = (pathX(b) - pathX(a)) * width;
		float dy = (pathY(b) - pathY(a)) * height;
		return (float) Math.atan2(dy, dx);
	}

	/** Wing beat: -1 = wings down, 1 = wings up. About 1.7 beats per second. */
	static float flap(float t) {
		return (float) Math.sin(t * Math.PI * 2.0 * 1.7);
	}
}
