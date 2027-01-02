package dev.rngdropfx.hud;

/**
 * How the selection frame of the hotbar moves to a new slot: a spring that is a little soft, so the
 * frame shoots slightly past the slot and settles back, and how the item in the new slot pops up.
 * Pure maths, unit tested.
 */
public final class HotbarMotion {
	/** Spring stiffness (1/s²): higher arrives sooner. */
	static final float STIFFNESS = 420.0F;
	/** Share of critical damping: below 1 it overshoots a little. */
	static final float DAMPING_RATIO = 0.62F;
	/** Seconds the pop of a newly selected item lasts. */
	public static final float POP_SECONDS = 0.22F;
	private static final float STEP = 1.0F / 240.0F;

	private float position = Float.NaN;
	private float velocity;
	private float pop = 1.0F;
	private int target = -1;

	/**
	 * Moves on by {@code seconds} towards {@code slot}.
	 *
	 * @param animate false puts the frame on the slot at once
	 * @return the frame's position in slots (fractions between two slots while it slides)
	 */
	public float update(int slot, float seconds, boolean animate) {
		if (slot != target) {
			if (target >= 0) {
				pop = 0.0F;
			}
			target = slot;
		}
		if (Float.isNaN(position) || !animate) {
			position = slot;
			velocity = 0.0F;
			pop = animate ? pop : 1.0F;
		}
		float dt = Math.max(0.0F, Math.min(0.1F, seconds));
		pop = Math.min(1.0F, pop + dt / POP_SECONDS);
		float damping = 2.0F * (float) Math.sqrt(STIFFNESS) * DAMPING_RATIO;
		while (dt > 0.0F) {
			float h = Math.min(STEP, dt);
			float force = -STIFFNESS * (position - slot) - damping * velocity;
			velocity += force * h;
			position += velocity * h;
			dt -= h;
		}
		if (Math.abs(position - slot) < 0.001F && Math.abs(velocity) < 0.01F) {
			position = slot;
			velocity = 0.0F;
		}
		return position;
	}

	/** Scale of the newly selected item: grows to about 1.2 and back to 1 while it pops. */
	public float popScale() {
		return popScale(pop);
	}

	static float popScale(float progress) {
		if (progress >= 1.0F) {
			return 1.0F;
		}
		float p = Math.max(0.0F, progress);
		return 1.0F + 0.22F * (float) Math.sin(Math.PI * p) * (1.0F - 0.35F * p);
	}

	/** Glow under the selection: bright while it moves, then a calm level. */
	public float glow() {
		return Math.min(1.0F, 0.55F + Math.abs(velocity) * 0.06F + 0.45F * (1.0F - Math.min(1.0F, pop)));
	}

	public float position() {
		return position;
	}
}
