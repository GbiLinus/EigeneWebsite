package dev.rngdropfx.ui;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;

/**
 * A mouse pointer drawn by the mod on top of every screen. The game leaves the pointer to the operating system, and on
 * some computers that one stays invisible; this one is part of the picture, so it always shows. While it is drawn the
 * system's pointer is hidden, so there are never two.
 */
public final class OwnCursor {
	/** The arrow in pixels of the screen, its tip at 0, 0: x and y of each corner, clockwise. */
	private static final float[] ARROW = {0.0F, 0.0F, 15.5F, 15.5F, 9.0F, 15.5F, 12.6F, 23.4F, 8.9F, 25.0F, 5.4F, 17.1F, 0.0F, 22.0F};
	private static final int INK = 0xFF10131C;
	private static final int PAPER = 0xFFFFFFFF;

	/** True while the system's pointer is hidden because this one is drawn. */
	private static boolean hidden;
	private static boolean broken;
	private static boolean drawn;

	private OwnCursor() {
	}

	/** True if the last frame had this pointer. Used by the automated client test. */
	public static boolean isDrawn() {
		return drawn;
	}

	/** Called at the end of every frame's GUI, with the shape the screen asks for. */
	public static void onFrame(GuiGraphicsExtractor graphics, Window window, CursorType shape) {
		drawn = false;
		if (broken) {
			return;
		}
		try {
			Minecraft minecraft = Minecraft.getInstance();
			boolean wanted = RngConfig.get().ownCursor && !minecraft.mouseHandler.isMouseGrabbed()
					&& (minecraft.gui.screen() != null || minecraft.gui.overlay() != null);
			systemPointer(window, wanted);
			if (wanted) {
				draw(graphics, (float) minecraft.mouseHandler.getScaledXPos(window), (float) minecraft.mouseHandler.getScaledYPos(window),
						size(window.getHeight()), 1.0F / Math.max(1.0F, window.getGuiScale()), shape);
				drawn = true;
			}
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			RngDropFxClient.LOGGER.error("The mod's mouse pointer was switched off", e);
			if (hidden) {
				hidden = false;
				GLFW.glfwSetInputMode(window.handle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
			}
		}
	}

	/** Hides the system's pointer or brings it back; leaves it alone while the game holds the mouse. */
	private static void systemPointer(Window window, boolean hide) {
		if (hide) {
			if (GLFW.glfwGetInputMode(window.handle(), GLFW.GLFW_CURSOR) != GLFW.GLFW_CURSOR_HIDDEN) {
				GLFW.glfwSetInputMode(window.handle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
			}
			hidden = true;
		} else if (hidden) {
			hidden = false;
			if (GLFW.glfwGetInputMode(window.handle(), GLFW.GLFW_CURSOR) == GLFW.GLFW_CURSOR_HIDDEN) {
				GLFW.glfwSetInputMode(window.handle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
			}
		}
	}

	/** Pixels of the screen per pixel of the arrow: as big as a usual pointer, bigger on screens with many pixels. */
	static float size(int windowHeight) {
		return Math.max(0.9F, Math.min(2.2F, windowHeight / 1200.0F));
	}

	/** @param pixel how big a pixel of the screen is in GUI units */
	private static void draw(GuiGraphicsExtractor graphics, float x, float y, float size, float pixel, CursorType shape) {
		graphics.nextStratum();
		if (shape == CursorTypes.IBEAM) {
			// Whole pixels, or the thin bar would fall between two of them.
			float middleX = Math.round(x / pixel) * pixel;
			float middleY = Math.round(y / pixel) * pixel;
			int thick = Math.max(1, Math.round(size));
			beam(graphics, middleX, middleY, pixel, thick, thick, INK);
			beam(graphics, middleX, middleY, pixel, thick, 0, PAPER);
			return;
		}
		float scale = size * pixel;
		// The dark rim: the arrow a little moved to every side. Then the arrow itself, tinted over things to click.
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI * i / 4.0;
			arrow(graphics, x + (float) Math.cos(angle) * 1.6F * scale, y + (float) Math.sin(angle) * 1.6F * scale, scale, INK);
		}
		arrow(graphics, x, y, scale, shape == CursorTypes.POINTING_HAND ? 0xFF000000 | Theme.accent() : PAPER);
	}

	private static void arrow(GuiGraphicsExtractor graphics, float x, float y, float scale, int argb) {
		float[] at = new float[ARROW.length];
		for (int i = 0; i < at.length; i += 2) {
			at[i] = x + ARROW[i] * scale;
			at[i + 1] = y + ARROW[i + 1] * scale;
		}
		// The head as two triangles that meet at the tip, and the handle.
		Paint.triangle(graphics, at[0], at[1], at[4], at[5], at[2], at[3], argb);
		Paint.quad(graphics, at[0], at[1], at[12], at[13], at[10], at[11], at[4], at[5], argb);
		Paint.quad(graphics, at[4], at[5], at[10], at[11], at[8], at[9], at[6], at[7], argb);
	}

	/** The bar over text fields: {@code thick} pixels to each side, with {@code rim} pixels around it. */
	private static void beam(GuiGraphicsExtractor graphics, float x, float y, float pixel, int thick, int rim, int argb) {
		float half = (thick + rim) * pixel;
		float high = (10 * thick + rim) * pixel;
		float foot = (4 * thick + rim) * pixel;
		float end = (thick + 2 * rim) * pixel;
		Paint.rect(graphics, x - half, y - high, x + half, y + high, argb);
		Paint.rect(graphics, x - foot, y - high, x + foot, y - high + end, argb);
		Paint.rect(graphics, x - foot, y + high - end, x + foot, y + high, argb);
	}
}
