package dev.rngdropfx.fx;

import dev.rngdropfx.config.AnimationKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Something the {@link AnimationManager} plays on the HUD: a drop banner, a cutscene or the Plinko board. */
interface HudAnimation {
	/** Called once when the animation starts, on the client thread. */
	default void begin(Minecraft minecraft, SoundScheduler sounds) {
	}

	/** Which animation this is; decides its fullscreen and hide-chat switches. */
	AnimationKind kind();

	/** Changes between the whole screen and the small window while it plays. */
	default void setFullscreen(boolean on) {
	}

	/** Called every client tick while the animation runs. */
	void tick(Minecraft minecraft);

	/** Draws one frame. */
	void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti);

	boolean isFinished();

	/** Another animation is waiting: finish soon. */
	default void hurry() {
	}

	/**
	 * The player pressed the skip key.
	 *
	 * @return true if the animation ends by itself (e.g. with a short fade); false to stop it at once
	 */
	default boolean skip() {
		return false;
	}

	/** Name of the current part of the animation, or an empty string. Used by the automated client test. */
	default String phase() {
		return "";
	}

	/** How much of the animation has played, 0..1, or a negative value if it cannot tell. Used by the menu preview. */
	default float progress() {
		return -1.0F;
	}

	/** Called once when the animation ran to its end (not when it was stopped). */
	default void complete(Minecraft minecraft) {
	}

	/** Called once when the animation ends or is stopped. Must undo changes such as the camera view. */
	default void end(Minecraft minecraft) {
	}
}
