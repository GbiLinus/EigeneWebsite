package dev.rngdropfx.hud;

/**
 * Estimates the server's ticks per second from the time updates it sends. A server sends its game
 * time about once a second (every 20 ticks); how far the game time moved in the real time between
 * the updates is the tick rate. The last few updates are kept, so one late packet does not make the
 * number jump. When the updates stop coming (a frozen server), the silence counts too, so the number
 * falls instead of staying at the last good value.
 *
 * <p>Pure and thread safe; times are given by the caller, so it is unit tested.
 */
public final class TickRateMeter {
	/** The fastest a normal server runs. */
	public static final float MAX_TPS = 20.0F;
	private static final int SAMPLES = 12;
	private static final long NANOS = 1_000_000_000L;
	/** A jump this big (ticks) is a world change or a time set, not a tick. */
	private static final long MAX_TICK_JUMP = 20L * 60L;
	/** After this long without an update the old updates say nothing any more. */
	private static final long STALE_NANOS = 30L * NANOS;

	private final long[] ticks = new long[SAMPLES];
	private final long[] nanos = new long[SAMPLES];
	private int count;
	private int newest = -1;

	/** A time update arrived: the server's game time and the local clock, in nanoseconds. */
	public synchronized void onTime(long gameTime, long nowNanos) {
		if (count > 0) {
			long lastTick = ticks[newest];
			long lastNanos = nanos[newest];
			if (gameTime == lastTick) {
				return;
			}
			if (gameTime < lastTick || gameTime - lastTick > MAX_TICK_JUMP || nowNanos - lastNanos > STALE_NANOS || nowNanos <= lastNanos) {
				reset();
			}
		}
		newest = (newest + 1) % SAMPLES;
		ticks[newest] = gameTime;
		nanos[newest] = nowNanos;
		count = Math.min(SAMPLES, count + 1);
	}

	/**
	 * Ticks per second at {@code nowNanos}, from 0 to {@link #MAX_TPS}, or NaN while there are not
	 * yet two updates a second apart.
	 */
	public synchronized float tps(long nowNanos) {
		if (count < 2) {
			return Float.NaN;
		}
		int oldest = (newest - count + 1 + SAMPLES) % SAMPLES;
		long tickSpan = ticks[newest] - ticks[oldest];
		double seconds = (nanos[newest] - nanos[oldest]) / (double) NANOS;
		if (seconds < 0.9) {
			return Float.NaN;
		}
		// An update is due about every second; a longer silence means the server is not ticking.
		double silence = (nowNanos - nanos[newest]) / (double) NANOS;
		if (silence > 2.5) {
			seconds += silence - 1.0;
		}
		double tps = tickSpan / seconds;
		return (float) Math.max(0.0, Math.min(MAX_TPS, tps));
	}

	public synchronized void reset() {
		count = 0;
		newest = -1;
	}
}
