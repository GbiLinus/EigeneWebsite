package dev.rngdropfx.fx;

/**
 * The timing of a Dragon Crash, free of Minecraft classes so it can be tested.
 *
 * <p>The round starts with your stake: the Summoning Eyes you placed light up one by one.
 * Then comes a short betting phase. Then the multiplier climbs like in the
 * Crash game, {@code m(t) = e^(RATE * t)}, at the same speed for every drop, so its height does
 * not give the result away early. At the target it crashes, then the loot is revealed.
 * A 100x drop flies for about 13 seconds; a Pearlescent Dye at 1000x for about 19.
 */
final class CrashTimeline {
	enum Phase {
		EYES, BETTING, FLIGHT, CRASH, REVEAL, OUTRO, DONE
	}

	/** Growth rate of the multiplier per second: it doubles about every 1.9 seconds. */
	static final float RATE = 0.36F;
	static final float BETTING = 2.4F;
	/** Before the first eye lights up. */
	static final float EYES_LEAD = 0.45F;
	/** Between two eyes. */
	static final float EYE_STEP = 0.3F;
	/** After the last eye, so the count can be read. */
	static final float EYES_HOLD = 1.1F;
	static final float CRASH_HOLD = 1.5F;
	static final float REVEAL = 4.8F;
	static final float MIN_REVEAL = 2.4F;
	static final float OUTRO = 0.8F;
	static final float FADE_IN = 0.35F;

	/** Multipliers that get a pop and a sound when the line passes them. */
	static final float[] MILESTONES = {2.0F, 5.0F, 10.0F, 25.0F, 50.0F, 75.0F, 100.0F, 250.0F, 500.0F, 1000.0F};

	/** Each call of {@link #hurry} moves the flight this many seconds ahead: about 3x speed at 20 calls per second. */
	static final float HURRY_STEP = 0.1F;

	private float target;
	private final int eyes;
	private final float bettingStart;
	private final float flightStart;
	private float crashStart;
	private float revealStart;
	private float outroStart;
	/** Added to the real time: skipping jumps ahead. */
	private float shift;

	CrashTimeline(float target) {
		this(target, 0);
	}

	/** @param eyes your Summoning Eyes, shown first; 0 leaves that part out */
	CrashTimeline(float target, int eyes) {
		this.eyes = Math.max(0, Math.min(8, eyes));
		this.bettingStart = eyesDuration(this.eyes);
		this.flightStart = bettingStart + BETTING;
		setTarget(target);
	}

	/** How long the eyes light up: a short lead, one step per eye and a hold. 0 without eyes. */
	static float eyesDuration(int eyes) {
		return eyes <= 0 ? 0.0F : EYES_LEAD + eyes * EYE_STEP + EYES_HOLD;
	}

	int eyes() {
		return eyes;
	}

	/** How many of your eyes are lit at this time. */
	int eyesLit(float time) {
		if (eyes <= 0) {
			return 0;
		}
		float t = effective(time);
		if (t >= bettingStart) {
			return eyes;
		}
		int lit = (int) Math.floor((t - EYES_LEAD) / EYE_STEP) + 1;
		return Math.max(0, Math.min(eyes, lit));
	}

	/** Seconds since eye number {@code index} (from 0) lit up; negative before. */
	float sinceEyeLit(float time, int index) {
		return effective(time) - (EYES_LEAD + index * EYE_STEP);
	}

	/** Seconds since the betting started; negative while the eyes light up. */
	float sinceBetting(float time) {
		return effective(time) - bettingStart;
	}

	private void setTarget(float value) {
		target = Math.max(1.01F, value);
		crashStart = flightStart + flightTime(target);
		revealStart = crashStart + CRASH_HOLD;
		outroStart = revealStart + REVEAL;
	}

	/**
	 * More loot arrived before the crash: the line now flies up to the higher target.
	 *
	 * @return true if the round could take it (it has not crashed yet)
	 */
	boolean raise(float time, float newTarget) {
		if (effective(time) >= crashStart) {
			return false;
		}
		if (newTarget > target) {
			setTarget(newTarget);
		}
		return true;
	}

	/** True until the line crashes: more loot can still join the round. */
	boolean canRaise(float time) {
		return effective(time) < crashStart;
	}

	/** Seconds the line needs from 1.00x to {@code target}. */
	static float flightTime(float target) {
		return (float) Math.log(Math.max(1.0F, target)) / RATE;
	}

	/** The multiplier {@code seconds} after take-off, without the crash. */
	static float multiplierAfter(float seconds) {
		return (float) Math.exp(RATE * Math.max(0.0F, seconds));
	}

	float target() {
		return target;
	}

	private float effective(float time) {
		return time + shift;
	}

	Phase phaseAt(float time) {
		float t = effective(time);
		if (t < bettingStart) {
			return Phase.EYES;
		}
		if (t < flightStart) {
			return Phase.BETTING;
		}
		if (t < crashStart) {
			return Phase.FLIGHT;
		}
		if (t < revealStart) {
			return Phase.CRASH;
		}
		if (t < outroStart) {
			return Phase.REVEAL;
		}
		if (t < outroStart + OUTRO) {
			return Phase.OUTRO;
		}
		return Phase.DONE;
	}

