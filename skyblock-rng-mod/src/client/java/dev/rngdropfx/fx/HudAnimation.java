package dev.rngdropfx.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Something the {@link AnimationManager} plays on the HUD: a drop banner, a cutscene or the Plinko board. */
interface HudAnimation {
	/** Called once when the animation starts, on the client thread. */
	default void begin(Minecraft minecraft, SoundScheduler sounds) {
	}

	/** Called every client tick while the animation runs. */
	void tick(Minecraft minecraft);

	/** Draws one frame. */
	void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti);

	boolean isFinished();

	/** Another animation is waiting: finish soon. */
	default void hurry() {
	}

	/** Called once when the animation ran to its end (not when it was stopped). */
	default void complete(Minecraft minecraft) {
	}

	/** Called once when the animation ends or is stopped. Must undo changes such as the camera view. */
	default void end(Minecraft minecraft) {
	}
}
