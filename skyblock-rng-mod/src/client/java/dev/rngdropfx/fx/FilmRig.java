package dev.rngdropfx.fx;

/**
 * The parts of a film camera's life that are the same in every scene: smooth noise for a camera
 * held in the hand, a shake that follows the trauma of a hit, and the speed curves of camera moves.
 * All of it is a pure function of time, so a scene can be drawn at any moment, several times per
 * frame for the motion blur, and always looks the same.
 */
final class FilmRig {
	private FilmRig() {
	}

	/**
	 * Smooth noise in -1..1: random values on whole numbers, joined by a curve that is smooth in
	 * value and slope. Unlike a sine it never repeats, so a handheld camera does not swing.
	 */
	static float noise(float x, int seed) {
		int i = (int) Math.floor(x);
		float f = x - i;
		float a = lattice(i, seed);
		float b = lattice(i + 1, seed);
		float u = f * f * f * (f * (f * 6.0F - 15.0F) + 10.0F);
		return a + (b - a) * u;
	}

	private static float lattice(int i, int seed) {
		int h = i * 374761393 + seed * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 32767.5F - 1.0F;
	}

	/**
	 * A camera held by hand: slow drift in yaw, pitch and roll, in radians.
	 *
	 * @param amount 1 is a calm operator, 2 a nervous one
	 */
	static float[] handheld(float t, float amount) {
		float yaw = 0.006F * noise(t * 0.7F, 11) + 0.002F * noise(t * 2.3F, 12);
		float pitch = 0.005F * noise(t * 0.6F, 21) + 0.0015F * noise(t * 2.1F, 22);
		float roll = 0.004F * noise(t * 0.5F, 31);
		return new float[] {yaw * amount, pitch * amount, roll * amount};
	}

	/**
	 * The shake of a hit. The trauma (0..1) is squared, so small hits barely move the picture and
	 * big ones throw it around; the offsets come from fast noise.
	 *
	 * @return x, y offset in stage units and roll in radians
	 */
	static float[] shake(float t, float trauma) {
		float s = Math.max(0.0F, Math.min(1.0F, trauma));
		s *= s;
		return new float[] {7.0F * s * noise(t * 28.0F, 41), 5.0F * s * noise(t * 28.0F, 42), 0.05F * s * noise(t * 24.0F, 43)};
	}

	/** Trauma left from a hit of {@code strength} that landed {@code since} seconds ago and fades in {@code length}. */
	static float trauma(float since, float strength, float length) {
		if (since < 0.0F || since >= length) {
			return 0.0F;
		}
		return strength * (1.0F - since / length);
	}

	/**
	 * A whip move: it starts slow, rushes through the middle and settles softly, like a camera
	 * swung by hand and caught again.
	 */
	static float whip(float u) {
		u = Math.max(0.0F, Math.min(1.0F, u));
		if (u < 0.35F) {
			float a = u / 0.35F;
			return 0.25F * a * a * a;
		}
		float b = (u - 0.35F) / 0.65F;
		return 0.25F + 0.75F * (1.0F - (float) Math.pow(1.0F - b, 4.0));
	}

	/** How fast a whip moves at {@code u}, relative to its average: for the motion blur. */
	static float whipSpeed(float u) {
		float d = 0.002F;
		return (whip(u + d) - whip(u - d)) / (2.0F * d);
	}

	/** Soft in, soft out. */
	static float smooth(float u) {
		u = Math.max(0.0F, Math.min(1.0F, u));
		return u * u * (3.0F - 2.0F * u);
	}

	/** Fast out, long soft landing. */
	static float settle(float u) {
		u = Math.max(0.0F, Math.min(1.0F, u));
		return 1.0F - (float) Math.pow(1.0F - u, 3.0);
	}

	static float lerp(float a, float b, float u) {
		return a + (b - a) * u;
	}

	/** Mixes two angles the short way round. */
	static float lerpAngle(float a, float b, float u) {
		float d = (float) Math.atan2(Math.sin(b - a), Math.cos(b - a));
		return a + d * u;
	}
}
