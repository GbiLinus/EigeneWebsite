package dev.rngdropfx.fx;

import java.util.ArrayDeque;
import java.util.Deque;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Plays drop animations one after another. If several drops arrive at once they wait in a
 * queue, and the running animation finishes early so nothing gets lost.
 */
public final class AnimationManager {
	public static final AnimationManager INSTANCE = new AnimationManager();

	private static final int MAX_QUEUE = 8;

	private record Pending(DropEvent event, int dropNumber) {
	}

	private final Deque<Pending> queue = new ArrayDeque<>();
	private final Confetti confetti = new Confetti();
	private final SoundScheduler sounds = new SoundScheduler();
	private DropAnimation current;
	private boolean renderErrorLogged;

	private AnimationManager() {
	}

	/** Queues an animation for this drop. */
	public void trigger(DropEvent event, int dropNumber) {
		if (queue.size() >= MAX_QUEUE) {
			queue.pollFirst();
		}
		queue.addLast(new Pending(event, dropNumber));
		if (current != null) {
			current.hurry();
		}
	}

	public void tick(Minecraft minecraft) {
		if (current != null && current.isFinished()) {
			current = null;
		}
		if (current == null) {
			Pending next = queue.pollFirst();
			if (next != null) {
				start(minecraft, next);
			}
		}
		if (current != null) {
			if (!queue.isEmpty()) {
				current.hurry();
			}
			WorldEffects.tick(minecraft, current.event(), current.ticks());
			current.tick();
		}
		sounds.tick(minecraft);
	}

	private void start(Minecraft minecraft, Pending pending) {
		RngConfig config = RngConfig.get();
		DropEvent event = pending.event();
		current = new DropAnimation(event, pending.dropNumber(), config.durationMultiplierValue());
		if (config.sounds) {
			sounds.playFor(event);
		}
		if (config.totemAnimation && event.tier().atLeast(config.totemMinTierValue()) && minecraft.player != null) {
			minecraft.gameRenderer.displayItemActivation(event.category().icon().copy());
		}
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
			current = null;
			confetti.clear();
		}
	}

	/** Stops everything at once, e.g. when leaving a server. */
	public void clear() {
		queue.clear();
		current = null;
		confetti.clear();
		sounds.clear();
	}

	public boolean isPlaying() {
		return current != null || !queue.isEmpty();
	}

	/** True once a frame of an animation failed to draw. Used by the automated client test. */
	public boolean hadRenderError() {
		return renderErrorLogged;
	}
}
