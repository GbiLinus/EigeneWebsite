package dev.rngdropfx.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.glfw.GLFW;

/**
 * A mouse pointer drawn by the mod on top of every screen. The game leaves the pointer to the operating system, and on
 * some computers that one stays invisible; this one is part of the picture, so it always shows. While it is drawn the
 * system's pointer is hidden, so there are never two.
 */
public final class OwnCursor {
	private static final int INK = 0xFF14171F;
	private static final int PAPER = 0xFFFFFFFF;

	/** The arrow for the size of the window, made anew when that changes. */
	private static PointerShape shape;
	private static DynamicTexture texture;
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
	public static void onFrame(GuiGraphicsExtractor graphics, Window window, CursorType wish) {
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
				draw(graphics, window, minecraft.mouseHandler.getScaledXPos(window), minecraft.mouseHandler.getScaledYPos(window), wish);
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

	/** Draws it in whole pixels of the screen: nothing of it falls between two of them. */
	private static void draw(GuiGraphicsExtractor graphics, Window window, double guiX, double guiY, CursorType wish) {
		int height = PointerShape.heightFor(window.getHeight());
		float pixels = Math.max(1.0F, window.getGuiScale());
		int x = (int) Math.floor(guiX * pixels);
		int y = (int) Math.floor(guiY * pixels);
		graphics.nextStratum();
		graphics.pose().pushMatrix();
		graphics.pose().scale(1.0F / pixels, 1.0F / pixels);
		if (wish == CursorTypes.IBEAM) {
			// The thin bar over text fields.
			int thick = Math.max(1, Math.round(height / 13.0F));
			int top = y - height / 2;
			graphics.fill(x - thick, top - thick, x + 2 * thick, top + height + thick, INK);
			graphics.fill(x, top, x + thick, top + height, PAPER);
		} else {
			arrow(height);
			int left = x - shape.tip;
			int top = y - shape.tip;
			graphics.blit(texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST), left, top, left + shape.size, top + shape.size,
					0.0F, 1.0F, 0.0F, 1.0F);
		}
		graphics.pose().popMatrix();
	}

	/** Makes the arrow's picture for this height, unless it is there. */
	private static void arrow(int height) {
		if (texture != null && shape.height == height) {
			return;
		}
		PointerShape made = new PointerShape(height);
		NativeImage image = new NativeImage(made.size, made.size, false);
		for (int i = 0; i < made.argb.length; i++) {
			image.setPixel(i % made.size, i / made.size, made.argb[i]);
		}
		DynamicTexture before = texture;
		texture = new DynamicTexture(() -> "RNG Drop FX mouse pointer", image);
		shape = made;
		if (before != null) {
			before.close();
		}
	}
}
