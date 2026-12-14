package dev.rngdropfx.fx;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.nucleus.NucleusReward;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Plays HUD animations one after another: drop banners, cutscenes and the Nucleus Plinko board.
 * If several arrive at once they wait in a queue, and the running one finishes early so
 * nothing gets lost.
 */
public final class AnimationManager {
	public static final AnimationManager INSTANCE = new AnimationManager();

	private static final int MAX_QUEUE = 8;

	private final Deque<Supplier<HudAnimation>> queue = new ArrayDeque<>();
	private final Confetti confetti = new Confetti();
	private final SoundScheduler sounds = new SoundScheduler();
	private HudAnimation current;
	/** The newest Dragon Crash round, queued or running: more dragon loot joins it while it still flies. */
	private CrashAnimation lastCrash;
	private boolean renderErrorLogged;

	private AnimationManager() {
	}

	/**
	 * Queues the animation for a drop: the Dragon Crash for Ender Dragon loot, a cutscene (or a film)
	 * for the biggest drops, otherwise the banner.
	 */
	public void trigger(DropEvent event, int dropNumber) {
		RngConfig settings = RngConfig.get();
		DragonLoot.Kind kind = DragonLoot.classify(event.itemName(), event.itemColor());
		if (kind != null) {
			// Dragon loot only counts with a Summoning Eye of your own in this fight.
			int eyes = SummoningEyes.INSTANCE.eyes(System.currentTimeMillis());
			if (settings.dragonNeedsEye && eyes < 1) {
				return;
			}
			// Dragon loot belongs to The End, even the pet that drops with "PET DROP!".
			if (settings.isAntiDowntime(DropCategory.END)) {
				enqueue(() -> new DropAnimation(event, dropNumber, RngConfig.get().durationMultiplierValue()));
				return;
			}
			if (settings.dragonCrash) {
				float multiplier = DragonLoot.multiplier(kind, System.nanoTime() ^ event.itemName().hashCode());
				if (multiplier >= settings.dragonCrashMinValue()) {
					crash(event, kind, multiplier, eyes);
					return;
				}
			}
		}
		enqueue(() -> {
			RngConfig config = RngConfig.get();
			if (config.wantsCutscene(event.tier(), event.category())) {
				return cutscene(event, dropNumber, config);
			}
			return new DropAnimation(event, dropNumber, config.durationMultiplierValue());
		});
	}

	/** Queues a cutscene, whatever the tier settings say; a film if MovieMode is on. Used by the test buttons and commands. */
	public void triggerCutscene(DropEvent event, int dropNumber) {
		enqueue(() -> cutscene(event, dropNumber, RngConfig.get()));
	}

	/** Queues a MovieMode film, even if MovieMode is off. Used by the test buttons and commands. */
	public void triggerMovie(DropEvent event, int dropNumber) {
		enqueue(() -> new MovieCutscene(event, dropNumber, RngConfig.get()));
	}

	/**
	 * Queues a Dragon Crash, whatever the settings say. Used by the test buttons and commands.
	 * Loot that is no dragon loot crashes at a value for its tier.
	 *
	 * @param eyes the Summoning Eyes to show first, 1 to 8
	 */
	public void triggerCrash(DropEvent event, int eyes) {
		DragonLoot.Kind kind = DragonLoot.classify(event.itemName(), event.itemColor());
		if (kind == null) {
			crash(event, DragonLoot.Kind.PET_LEGENDARY, DragonLoot.multiplierForTier(event.tier()), eyes);
			return;
		}
		crash(event, kind, DragonLoot.multiplier(kind, System.nanoTime()), eyes);
	}

	/** Your eyes in this fight, or {@code fallback} if none were seen. For the test buttons and commands. */
	public static int eyesOr(int fallback) {
		int eyes = SummoningEyes.INSTANCE.eyes(System.currentTimeMillis());
		return eyes > 0 ? eyes : fallback;
	}

	private void crash(DropEvent event, DragonLoot.Kind kind, float multiplier, int eyes) {
		if (lastCrash != null && !lastCrash.isFinished() && lastCrash.absorb(event, kind, multiplier)) {
			return;
		}
		CrashAnimation crash = new CrashAnimation(event, kind, multiplier, eyes, RngConfig.get().durationMultiplierValue(), false);
		lastCrash = crash;
		enqueue(() -> crash);
	}

