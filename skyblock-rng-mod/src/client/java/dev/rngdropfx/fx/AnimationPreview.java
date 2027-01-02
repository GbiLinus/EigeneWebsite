package dev.rngdropfx.fx;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.WikiTiki;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Plays a cutscene, a film, a Dragon Crash, the Phoenix flight, the slot machine, a slayer scene or the Scatha wall inside a small frame of the settings menu, so it can
 * be watched before it happens for real. The animation draws as if the frame were the whole
 * screen. It has its own confetti and sounds and never touches the camera, the HUD or the world.
 */
public final class AnimationPreview {
	/** What the preview plays. */
	public enum Kind {
		CUTSCENE, MOVIE, CRASH, PHOENIX, SLOTS, VOIDGLOOM, REVENANT, TARANTULA, INFERNO, SCATHA, TIKI
	}

	private final Confetti confetti = new Confetti();
	private final SoundScheduler sounds = new SoundScheduler();
	private HudAnimation current;
	private Kind kind;
	private boolean errorLogged;

	/** Plays a normal cutscene for this drop. */
	public void playCutscene(DropEvent event, int dropNumber) {
		start(Kind.CUTSCENE, new Cutscene(event, dropNumber, RngConfig.get().durationMultiplierValue(), true));
	}

	/** Plays a MovieMode film for this drop. */
	public void playMovie(DropEvent event, int dropNumber) {
		start(Kind.MOVIE, new MovieCutscene(event, dropNumber, RngConfig.get(), true));
	}

	/**
	 * Plays a Dragon Crash for this drop; loot that is no dragon loot crashes at a value for its tier.
	 *
	 * @param eyes the Summoning Eyes shown first
	 */
	public void playCrash(DropEvent event, int eyes) {
		DragonLoot.Kind loot = DragonLoot.classify(event.itemName(), event.itemColor());
		float multiplier = loot == null ? DragonLoot.multiplierForTier(event.tier()) : DragonLoot.multiplier(loot, SceneTime.nanos());
		start(Kind.CRASH, new CrashAnimation(event, loot == null ? DragonLoot.Kind.PET_LEGENDARY : loot, multiplier, eyes,
				RngConfig.get().durationMultiplierValue(), true));
	}

	/** Plays the Phoenix film from the settings for this drop. */
	public void playPhoenix(DropEvent event, int dropNumber) {
		playPhoenix(event, dropNumber, RngConfig.get().phoenixSingularity);
	}

	/** Plays one of the two Phoenix films: the long one with the singularity, or the flight. */
	public void playPhoenix(DropEvent event, int dropNumber, boolean singularity) {
		start(Kind.PHOENIX, AnimationManager.phoenixFilm(event, dropNumber, singularity, true));
	}

	/** Plays the dungeon slot machine for this drop. */
	public void playSlots(DropEvent event, int dropNumber) {
		start(Kind.SLOTS, new SlotMachineAnimation(event, dropNumber, RngConfig.get().durationMultiplierValue(), true));
	}

	/** Plays the Voidgloom Seraph kill for this drop. */
	public void playVoidgloom(DropEvent event, int dropNumber) {
		start(Kind.VOIDGLOOM, AnimationManager.voidgloomFilm(event, dropNumber, true));
	}

	/** Plays the Revenant guillotine for this drop; {@code good} decides whether the head falls off. */
	public void playRevenant(DropEvent event, int dropNumber, boolean good) {
		start(Kind.REVENANT, new RevenantAnimation(event, dropNumber, good, RngConfig.get().durationMultiplierValue(), true));
	}

	/** Plays the Tarantula film for this drop; the rarer it is, the brighter the light in the cocoon. */
	public void playTarantula(DropEvent event, int dropNumber) {
		start(Kind.TARANTULA, new TarantulaAnimation(event, dropNumber, true));
	}

	/** Plays the Inferno film for this drop; the rarer it is, the higher the dice fall. */
	public void playInferno(DropEvent event, int dropNumber) {
		start(Kind.INFERNO, new InfernoAnimation(event, dropNumber, true));
	}

	/** Plays the Scatha gemstone wall for this drop; the pet's colour decides its rarity. */
	public void playScatha(DropEvent event, int dropNumber) {
		start(Kind.SCATHA, new ScathaAnimation(event, dropNumber, RngConfig.get().durationMultiplierValue(), true));
	}

	/** Plays the Tiki tower for this drop; the drop decides how high it climbs. */
	public void playTiki(DropEvent event, int dropNumber) {
		start(Kind.TIKI, new TikiAnimation(event, dropNumber, WikiTiki.level(event.itemName()), RngConfig.get().durationMultiplierValue(), true));
	}

	private void start(Kind newKind, HudAnimation animation) {
		stop();
		current = animation;
		Sheets.prepare(animation.kind());
		kind = newKind;
		current.begin(Minecraft.getInstance(), sounds);
	}

	/** Stops the preview at once. */
	public void stop() {
		HudAnimation stopped = current;
		current = null;
		kind = null;
		confetti.clear();
		sounds.clear();
		if (stopped != null) {
			try {
				stopped.end(Minecraft.getInstance());
			} catch (RuntimeException e) {
				RngDropFxClient.LOGGER.warn("Could not clean up the preview", e);
			}
		}
	}

	/** Called every client tick while the menu is open. */
	public void tick(Minecraft minecraft) {
		if (current != null && current.isFinished()) {
			HudAnimation finished = current;
			current = null;
			kind = null;
			finished.end(minecraft);
		}
		if (current != null) {
			try {
				current.tick(minecraft);
			} catch (RuntimeException e) {
				fail(e);
			}
		}
		sounds.tick(minecraft);
	}

	public boolean isPlaying() {
		return current != null;
	}

	/** What is playing, or {@code null}. */
	public Kind kind() {
		return kind;
	}

	/** Name of the current part, e.g. "FLIGHT" in a Crash, or an empty string. Used by the automated client test. */
	public String phase() {
		return current == null ? "" : current.phase();
	}

	/** How much has played, 0..1, or a negative value if nothing plays. */
	public float progress() {
		return current == null ? -1.0F : current.progress();
	}

	/** True once a frame of the preview failed to draw. Used by the automated client test. */
	public boolean hadError() {
		return errorLogged;
	}

	/**
	 * Draws the animation into the frame at {@code x, y}. The frame should have the shape of the
	 * screen: its height is {@code width * guiHeight / guiWidth}.
	 */
	public void render(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height) {
		if (current == null && confetti.isEmpty()) {
			return;
		}
		float scale = width / (float) Math.max(1, graphics.guiWidth());
		graphics.enableScissor(x, y, x + width, y + height);
		graphics.pose().pushMatrix();
		try {
			graphics.pose().translate(x, y);
			graphics.pose().scale(scale, scale);
			if (current != null) {
				current.render(graphics, font, confetti);
			}
			if (RngConfig.get().confetti) {
				confetti.render(graphics);
			} else {
				confetti.clear();
			}
		} catch (RuntimeException e) {
			fail(e);
		} finally {
			graphics.pose().popMatrix();
			graphics.disableScissor();
		}
	}

	private void fail(RuntimeException e) {
		if (!errorLogged) {
			errorLogged = true;
			RngDropFxClient.LOGGER.error("The animation preview failed and was stopped", e);
		}
		stop();
	}
}
