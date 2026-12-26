package dev.rngdropfx.fx;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Lays a green veil over the films on purpose, to see whether the mod notices it. */
public final class GreenVeil {
	private static final int GREEN = 0x6000FF00;
	/** Over the finished film, as a shader would that the graphics card gets wrong. */
	public static boolean inFilm;
	/** Over the whole screen, as another mod might. */
	public static boolean onScreen;

	private GreenVeil() {
	}

	/** Called after every step of a film. */
	public static void afterStep(String step, RenderTarget picture) {
		if (inFilm && step.equals("cine_grade")) {
			FilmStage.INSTANCE.draw(picture, GreenVeil::cover);
		}
	}

	/** Called after the mod has drawn its animations. */
	public static void afterAnimations(GuiGraphicsExtractor graphics) {
		if (onScreen) {
			graphics.nextStratum();
			cover(graphics);
		}
	}

	private static void cover(GuiGraphicsExtractor graphics) {
		graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), GREEN);
	}
}