	private static HudAnimation cutscene(DropEvent event, int dropNumber, RngConfig config) {
		if (config.movieMode) {
			return new MovieCutscene(event, dropNumber, config);
		}
		return new Cutscene(event, dropNumber, config.durationMultiplierValue());
	}

	/** Queues the Plinko board for the loot of a Crystal Nucleus run. */
	public void triggerPlinko(List<NucleusReward> rewards) {
		if (rewards.isEmpty()) {
			return;
		}
		List<NucleusReward> copy = List.copyOf(rewards);
		enqueue(() -> new PlinkoAnimation(copy, RngConfig.get().durationMultiplierValue()));
	}

	private void enqueue(Supplier<HudAnimation> factory) {
		if (queue.size() >= MAX_QUEUE) {
			queue.pollFirst();
		}
		queue.addLast(factory);
		if (current != null) {
			current.hurry();
		}
	}

	public void tick(Minecraft minecraft) {
		if (current != null && current.isFinished()) {
			HudAnimation finished = current;
			current = null;
			finished.complete(minecraft);
			finished.end(minecraft);
		}
		if (current == null) {
			Supplier<HudAnimation> next = queue.pollFirst();
			if (next != null) {
				current = next.get();
				current.begin(minecraft, sounds);
			}
		}
		if (current != null) {
			if (!queue.isEmpty()) {
				current.hurry();
			}
			current.tick(minecraft);
		}
		sounds.tick(minecraft);
	}

	/** HUD layer: draws the running animation and the confetti. */
	public void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		try {
			Minecraft minecraft = Minecraft.getInstance();
			if (current != null) {
				current.render(graphics, minecraft.font, confetti);
			}
			if (RngConfig.get().confetti) {
				confetti.render(graphics);
			} else {
				confetti.clear();
			}
		} catch (RuntimeException e) {
			// Never crash the game because of an animation.
			if (!renderErrorLogged) {
				renderErrorLogged = true;
				RngDropFxClient.LOGGER.error("Drop animation failed and was stopped", e);
			}
			stopCurrent();
			confetti.clear();
		}
	}

	private void stopCurrent() {
		HudAnimation stopped = current;
		current = null;
		if (stopped == lastCrash) {
			lastCrash = null;
		}
		if (stopped != null) {
			try {
				stopped.end(Minecraft.getInstance());
			} catch (RuntimeException e) {
				RngDropFxClient.LOGGER.warn("Could not clean up an animation", e);
			}
		}
	}

	/**
	 * The skip key: a film fades out quickly, anything else stops at once.
	 *
	 * @return true if an animation was running
	 */
	public boolean skipCurrent() {
		if (current == null) {
			return false;
		}
		boolean endsItself;
		try {
			endsItself = current.skip();
		} catch (RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not skip an animation", e);
			endsItself = false;
		}
		if (!endsItself) {
			stopCurrent();
		}
		return true;
	}

	/** Stops everything at once, e.g. when leaving a server. */
	public void clear() {
		queue.clear();
		lastCrash = null;
		stopCurrent();
		confetti.clear();
		sounds.clear();
	}

	public boolean isPlaying() {
		return current != null || !queue.isEmpty();
	}

	/** Simple class name of the running animation, or an empty string. Used by the automated client test. */
	public String currentKind() {
		return current == null ? "" : current.getClass().getSimpleName();
	}

	/** Current part of the running animation (e.g. "COUNTDOWN" in a film), or an empty string. Used by the automated client test. */
	public String currentPhase() {
		return current == null ? "" : current.phase();
	}

	/** Crash point of the running Dragon Crash, or a negative value. Used by the automated client test. */
	public float currentCrashTarget() {
		return current instanceof CrashAnimation crash ? crash.target() : -1.0F;
	}

	/** True once a frame of an animation failed to draw. Used by the automated client test. */
	public boolean hadRenderError() {
		return renderErrorLogged;
	}
}
