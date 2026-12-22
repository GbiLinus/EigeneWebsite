package dev.rngdropfx.fx;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Where a scene is drawn. A scene is laid out on a stage of {@link #WIDTH} × {@link #HEIGHT} units.
 * In fullscreen the screen goes black and the stage fills it; otherwise the stage sits in a framed
 * window near the top of the screen and the game stays visible around it.
 */
final class SceneFrame {
	static final float WIDTH = 320.0F;
	static final float HEIGHT = 180.0F;

	final float left;
	final float top;
	final float scale;
	final boolean fullscreen;

	private SceneFrame(float left, float top, float scale, boolean fullscreen) {
		this.left = left;
		this.top = top;
		this.scale = scale;
		this.fullscreen = fullscreen;
	}

	/** Fits the stage to the screen: the whole screen in fullscreen, a window of the HUD size otherwise. */
	static SceneFrame fit(int width, int height, boolean fullscreen) {
		return fit(width, height, fullscreen, 1.0F);
	}

	/** Like the other, with the window {@code boost} times bigger (as far as the screen allows). */
	static SceneFrame fit(int width, int height, boolean fullscreen, float boost) {
		if (fullscreen) {
			float scale = Math.min(width / WIDTH, height / HEIGHT);
			return new SceneFrame((width - WIDTH * scale) / 2.0F, (height - HEIGHT * scale) / 2.0F, scale, true);
		}
		RngConfig config = RngConfig.get();
		float scale = Math.min(config.hudScaleValue() * 1.15F * boost, Math.min((width - 12.0F) / WIDTH, (height - 12.0F) / HEIGHT));
		float top = Math.max(6.0F, Math.min(height * 0.08F + config.hudYOffset, height - HEIGHT * scale - 6.0F));
		return new SceneFrame((width - WIDTH * scale) / 2.0F, top, scale, false);
	}

	/**
	 * Covers the game behind the stage: black over the whole screen in fullscreen, a shadow and a
	 * frame around the window otherwise.
	 *
	 * @param cover 0..1, fades the scene in and out
	 */
	void drawBackdrop(GuiGraphicsExtractor graphics, float cover, int accent) {
		if (fullscreen) {
			Paint.fill(graphics, 0, 0, graphics.guiWidth(), graphics.guiHeight(), FxMath.argb(cover, 0x000000));
			return;
		}
		int x0 = Math.round(left);
		int y0 = Math.round(top);
		int x1 = Math.round(left + WIDTH * scale);
		int y1 = Math.round(top + HEIGHT * scale);
		UiDraw.shadow(graphics, x0 - 2, y0 - 2, x1 + 2, y1 + 2, 8, cover);
		UiDraw.roundRect(graphics, x0 - 2, y0 - 2, x1 + 2, y1 + 2, 6, FxMath.argb(cover, 0x000000));
		int border = Theme.hudThemed() ? FxMath.mix(Theme.LINE_STRONG, accent, 0.4F) : accent;
		UiDraw.roundBorder(graphics, x0 - 2, y0 - 2, x1 + 2, y1 + 2, 6, FxMath.argb(cover, border));
	}

	/** Moves the pose onto the stage: afterwards (0, 0) is its top left corner and one unit is one stage unit. */
	void push(GuiGraphicsExtractor graphics) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(left, top);
		graphics.pose().scale(scale, scale);
	}

	void pop(GuiGraphicsExtractor graphics) {
		graphics.pose().popMatrix();
	}

	/** Keeps drawing inside the stage. Call after {@link #push}; the rectangle follows the pose. */
	void clip(GuiGraphicsExtractor graphics) {
		graphics.enableScissor(0, 0, Math.round(WIDTH), Math.round(HEIGHT));
	}

	void unclip(GuiGraphicsExtractor graphics) {
		graphics.disableScissor();
	}

	/** Screen position of a stage point, for confetti. */
	float screenX(float stageX) {
		return left + stageX * scale;
	}

	float screenY(float stageY) {
		return top + stageY * scale;
	}
}
