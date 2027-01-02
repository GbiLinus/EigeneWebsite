package dev.rngdropfx.fx;

/**
 * The schedule of a MovieMode film: when the opening titles, the 3-2-1 film leader, the
 * reveal of the item, the end credits and the final fade start. Pure logic without the game,
 * so it can be tested on its own. All times are seconds since the film started.
 *
 * <pre>
 * OPENING   bars slide in, the picture fades to black
 * TITLE     two title cards on black: "RNGesus presents", "a film by &lt;player&gt;"
 * COUNTDOWN film leader 3, 2, 1
 * REVEAL    cut to the world: the item rises and hits the middle ({@link #IMPACT} after the cut)
 * CREDITS   end credits roll up and stop on "THE END"
 * FINALE    fade to black, camera goes back to normal, fade back into the game
 * </pre>
 */
final class MovieTimeline {
	enum Phase {
		OPENING, TITLE, COUNTDOWN, REVEAL, CREDITS, FINALE, DONE
	}

	/** Bars slide in and the picture fades to black. */
	static final float OPENING = 0.9F;
	/** Bars slide in when there are no opening titles. */
	static final float BARS_ONLY = 0.45F;
	/** One title card, before the duration setting is applied. */
	static final float TITLE_CARD = 1.35F;
	static final int TITLE_CARDS = 2;
	/** One number of the film leader. Not scaled: a countdown must keep its beat. */
	static final float COUNT_STEP = 0.75F;
	static final int COUNT_FROM = 3;
	/** The item hits the middle this long after the cut; the same moment as in {@link Cutscene}. */
	static final float IMPACT = 1.5F;
	/** The reveal never gets shorter than this, so the name of the item can always be read. */
	static final float MIN_REVEAL = IMPACT + 2.5F;
	/** The film leaves the reveal this long before the next part, so its outro can play. */
	static final float REVEAL_OUTRO = 0.7F;
	/** "THE END" stays on screen this long at the end of the credits. */
	static final float CREDITS_HOLD = 1.6F;
	static final float CREDITS_MIN = CREDITS_HOLD + 3.0F;
	/** The fade at the very end: to black, a short hold, back to the game. */
	static final float FINALE = 1.5F;
	/** Within the finale: the moment the picture is fully black. The camera is put back here. */
	static final float FINALE_BLACK = 0.55F;
	static final float FINALE_HOLD = 0.15F;
	/** The picture fades in from black this fast after the countdown. */
	static final float CUT_IN = 0.25F;

	private final boolean intro;
	private final boolean credits;
	private final float titleCard;
	private final float titleStart;
	private final float countdownStart;
	private final float revealStart;
	private float creditsStart;
	private float finaleStart;
	private float end;
	private boolean creditsDropped;

	/**
	 * @param intro      play the opening titles and the countdown
	 * @param credits    play the end credits
	 * @param incarnate  the rarest tier: a longer reveal and longer credits
	 * @param multiplier the duration setting (0.3 to 3); the film never gets shorter than 0.6 of its length
	 */
	MovieTimeline(boolean intro, boolean credits, boolean incarnate, float multiplier) {
		float scale = Float.isFinite(multiplier) ? Math.max(0.6F, Math.min(3.0F, multiplier)) : 1.0F;
		this.intro = intro;
		this.credits = credits;
		this.titleCard = TITLE_CARD * scale;
		if (intro) {
			titleStart = OPENING;
			countdownStart = titleStart + TITLE_CARDS * titleCard;
			revealStart = countdownStart + COUNT_FROM * COUNT_STEP;
		} else {
			titleStart = 0.0F;
			countdownStart = 0.0F;
			revealStart = 0.0F;
		}
		float reveal = Math.max(MIN_REVEAL, (incarnate ? 8.0F : 6.5F) * scale);
		creditsStart = revealStart + reveal;
		float creditsLength = credits ? Math.max(CREDITS_MIN, (incarnate ? 7.5F : 6.5F) * scale) : 0.0F;
		finaleStart = creditsStart + creditsLength;
		end = finaleStart + FINALE;
	}

	boolean hasIntro() {
		return intro;
	}

	/** True while the end credits are part of the film; false if there are none or they were dropped. */
	boolean hasCredits() {
		return credits && !creditsDropped;
	}

	float titleCard() {
		return titleCard;
	}

	float titleStart() {
		return titleStart;
	}

	float countdownStart() {
		return countdownStart;
	}

	float revealStart() {
		return revealStart;
	}

	float impactAt() {
		return revealStart + IMPACT;
	}

	float creditsStart() {
		return creditsStart;
	}

	float finaleStart() {
		return finaleStart;
	}

	/** The moment the picture is fully black during the finale. */
	float blackAt() {
		return finaleStart + FINALE_BLACK;
	}

	float end() {
		return end;
	}

	/** How long the reveal lasts, i.e. the length of the scene drawn by {@link Cutscene}. */
	float revealLength() {
		return creditsStart - revealStart;
	}

	Phase phaseAt(float t) {
		if (t >= end) {
			return Phase.DONE;
		}
		if (t >= finaleStart) {
			return Phase.FINALE;
		}
		if (t >= creditsStart) {
			return Phase.CREDITS;
		}
		if (t >= revealStart) {
			return Phase.REVEAL;
		}
		if (t >= countdownStart) {
			return Phase.COUNTDOWN;
		}
		if (t >= titleStart) {
			return Phase.TITLE;
		}
		return Phase.OPENING;
	}