	boolean isDone(float time) {
		return phaseAt(time) == Phase.DONE;
	}

	/** Seconds since take-off, at most the whole flight; 0 while betting. */
	float flightSeconds(float time) {
		float t = effective(time);
		return Math.max(0.0F, Math.min(t, crashStart) - flightStart);
	}

	/** The multiplier on screen: 1.00x while betting, the target from the crash on. */
	float multiplierAt(float time) {
		if (effective(time) >= crashStart) {
			return target;
		}
		return Math.min(target, multiplierAfter(flightSeconds(time)));
	}

	/** Seconds left until take-off, for the "starts in" label. */
	float bettingLeft(float time) {
		return Math.max(0.0F, flightStart - effective(time));
	}

	/** Seconds since the crash; negative before it. */
	float sinceCrash(float time) {
		return effective(time) - crashStart;
	}

	/** Seconds since the reveal started; negative before it. */
	float sinceReveal(float time) {
		return effective(time) - revealStart;
	}

	/** 0 before the round, 1 while it runs, back to 0 in the outro. */
	float visibility(float time) {
		float t = effective(time);
		float in = FxMath.clamp01(time / FADE_IN);
		float out = 1.0F - FxMath.clamp01((t - outroStart) / OUTRO);
		return Math.min(in, out);
	}

	/** Share of the round that has played, 0..1. */
	float progress(float time) {
		return FxMath.clamp01(effective(time) / (outroStart + OUTRO));
	}

	/**
	 * Another animation waits. It is called every tick while one waits: the eyes and the betting end at once,
	 * the flight runs about three times as fast, and the reveal is cut to {@link #MIN_REVEAL}.
	 */
	void hurry(float time) {
		float t = effective(time);
		if (t >= outroStart) {
			return;
		}
		if (t < flightStart) {
			shift += flightStart - t;
		} else if (t < crashStart) {
			shift += Math.min(HURRY_STEP, crashStart - t);
		}
		t = effective(time);
		float revealEnd = Math.max(t, revealStart) + MIN_REVEAL;
		outroStart = Math.min(outroStart, revealEnd);
	}

	/** The skip key: before the crash it jumps to the crash, later to the outro. */
	void skip(float time) {
		float t = effective(time);
		if (t < crashStart) {
			shift += crashStart - t;
			return;
		}
		if (t < outroStart) {
			outroStart = t;
		}
	}

	/** Every milestone above {@code from} and up to {@code to}, in order. */
	static float[] milestonesBetween(float from, float to) {
		int count = 0;
		for (float milestone : MILESTONES) {
			if (milestone > from && milestone <= to) {
				count++;
			}
		}
		float[] result = new float[count];
		int index = 0;
		for (float milestone : MILESTONES) {
			if (milestone > from && milestone <= to) {
				result[index++] = milestone;
			}
		}
		return result;
	}

	/** Seconds between two ticks of the flight sound: faster the higher it goes. */
	static float tickInterval(float multiplier) {
		float interval = 0.5F / (1.0F + 0.55F * (float) Math.log(Math.max(1.0F, multiplier)));
		return Math.max(0.09F, interval);
	}

	/** Top of the graph for this multiplier: always some room above the line, at least 2x. */
	/**
	 * Where a multiplier stands on the loot ladder, as a row index: 0 is the top row, {@code rows.length - 1}
	 * the bottom row and {@code rows.length} is 1x, below the ladder. Between two rows it moves in log steps.
	 *
	 * @param rows the multipliers of the rows, from the highest at the top to the lowest
	 */
	static float ladderPosition(float multiplier, float[] rows) {
		int last = rows.length - 1;
		if (multiplier >= rows[0]) {
			return 0.0F;
		}
		for (int i = 0; i < last; i++) {
			if (multiplier >= rows[i + 1]) {
				return i + (float) (Math.log(rows[i] / multiplier) / Math.log(rows[i] / rows[i + 1]));
			}
		}
		if (multiplier <= 1.0F) {
			return rows.length;
		}
		return last + (float) (Math.log(rows[last] / multiplier) / Math.log(rows[last]));
	}

	static float axisTop(float multiplier) {
		return Math.max(2.0F, 1.0F + (multiplier - 1.0F) * 1.25F);
	}

	/** Right end of the graph in seconds of flight: at least 6, then always a bit ahead of the line. */
	static float axisSeconds(float seconds) {
		return Math.max(6.0F, seconds * 1.12F);
	}

	/** The lowest grid line above 1x: the first multiple of {@code step}, so the lines read 20x, 40x, 60x. */
	static float firstGridLine(float step) {
		return (float) (Math.floor(1.0 / step + 1.0E-4) + 1.0) * step;
	}

	/** A round step for the grid lines of the multiplier axis, so there are 3 to 6 of them. */
	static float gridStep(float axisTop) {
		float span = Math.max(1.0F, axisTop - 1.0F);
		float[] steps = {0.25F, 0.5F, 1.0F, 2.0F, 5.0F, 10.0F, 20.0F, 25.0F, 50.0F, 100.0F, 200.0F, 250.0F, 500.0F};
		for (float step : steps) {
			if (span / step <= 5.0F) {
				return step;
			}
		}
		return 500.0F;
	}
}
