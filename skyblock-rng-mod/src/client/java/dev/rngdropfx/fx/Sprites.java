package dev.rngdropfx.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Pieces of the game's own entity textures, drawn flat on the GUI: the player's skin, the Enderman
 * and the Zombie. One texel is one unit before the pose scale, so a scene scales them as it likes.
 * Also a filled triangle for shapes that discs and strips cannot make.
 */
final class Sprites {
	static final Identifier ENDERMAN = Identifier.withDefaultNamespace("textures/entity/enderman/enderman.png");
	static final Identifier ENDERMAN_EYES = Identifier.withDefaultNamespace("textures/entity/enderman/enderman_eyes.png");
	static final Identifier ZOMBIE = Identifier.withDefaultNamespace("textures/entity/zombie/zombie.png");

	/** Sub-rows per GUI pixel for triangles, so slanted edges stay smooth. */
	private static final float SUB = 2.0F;

	private Sprites() {
	}

	/**
	 * Draws the texture region ({@code u}, {@code v}, {@code w} × {@code h}) with its top left corner at
	 * ({@code x}, {@code y}), tinted with {@code argb} (0xFFFFFFFF keeps the colours).
	 */
	static void part(GuiGraphicsExtractor graphics, Identifier texture, int textureWidth, int textureHeight, int u, int v, int w, int h,
			float x, float y, int argb) {
		if ((argb >>> 24) == 0) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, u, v, w, h, textureWidth, textureHeight, argb);
		graphics.pose().popMatrix();
	}

	/** White with this alpha, times a brightness of 0..1 (for parts further back). */
	static int tint(float alpha, float brightness) {
		int value = Math.round(255.0F * FxMath.clamp01(brightness));
		return FxMath.argb(alpha, value << 16 | value << 8 | value);
	}

	/** A tint from an RGB colour and an alpha. */
	static int tint(float alpha, int rgb) {
		return FxMath.argb(alpha, rgb);
	}

	// ----- The player -----

	/** The skin of the player, or the default skin when there is none (in the menu before joining a world). */
	static PlayerSkin playerSkin() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null) {
			try {
				return minecraft.player.getSkin();
			} catch (RuntimeException e) {
				// Fall through to the default skin.
			}
		}
		return DefaultPlayerSkin.getDefaultSkin();
	}

	static Identifier skinTexture(PlayerSkin skin) {
		return skin.body().texturePath();
	}

	static boolean slim(PlayerSkin skin) {
		return skin.model() == PlayerModelType.SLIM;
	}

	/**
	 * The player seen from the side, facing right (+x), standing on ({@code x}, {@code y}) with its feet.
	 * Parts turn around their joints: angles in radians, 0 = hanging straight down, positive =
	 * forwards (towards +x).
	 *
	 * @param scale    stage units per texel
	 * @param nearArm  the arm in front, e.g. the one with the sword
	 * @param farArm   the arm behind the body
	 * @param nearLeg  the leg in front
	 * @param farLeg   the leg behind
	 * @param lean     the whole body leans forwards by this angle
	 * @param handItem called with the pose at the near hand (after the arm's turn), to draw the held item; may be null
	 */
	static void playerSide(GuiGraphicsExtractor graphics, PlayerSkin skin, float x, float y, float scale, float nearArm, float farArm,
			float nearLeg, float farLeg, float lean, float alpha, Runnable handItem) {
		Identifier texture = skinTexture(skin);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		// Feet at 0; the hip is 12 texels up, the shoulder joint 22, the neck 24.
		graphics.pose().translate(0.0F, -12.0F);
		graphics.pose().rotate(lean);

		// Far leg and far arm, darker.
		limb(graphics, texture, 0, 20, 4, 12, 0.0F, farLeg, tint(alpha, 0.62F), null);
		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, -10.0F);
		limb(graphics, texture, 40, 20, 4, 12, 2.0F, farArm, tint(alpha, 0.62F), null);
		graphics.pose().popMatrix();

		// Near leg, with the trousers layer.
		limb(graphics, texture, 0, 20, 4, 12, 0.0F, nearLeg, tint(alpha, 1.0F), null);
		limb(graphics, texture, 0, 36, 4, 12, 0.0F, nearLeg, tint(alpha, 1.0F), null);

		// Body (its right side is 4 texels deep), with the jacket layer.
		part(graphics, texture, 64, 64, 16, 20, 4, 12, -2.0F, -12.0F, tint(alpha, 1.0F));
		part(graphics, texture, 64, 64, 16, 36, 4, 12, -2.0F, -12.0F, tint(alpha, 1.0F));

		// Head: right side, front on the right, with the hat layer a little bigger.
		part(graphics, texture, 64, 64, 0, 8, 8, 8, -4.0F, -20.0F, tint(alpha, 1.0F));
		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, -16.0F);
		graphics.pose().scale(1.125F, 1.125F);
		part(graphics, texture, 64, 64, 32, 8, 8, 8, -4.0F, -4.0F, tint(alpha, 1.0F));
		graphics.pose().popMatrix();

		// Near arm with its sleeve, and what it holds.
		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, -10.0F);
		limb(graphics, texture, 40, 20, 4, 12, 2.0F, nearArm, tint(alpha, 1.0F), handItem);
		limb(graphics, texture, 40, 36, 4, 12, 2.0F, nearArm, tint(alpha, 1.0F), null);
		graphics.pose().popMatrix();

		graphics.pose().popMatrix();
	}

	/**
	 * A limb hanging from its joint at the current origin, turned by {@code angle}; the joint sits
	 * {@code pivot} texels below its top. Draws {@code end} at the far end, after the turn.
	 */
	private static void limb(GuiGraphicsExtractor graphics, Identifier texture, int u, int v, int w, int h, float pivot, float angle, int argb,
			Runnable end) {
		graphics.pose().pushMatrix();
		// Positive angles swing forwards (+x): with y pointing down, that is a turn by -angle.
		graphics.pose().rotate(-angle);
		part(graphics, texture, 64, 64, u, v, w, h, -w / 2.0F, -pivot, argb);
		if (end != null) {
			graphics.pose().translate(0.0F, h - pivot - 1.0F);
			end.run();
		}
		graphics.pose().popMatrix();
	}

	// ----- Shapes -----

	/** A filled triangle. */
	static void triangle(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
		if ((argb >>> 24) == 0 || Polygons.triangle(graphics, x1, y1, x2, y2, x3, y3, argb)) {
			return;
		}
		// Row by row, if the graphics card cannot be handed the triangle itself.
		// Sort by y.
		if (y2 < y1) {
			float tx = x1, ty = y1;
			x1 = x2; y1 = y2; x2 = tx; y2 = ty;
		}
		if (y3 < y1) {
			float tx = x1, ty = y1;
			x1 = x3; y1 = y3; x3 = tx; y3 = ty;
		}
		if (y3 < y2) {
			float tx = x2, ty = y2;
			x2 = x3; y2 = y3; x3 = tx; y3 = ty;
		}
		if (y3 - y1 < 0.01F) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().scale(1.0F / SUB, 1.0F / SUB);
		int top = Math.round(y1 * SUB);
		int bottom = Math.round(y3 * SUB);
		for (int row = top; row < bottom; row++) {
			float y = (row + 0.5F) / SUB;
			float a = x1 + (x3 - x1) * (y - y1) / (y3 - y1);
			float b;
			if (y < y2) {
				b = y2 - y1 < 0.001F ? x2 : x1 + (x2 - x1) * (y - y1) / (y2 - y1);
			} else {
				b = y3 - y2 < 0.001F ? x2 : x2 + (x3 - x2) * (y - y2) / (y3 - y2);
			}
			int left = Math.round(Math.min(a, b) * SUB);
			int right = Math.round(Math.max(a, b) * SUB);
			if (right > left) {
				graphics.fill(left, row, right, row + 1, argb);
			}
		}
		graphics.pose().popMatrix();
	}

	/** A four-cornered shape as two triangles, corners in order around it. */
	static void quad(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int argb) {
		if ((argb >>> 24) == 0 || Polygons.quad(graphics, x1, y1, x2, y2, x3, y3, x4, y4, argb)) {
			return;
		}
		triangle(graphics, x1, y1, x2, y2, x3, y3, argb);
		triangle(graphics, x1, y1, x3, y3, x4, y4, argb);
	}

	/** A straight bar from one point to another, {@code width} wide. */
	static void bar(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float width, int argb) {
		float dx = x2 - x1;
		float dy = y2 - y1;
		float length = (float) Math.sqrt(dx * dx + dy * dy);
		if (length < 0.01F) {
			return;
		}
		float nx = -dy / length * width / 2.0F;
		float ny = dx / length * width / 2.0F;
		quad(graphics, x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, argb);
	}

	/** Damage numbers in the colours of a SkyBlock critical hit: "✧12,345✧" running white, yellow, gold, red. */
	static final int[] CRIT_COLORS = {0xFFFFFF, 0xFFFF55, 0xFFAA00, 0xFF5555, 0xFF5555, 0xFFFFFF};
}