	/** Index of the title card shown at {@code t} (0 or 1), or -1 outside the titles. */
	int titleCardAt(float t) {
		if (phaseAt(t) != Phase.TITLE) {
			return -1;
		}
		return Math.min(TITLE_CARDS - 1, (int) ((t - titleStart) / titleCard));
	}

	/** 0..1 within the current title card. */
	float titleCardProgress(float t) {
		int card = titleCardAt(t);
		if (card < 0) {
			return 0.0F;
		}
		return clamp01((t - titleStart - card * titleCard) / titleCard);
	}

	/** The number the film leader shows at {@code t} (3, 2, 1), or 0 outside the countdown. */
	int countdownNumber(float t) {
		if (phaseAt(t) != Phase.COUNTDOWN) {
			return 0;
		}
		int step = (int) ((t - countdownStart) / COUNT_STEP);
		return Math.max(1, COUNT_FROM - step);
	}

	/** 0..1 within the current number of the countdown: the sweep of the leader. */
	float countdownSweep(float t) {
		if (phaseAt(t) != Phase.COUNTDOWN) {
			return 0.0F;
		}
		float local = (t - countdownStart) / COUNT_STEP;
		return clamp01(local - (float) Math.floor(local));
	}

	/** 0..1: how far the credits have rolled; 1 when "THE END" sits in the middle. */
	float creditsProgress(float t) {
		float roll = finaleStart - creditsStart - CREDITS_HOLD;
		if (!hasCredits() || roll <= 0.0F) {
			return 1.0F;
		}
		return clamp01((t - creditsStart) / roll);
	}

	/** How black the picture is (0..1): black during the titles and the countdown, and in the middle of the finale. */
	float blackness(float t) {
		Phase phase = phaseAt(t);
		switch (phase) {
			case OPENING:
				return intro ? clamp01(t / OPENING) : 0.0F;
			case TITLE:
			case COUNTDOWN:
				return 1.0F;
			case REVEAL:
				return intro ? 1.0F - clamp01((t - revealStart) / CUT_IN) : 0.0F;
			case CREDITS:
				return 0.0F;
			case FINALE: {
				float local = t - finaleStart;
				if (local < FINALE_BLACK) {
					return local / FINALE_BLACK;
				}
				if (local < FINALE_BLACK + FINALE_HOLD) {
					return 1.0F;
				}
				return 1.0F - clamp01((local - FINALE_BLACK - FINALE_HOLD) / (FINALE - FINALE_BLACK - FINALE_HOLD));
			}
			default:
				return 0.0F;
		}
	}

	/** How far the black bars are in (0..1): they slide in at the start and out after the final black. */
	float bars(float t) {
		if (t >= end) {
			return 0.0F;
		}
		float in = clamp01(t / (intro ? OPENING * 0.8F : BARS_ONLY));
		float outStart = finaleStart + FINALE_BLACK + FINALE_HOLD;
		float out = t <= outStart ? 1.0F : 1.0F - clamp01((t - outStart) / (end - outStart));
		return Math.min(in, out);
	}

	/** The camera circles the player from the cut to the world until the final black. */
	boolean cameraActive(float t) {
		return t >= revealStart && t < blackAt();
	}

	/** The game's own HUD is hidden from the start until the final black. */
	boolean hudHidden(float t) {
		return t < blackAt();
	}

	/**
	 * The player wants to skip: the film ends with its short fade.
	 *
	 * @return the time to jump to; {@code t} itself if nothing changes
	 */
	float skip(float t) {
		if (t >= finaleStart) {
			return t;
		}
		if (t < revealStart) {
			// The picture is black already: continue from the black moment, without a flash of the world in between.
			return blackAt();
		}
		return finaleStart;
	}

	/**
	 * Another animation is waiting: drop the opening titles and the credits, keep the reveal
	 * long enough to read the item name.
	 *
	 * @return the time to jump to; {@code t} itself if nothing changes
	 */
	float hurry(float t) {
		float now = t;
		if (now < revealStart) {
			now = revealStart;
		}
		Phase phase = phaseAt(now);
		if (phase == Phase.REVEAL) {
			float revealEnd = Math.min(creditsStart, Math.max(now + REVEAL_OUTRO, revealStart + MIN_REVEAL));
			creditsStart = revealEnd;
			finaleStart = revealEnd;
			creditsDropped = true;
		} else if (phase == Phase.CREDITS) {
			finaleStart = Math.min(finaleStart, now + 0.5F);
		}
		end = finaleStart + FINALE;
		return now;
	}

	/**
	 * Height of the black bars for a cinemascope picture (2.39:1), at least 11 % and at most
	 * 16 % of the screen height each.
	 */
	static int barHeight(int width, int height) {
		if (width <= 0 || height <= 0) {
			return 0;
		}
		float scope = (height - width / 2.39F) / 2.0F;
		float bar = Math.max(height * 0.11F, Math.min(scope, height * 0.16F));
		return Math.round(bar);
	}

	private static float clamp01(float value) {
		return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
	}
}
