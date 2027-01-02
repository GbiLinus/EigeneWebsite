package dev.rngdropfx.fx;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Where a film is shown on the screen, and how it comes out of the game and goes back into it: never through a black
 * picture. A film from the {@link FilmStage} is one picture, so it melts into the game behind it. A scene that is drawn
 * straight onto the screen opens and closes like a pair of curtains instead.
 *
 * @param cover how much of the film is there, 0..1: rises at the start and falls at the end
 * @param x0    the film's rectangle on the screen, in GUI units, with {@code y0}, {@code x1} and {@code y1}
 */
record FilmWindow(SceneFrame frame, float cover, int accent, int x0, int y0, int x1, int y1) {
	static FilmWindow of(GuiGraphicsExtractor graphics, SceneFrame frame, float cover, int accent) {
		if (frame.fullscreen) {
			return new FilmWindow(frame, cover, accent, 0, 0, graphics.guiWidth(), graphics.guiHeight());
		}
		return new FilmWindow(frame, cover, accent, Math.round(frame.left), Math.round(frame.top), Math.round(frame.left + SceneFrame.WIDTH * frame.scale),
				Math.round(frame.top + SceneFrame.HEIGHT * frame.scale));
	}

	/** Whether the shaders are wanted at all: a preview in the menu and players without the film look go without. */
	static boolean staged(boolean preview) {
		return !preview && RngConfig.get().filmLook;
	}

	/**
	 * The same for a film that is shot in real 3D and would be another one without them: it is filmed in the preview as
	 * well, unless a film is playing over the game, because there is only one stage.
	 */
	static boolean filmed(boolean preview) {
		return RngConfig.get().filmLook && !(preview && AnimationManager.INSTANCE.isPlaying());
	}

	/** Whether the film covers everything the player sees: not while it melts into the game, and not in the preview of the menu. */
	boolean whole(GuiGraphicsExtractor graphics) {
		return frame.fullscreen && cover >= 1.0F && graphics.pose().m00() == 1.0F;
	}

	/** Call after the film was drawn: behind one that covers everything the game leaves the world out. */
	void covered(GuiGraphicsExtractor graphics) {
		if (whole(graphics) && !FilmStage.isRecording()) {
			WorldBehind.cover();
		}
	}

	/** What lies under a film that melts into the game: nothing on the whole screen, else the shadow and the frame of its window. */
	void under(GuiGraphicsExtractor graphics) {
		if (!frame.fullscreen) {
			frame.drawBackdrop(graphics, cover, accent);
		}
	}

	/** Nothing but black: a pause a film takes on purpose. */
	void black(GuiGraphicsExtractor graphics) {
		under(graphics);
		Paint.fill(graphics, x0, y0, x1, y1, 0xFF000000);
		covered(graphics);
	}

	/** Draws a scene without the stage, as far as the curtains are open. */
	void plain(GuiGraphicsExtractor graphics, Runnable scene) {
		int half = Math.round((y1 - y0) / 2.0F * FilmRig.smooth(cover));
		if (half <= 0) {
			return;
		}
		boolean open = cover >= 1.0F;
		if (!open) {
			int middle = (y0 + y1) / 2;
			graphics.enableScissor(x0 - 2, middle - half - 1, x1 + 2, middle + half + 1);
		}
		frame.drawBackdrop(graphics, 1.0F, accent);
		scene.run();
		if (!open) {
			graphics.disableScissor();
		}
		covered(graphics);
	}
}
