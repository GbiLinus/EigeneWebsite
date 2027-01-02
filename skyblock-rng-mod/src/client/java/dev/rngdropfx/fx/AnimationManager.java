package dev.rngdropfx.fx;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

import dev.rngdropfx.Guard;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SceneDrops;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.PhoenixPet;
import dev.rngdropfx.detect.ScathaPet;
import dev.rngdropfx.detect.WikiTiki;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.nucleus.NucleusLoot;
import dev.rngdropfx.nucleus.NucleusReward;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.stats.DropStats;
import net.minecraft.client.DeltaTracker;
import dev.rngdropfx.items.Dyes;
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

	/** A queued animation; its kind is known early, so the chat can hide before it starts. */
	private record Pending(AnimationKind kind, Supplier<HudAnimation> factory, DropEvent event, int dropNumber) {
	}

	private final Deque<Pending> queue = new ArrayDeque<>();
	private final Confetti confetti = new Confetti();
	private final SoundScheduler sounds = new SoundScheduler();
	private HudAnimation current;
	/** What {@link #current} was made from. */
	private Pending playing;
	/** The newest Dragon Crash round, queued or running: more dragon loot joins it while it still flies. */
	private CrashAnimation lastCrash;
	private boolean renderErrorLogged;

	private AnimationManager() {
	}

	/**
	 * Queues the animation for a drop: the Phoenix flight for the Phoenix pet, the gemstone wall for the Scatha pet, the Tiki tower for Wiki Tiki drops, the Dragon Crash for
	 * Ender Dragon loot, the slot machine for dungeon loot, the Voidgloom, Revenant, Tarantula and Inferno films for
	 * their slayer drops, a cutscene (or a film) for the biggest drops, otherwise the banner.
	 *
	 * @return true for a scene of any kind, false if only the banner plays or nothing
	 */
	public boolean trigger(DropEvent event, int dropNumber) {
		prepare(event);
		RngConfig settings = RngConfig.get();
		if (settings.phoenix && PhoenixPet.isPhoenix(event.itemName()) && !settings.isAntiDowntime(event.category())) {
			triggerPhoenix(event, dropNumber);
			return true;
		}
		if (settings.scatha && ScathaPet.isScatha(event.itemName()) && !settings.isAntiDowntime(event.category())
				&& !settings.isAntiDowntime(DropCategory.MINING)) {
			triggerScatha(event, dropNumber);
			return true;
		}
		if (settings.tiki && WikiTiki.level(event.itemName()) > 0 && wanted(settings, AnimationKind.TIKI, event, true)
				&& !settings.isAntiDowntime(event.category())
				&& !settings.isAntiDowntime(DropCategory.FISHING)) {
			triggerTiki(event, dropNumber);
			return true;
		}
		DragonLoot.Kind kind = DragonLoot.classify(event.itemName(), event.itemColor());
		if (kind != null) {
			// Dragon loot only counts with a Summoning Eye of your own in this fight.
			int eyes = SummoningEyes.INSTANCE.eyes(System.currentTimeMillis());
			if (settings.dragonNeedsEye && eyes < 1) {
				return false;
			}
			// Dragon loot belongs to The End, even the pet that drops with "PET DROP!".
			if (settings.isAntiDowntime(DropCategory.END)) {
				banner(event, dropNumber);
				return false;
			}
			if (settings.dragonCrash) {
				float multiplier = DragonLoot.multiplier(kind, SceneTime.nanos() ^ event.itemName().hashCode());
				if (wanted(settings, AnimationKind.CRASH, event, multiplier >= settings.dragonCrashMinValue())) {
					crash(event, kind, multiplier, eyes);
					return true;
				}
			}
		}
		// The Flame Dye is the devil's roll of the Inferno film, unless its switch there is off.
		if (settings.dyeAnimation && !settings.isAntiDowntime(event.category()) && !(event.category() == DropCategory.SLAYER_INFERNO && inferno(settings, event))) {
			Dyes.Dye dye = Dyes.find(event.itemName());
			if (dye != null) {
				enqueue(AnimationKind.DYE, event, dropNumber, () -> new DyeAnimation(event, dye, dropNumber, RngConfig.get().durationMultiplierValue()));
				return true;
			}
		}
		if (!settings.isAntiDowntime(event.category()) && scene(settings, event, dropNumber)) {
			return true;
		}
		if (settings.wantsCutscene(event.tier(), event.category())) {
			triggerCutscene(event, dropNumber);
			return true;
		}
		banner(event, dropNumber);
		return false;
	}

	/** Loads the price and the picture of the drop while the animation builds up to it. */
	private static void prepare(DropEvent event) {
		PriceTag.prefetch(event);
		// Asking for either starts the download.
		dev.rngdropfx.items.ItemImages.cube(SceneReveal.imageName(event));
		dev.rngdropfx.items.ItemImages.picture(SceneReveal.imageName(event));
	}

	private static boolean inferno(RngConfig settings, DropEvent event) {
		return settings.inferno && wanted(settings, AnimationKind.INFERNO, event, event.tier().atLeast(settings.infernoMinTierValue()));
	}

	/** Plays the scene that belongs to the drop's area, if it has one and the drop is rare enough. */
	private boolean scene(RngConfig settings, DropEvent event, int dropNumber) {
		switch (event.category()) {
			case DUNGEONS -> {
				if (settings.slots && wanted(settings, AnimationKind.SLOTS, event, event.tier().atLeast(settings.slotsMinTierValue()))) {
					triggerSlots(event, dropNumber);
					return true;
				}
			}
			case SLAYER_VOIDGLOOM -> {
				if (settings.voidgloom
						&& wanted(settings, AnimationKind.VOIDGLOOM, event, event.tier().atLeast(settings.voidgloomMinTierValue()))) {
					triggerVoidgloom(event, dropNumber);
					return true;
				}
			}
			case SLAYER_REVENANT -> {
				if (settings.revenant
						&& wanted(settings, AnimationKind.REVENANT, event, event.tier().atLeast(settings.revenantMinTierValue()))) {
					triggerRevenant(event, dropNumber, event.tier().atLeast(settings.revenantGoodTierValue()));
					return true;
				}
			}
			case SLAYER_TARANTULA -> {
				if (settings.tarantula
						&& wanted(settings, AnimationKind.TARANTULA, event, event.tier().atLeast(settings.tarantulaMinTierValue()))) {
					triggerTarantula(event, dropNumber);
					return true;
				}
			}
			case SLAYER_INFERNO -> {
				if (inferno(settings, event)) {
					triggerInferno(event, dropNumber);
					return true;
				}
			}
			default -> {
			}
		}
		return false;
	}

	/**
	 * True if a scene plays for this drop: a drop the scene knows follows its switch in the menu (which
	 * follows the tier rule until you flip it); any other drop follows {@code byTier}.
	 */
	private static boolean wanted(RngConfig settings, AnimationKind kind, DropEvent event, boolean byTier) {
		SceneDrops.Drop drop = SceneDrops.find(kind, event);
		return drop == null ? byTier : settings.sceneDropOn(kind, drop);
	}

	/** Queues the banner, whatever the settings say. */
	public void banner(DropEvent event, int dropNumber) {
		enqueue(AnimationKind.BANNER, () -> new DropAnimation(event, dropNumber, RngConfig.get().durationMultiplierValue()));
	}

	/** Queues a cutscene, whatever the tier settings say; a film if MovieMode is on. Used by the test buttons and commands. */
	public void triggerCutscene(DropEvent event, int dropNumber) {
		prepare(event);
		if (RngConfig.get().movieMode) {
			triggerMovie(event, dropNumber);
			return;
		}
		enqueue(AnimationKind.CUTSCENE, event, dropNumber, () -> new Cutscene(event, dropNumber, RngConfig.get().durationMultiplierValue()));
	}

	/** Queues a MovieMode film, even if MovieMode is off. Used by the test buttons and commands. */
	public void triggerMovie(DropEvent event, int dropNumber) {
		prepare(event);
		enqueue(AnimationKind.MOVIE, event, dropNumber, () -> new MovieCutscene(event, dropNumber, RngConfig.get()));
	}

	/** Queues the Phoenix flight, whatever the settings say. Used for the Phoenix pet, the test buttons and commands. */
	public void triggerPhoenix(DropEvent event, int dropNumber) {
		prepare(event);
		triggerPhoenix(event, dropNumber, RngConfig.get().phoenixSingularity);
	}

	/** The same with one of the two films: the long one with the singularity, or the flight. */
	public void triggerPhoenix(DropEvent event, int dropNumber, boolean singularity) {
		prepare(event);
		enqueue(AnimationKind.PHOENIX, event, dropNumber, () -> phoenixFilm(event, dropNumber, singularity, false));
	}

	static HudAnimation phoenixFilm(DropEvent event, int dropNumber, boolean singularity, boolean preview) {
		if (singularity) {
			PhoenixRebirth.prepare();
			return new PhoenixRebirth(event, dropNumber, preview);
		}
		PhoenixAnimation.prepare();
		return new PhoenixAnimation(event, dropNumber, RngConfig.get().durationMultiplierValue(), preview);
	}

	/** Queues the dungeon slot machine, whatever the settings say. Used for dungeon loot, the test buttons and commands. */
	public void triggerSlots(DropEvent event, int dropNumber) {
		prepare(event);
		enqueue(AnimationKind.SLOTS, event, dropNumber, () -> new SlotMachineAnimation(event, dropNumber, RngConfig.get().durationMultiplierValue(), false));
	}

	/** Queues the Voidgloom Seraph kill, whatever the settings say. Used for Voidgloom drops, the test buttons and commands. */
	public void triggerVoidgloom(DropEvent event, int dropNumber) {
		prepare(event);
		enqueue(AnimationKind.VOIDGLOOM, event, dropNumber, () -> voidgloomFilm(event, dropNumber, false));
	}

	/** The Voidgloom film in the style of the settings. */
	static HudAnimation voidgloomFilm(DropEvent event, int dropNumber, boolean preview) {
		float duration = RngConfig.get().durationMultiplierValue();
		return switch (RngConfig.get().voidgloomStyleValue()) {
			case ANIME -> new VoidgloomAnime(event, dropNumber, duration, preview);
			case CINEMA -> new VoidgloomCinema(event, dropNumber, duration, preview);
			case CLASSIC -> new VoidgloomAnimation(event, dropNumber, duration, preview);
		};
	}

	/**
	 * Queues the Revenant guillotine, whatever the settings say. Used for Revenant drops, the test buttons and commands.
	 *
	 * @param good the head falls off and the drop rolls out; otherwise the blade gets stuck and green sauce runs down
	 */
	public void triggerRevenant(DropEvent event, int dropNumber, boolean good) {
		prepare(event);
		enqueue(AnimationKind.REVENANT, event, dropNumber, () -> new RevenantAnimation(event, dropNumber, good, RngConfig.get().durationMultiplierValue(), false));
	}

	/** Queues the Tarantula film, whatever the settings say. Used for Tarantula drops, the test buttons and commands. */
	public void triggerTarantula(DropEvent event, int dropNumber) {
		prepare(event);
		enqueue(AnimationKind.TARANTULA, event, dropNumber, () -> new TarantulaAnimation(event, dropNumber, false));
	}

	/** Queues the Inferno film, whatever the settings say. Used for Inferno drops, the test buttons and commands. */
	public void triggerInferno(DropEvent event, int dropNumber) {
		prepare(event);
		enqueue(AnimationKind.INFERNO, event, dropNumber, () -> new InfernoAnimation(event, dropNumber, false));
	}

	/** A Scatha is dead and left no pet: the short film of the missed shot, if it is wanted. */
	public void onScathaKill() {
		RngConfig settings = RngConfig.get();
		if (settings.scathaKill && !settings.isAntiDowntime(DropCategory.MINING)) {
			triggerScathaKill();
		}
	}

	/** Queues the missed shot, whatever the settings say. */
	public void triggerScathaKill() {
		enqueue(AnimationKind.SCATHA, () -> ScathaAnimation.kill(RngConfig.get().durationMultiplierValue()));
	}

	/** Queues the Scatha gemstone wall, whatever the settings say. Used for the Scatha pet, the test buttons and commands. */
	public void triggerScatha(DropEvent event, int dropNumber) {
		prepare(event);
		enqueue(AnimationKind.SCATHA, event, dropNumber, () -> new ScathaAnimation(event, dropNumber, RngConfig.get().durationMultiplierValue(), false));
	}

	/**
	 * Queues the Tiki tower, whatever the settings say. Used for Wiki Tiki drops, the test buttons and commands.
	 * The tower climbs as high as the drop: one row for Bobbin' Scriptures up to all four for the Aquamarine Dye.
	 */
	public void triggerTiki(DropEvent event, int dropNumber) {
		prepare(event);
		int level = Math.max(1, WikiTiki.level(event.itemName()));
		enqueue(AnimationKind.TIKI, event, dropNumber, () -> new TikiAnimation(event, dropNumber, level, RngConfig.get().durationMultiplierValue(), false));
	}

	/**
	 * Queues a Dragon Crash, whatever the settings say. Used by the test buttons and commands.
	 * Loot that is no dragon loot crashes at a value for its tier.
	 *
	 * @param eyes the Summoning Eyes to show first, 1 to 8
	 */
	public void triggerCrash(DropEvent event, int eyes) {
		prepare(event);
		DragonLoot.Kind kind = DragonLoot.classify(event.itemName(), event.itemColor());
		if (kind == null) {
			crash(event, DragonLoot.Kind.PET_LEGENDARY, DragonLoot.multiplierForTier(event.tier()), eyes);
			return;
		}
		crash(event, kind, DragonLoot.multiplier(kind, SceneTime.nanos()), eyes);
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
		enqueue(AnimationKind.CRASH, event, Math.max(1, DropStats.next(event) - 1), () -> crash);
	}

	/**
	 * Queues the Plinko board for the loot of a Crystal Nucleus run.
	 *
	 * @param run  what the profit tracker booked for it, or null
	 * @param test whether its jackpot plays as a test drop, not counted and not in the album
	 */
	public void triggerPlinko(List<NucleusReward> rewards, ProfitTrackers.Run run, boolean test) {
		if (rewards.isEmpty()) {
			return;
		}
		List<NucleusReward> copy = List.copyOf(rewards);
		for (NucleusReward reward : copy) {
			dev.rngdropfx.items.ItemPrices.prefetch(reward.name(), null);
		}
		enqueue(AnimationKind.PLINKO, () -> new PlinkoAnimation(copy, RngConfig.get().durationMultiplierValue(), run, test));
	}

	private void enqueue(AnimationKind kind, Supplier<HudAnimation> factory) {
		enqueue(kind, null, 0, factory);
	}

	/** @param event the drop it shows, so that it is still shown if the scene fails; null if there is none */
	private void enqueue(AnimationKind kind, DropEvent event, int dropNumber, Supplier<HudAnimation> factory) {
		Sheets.prepare(kind);
		if (queue.size() >= MAX_QUEUE) {
			Pending dropped = queue.pollFirst();
			if (dropped.kind() == AnimationKind.CRASH) {
				// It will never play: later dragon drops must not be added to it.
				lastCrash = null;
			}
		}
		queue.addLast(new Pending(kind, factory, event, dropNumber));
		if (current != null) {
			current.hurry();
		}
	}

	public void tick(Minecraft minecraft) {
		try {
			play(minecraft);
		} catch (RuntimeException e) {
			fail(e);
		}
		sounds.tick(minecraft);
		SoundScheduler.tickShared(minecraft);
	}

	private void play(Minecraft minecraft) {
		if (current != null && current.isFinished()) {
			HudAnimation finished = current;
			current = null;
			finished.complete(minecraft);
			finished.end(minecraft);
		}
		if (current == null) {
			Pending next = queue.pollFirst();
			if (next != null) {
				playing = next;
				current = next.factory().get();
				current.begin(minecraft, sounds);
			}
		}
		if (current != null) {
			if (!queue.isEmpty()) {
				current.hurry();
			}
			current.tick(minecraft);
		}
	}

	/** Plays a tier's drop sound in the chosen style, for the listen pads in the menu. */
	public void previewSound(dev.rngdropfx.detect.DropTier tier) {
		sounds.clear();
		sounds.playFor(tier, dev.rngdropfx.detect.DropCategory.GENERAL.sound());
	}

	/** Plays the sound of the reveal in every scene, for the menu. */
	public void previewReveal() {
		sounds.clear();
		SoundScheduler.playTotemReveal(Minecraft.getInstance());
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
			renderErrorLogged = true;
			fail(e);
		}
	}

	/** Stops an animation that broke. The drop is still shown: as a banner, unless it was the banner that broke. */
	private void fail(RuntimeException e) {
		Pending broken = playing;
		Guard.failed("animation " + (broken == null ? "" : broken.kind()), e);
		stopCurrent();
		sounds.clear();
		confetti.clear();
		if (broken != null && broken.event() != null) {
			queue.addFirst(new Pending(AnimationKind.BANNER,
					() -> new DropAnimation(broken.event(), broken.dropNumber(), RngConfig.get().durationMultiplierValue()), null, 0));
		}
	}

	private void stopCurrent() {
		HudAnimation stopped = current;
		current = null;
		playing = null;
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

	/**
	 * True while the chat should stay hidden: an animation that hides it runs or waits, or the lines of a
	 * Crystal Nucleus loot bundle are coming in for the Plinko board. So the chat line never spoils the drop.
	 */
	public boolean hidesChat() {
		RngConfig config = RngConfig.get();
		if (current != null && config.hidesChat(current.kind())) {
			return true;
		}
		for (Pending pending : queue) {
			if (config.hidesChat(pending.kind())) {
				return true;
			}
		}
		return config.enabled && config.plinko && config.hidesChat(AnimationKind.PLINKO) && NucleusLoot.isCollecting();
	}

	/** True while a scene runs (anything but the small banner): HUD panels step aside so they do not cover it. */
	public boolean playsScene() {
		return current != null && current.kind() != AnimationKind.BANNER;
	}

	/**
	 * The key for the size of the films: from the whole screen to a small window above the game and back, for every scene
	 * and at once for the one that plays. The banner is no scene and keeps its size.
	 *
	 * @return true if scenes fill the screen now
	 */
	public boolean toggleFullscreen() {
		RngConfig config = RngConfig.get();
		boolean on = config.toggleFullscreen(playsScene() ? current.kind() : null);
		RngConfig.save();
		if (playsScene()) {
			current.setFullscreen(on);
		}
		return on;
	}

	/** Kind of the running animation, or null. */
	public AnimationKind currentAnimationKind() {
		return current == null ? null : current.kind();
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
