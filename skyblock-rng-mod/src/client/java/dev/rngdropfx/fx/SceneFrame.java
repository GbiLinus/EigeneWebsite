package dev.rngdropfx.fx;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Where a scene is drawn. A scene is laid out on a stage of {@link #WIDTH} × {@link #HEIGHT} units.
 * In fullscreen the stage fills the screen; otherwise the stage sits in a framed window near the top
 * of the screen and the game stays visible around it.
 *
 * <p>Few windows are exactly 16:9. So that no black strips are left at the sides or above and below,
 * the picture of a film uses {@link #picture}, which covers the whole screen and loses a little at two
 * edges, and what must stay readable uses {@link #fit}, all of which is on the screen.
 */
final class SceneFrame {
	static final float WIDTH = 320.0F;
	static final float HEIGHT = 180.0F;

	final float left;
	final float top;
	final float scale;
	final boolean fullscreen;
	/** What can be seen, in stage units: the stage, and in fullscreen everything beside it up to the edges of the screen. */
	final int seenLeft;
	final int seenTop;
	final int seenRight;
	final int seenBottom;
	/** How much smaller the stage must be drawn so that all of it is on the screen; 1 if it is anyway. */
	final float whole;

	private SceneFrame(float left, float top, float scale, boolean fullscreen) {
		this(left, top, scale, fullscreen, 1.0F);
	}

	private SceneFrame(float left, float top, float scale, boolean fullscreen, float whole) {
		this.whole = whole;
		this.left = left;
		this.top = top;
		this.scale = scale;
		this.fullscreen = fullscreen;
		int beside = fullscreen ? (int) Math.ceil(Math.max(0.0F, left / scale)) : 0;
		int above = fullscreen ? (int) Math.ceil(Math.max(0.0F, top / scale)) : 0;
		this.seenLeft = -beside;
		this.seenTop = -above;
		this.seenRight = (int) WIDTH + beside;
		this.seenBottom = (int) HEIGHT + above;
	}

	/** The picture of a fullscreen film: big enough that the stage covers the whole screen, whatever its shape. */
	static SceneFrame cover(int width, int height) {
		float scale = Math.max(width / WIDTH, height / HEIGHT);
		return new SceneFrame((width - WIDTH * scale) / 2.0F, (height - HEIGHT * scale) / 2.0F, scale, true,
				Math.min(width / WIDTH, height / HEIGHT) / scale);
	}

	/** For titles on a picture that covers the screen: from here on the whole stage is on it. Pop the pose afterwards. */
	void pushWhole(GuiGraphicsExtractor graphics) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(WIDTH / 2.0F, HEIGHT / 2.0F);
		graphics.pose().scale(whole, whole);
		graphics.pose().translate(-WIDTH / 2.0F, -HEIGHT / 2.0F);
	}

	/** Where the picture belongs when what lies over it is laid out on {@code this}. */
	SceneFrame picture(GuiGraphicsExtractor graphics) {
		return fullscreen ? cover(graphics.guiWidth(), graphics.guiHeight()) : this;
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

	/** Keeps drawing inside what can be seen. Call after {@link #push}; the rectangle follows the pose. */
	void clip(GuiGraphicsExtractor graphics) {
		graphics.enableScissor(seenLeft, seenTop, seenRight, seenBottom);
	}

	/** One colour over everything that can be seen. Call after {@link #push}. */
	void fill(GuiGraphicsExtractor graphics, int argb) {
		Paint.fill(graphics, seenLeft, seenTop, seenRight, seenBottom, argb);
	}

	/**
	 * The bars of a wide screen above and below the picture, if the player wants them.
	 *
	 * @param height of each, in stage units
	 */
	void bars(GuiGraphicsExtractor graphics, float height, float alpha) {
		int bar = Math.round(bar(height));
		if (bar > 0) {
			Paint.fill(graphics, seenLeft, seenTop, seenRight, seenTop + bar, FxMath.argb(alpha, 0x000000));
			Paint.fill(graphics, seenLeft, seenBottom - bar, seenRight, seenBottom, FxMath.argb(alpha, 0x000000));
		}
	}

	/** How high those bars are: 0 unless the player switched them on. */
	static float bar(float height) {
		return RngConfig.get().cinemaBars ? height : 0.0F;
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
