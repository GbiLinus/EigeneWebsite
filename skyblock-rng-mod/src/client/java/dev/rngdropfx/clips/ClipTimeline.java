package dev.rngdropfx.clips;

/**
 * Turns pictures taken at uneven moments into a film with an even frame rate: every frame of the film
 * shows the newest picture that was on screen at its moment. A picture that is shown again is marked,
 * so the file can repeat it instead of storing it twice.
 */
public final class ClipTimeline {
	private ClipTimeline() {
	}

	/**
	 * @param pictureNanos when each picture was on screen, oldest first
	 * @param start        the clip's first moment
	 * @param end          the clip's last moment
	 * @param fps          frames per second of the film
	 * @return for each film frame the index of its picture, or -1 before the first picture
	 */
	public static int[] frames(long[] pictureNanos, long start, long end, int fps) {
		int count = (int) Math.max(1L, (end - start) * fps / 1_000_000_000L);
		int[] result = new int[count];
		int picture = -1;
		for (int i = 0; i < count; i++) {
			long at = start + i * 1_000_000_000L / fps;
			while (picture + 1 < pictureNanos.length && pictureNanos[picture + 1] <= at) {
				picture++;
			}
			// Before the first picture the film shows the first one.
			result[i] = picture < 0 ? (pictureNanos.length > 0 ? 0 : -1) : picture;
		}
		return result;
	}
}
