package dev.rngdropfx.clips;

/**
 * The last seconds of the microphone: 16-bit mono samples in a circle, and when the newest one was
 * recorded, so any moment in {@link System#nanoTime()} terms can be found again.
 */
public final class PcmRing {
	private final short[] samples;
	private final int sampleRate;
	/** How many samples were written in total; the newest one has index {@code written - 1}. */
	private long written;
	/** When the newest sample was recorded. */
	private long newestNanos;

	public PcmRing(int sampleRate, float seconds) {
		this.sampleRate = sampleRate;
		this.samples = new short[Math.max(sampleRate, Math.round(sampleRate * seconds))];
	}

	public int sampleRate() {
		return sampleRate;
	}

	/**
	 * Adds samples that were recorded just now.
	 *
	 * @param endNanos when the last of them was recorded
	 */
	public synchronized void write(short[] chunk, int count, long endNanos) {
		for (int i = 0; i < count; i++) {
			samples[(int) ((written + i) % samples.length)] = chunk[i];
		}
		written += count;
		newestNanos = endNanos;
	}

	/** The samples between two moments; silence where nothing was recorded. */
	public synchronized short[] between(long from, long to) {
		int count = (int) Math.max(0L, Math.round((to - from) / 1.0E9 * sampleRate));
		short[] result = new short[count];
		if (written == 0L) {
			return result;
		}
		long oldestKept = Math.max(0L, written - samples.length);
		// Index of the sample recorded at "from": the newest sample covers the last 1/rate seconds before newestNanos.
		long first = written - Math.round((newestNanos - from) / 1.0E9 * sampleRate);
		for (int i = 0; i < count; i++) {
			long index = first + i;
			if (index >= oldestKept && index < written) {
				result[i] = samples[(int) (index % samples.length)];
			}
		}
		return result;
	}

	public synchronized void clear() {
		written = 0L;
		newestNanos = 0L;
	}

	/** How loud the newest tenth of a second is, 0 to 1; for the level meter in the menu. */
	public synchronized float level() {
		int count = (int) Math.min(written, sampleRate / 10);
		int peak = 0;
		for (int i = 0; i < count; i++) {
			long index = written - 1 - i;
			peak = Math.max(peak, Math.abs((int) samples[(int) (index % samples.length)]));
		}
		return peak / 32768.0F;
	}

	/** When the newest sample was recorded, or 0 if nothing was. */
	public synchronized long newestNanos() {
		return newestNanos;
	}
}
