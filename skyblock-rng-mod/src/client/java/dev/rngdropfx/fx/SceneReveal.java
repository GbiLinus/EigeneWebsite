package dev.rngdropfx.fx;

import java.util.Locale;

import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.items.ItemImages;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The end of a scene: the drop with light rays behind it, then its headline, its name in its
 * rarity colour, a line about where it came from and the tier with the drop number. Drawn in stage
 * units around a centre point.
 */
final class SceneReveal {
	private SceneReveal() {
	}

	/**
	 * @param since     seconds since the reveal began
	 * @param itemX     where the item is drawn (it may still be on its way to the middle)
	 * @param itemY     the same, vertical
	 * @param itemSize  size of the item once it has popped up
	 * @param textY     top of the headline
	 * @param accent    colour of the rays and the glow
	 * @param subtitle  the line under the name, e.g. "Voidgloom Seraph"
	 * @param big       false for a small, modest reveal: no rays, a smaller name
	 */
	static void draw(GuiGraphicsExtractor graphics, Font font, DropEvent event, int dropNumber, ItemStack fallback, float t, float since,
			float itemX, float itemY, float itemSize, float textX, float textY, float alpha, int accent, String subtitle, boolean big,
			boolean rays) {
		if (alpha <= 0.01F) {
			return;
		}
		float in = FxMath.easeOutCubic(FxMath.clamp01(since / 0.6F));
		if (big) {
			if (rays) {
				DropAnimation.drawRays(graphics, itemX, itemY, t, alpha * in, Math.max(3, event.tier().level()), itemSize / 40.0F, accent);
			}
			Shapes.softDisc(graphics, itemX, itemY, itemSize * 1.3F * in, FxMath.argb(0.07F * alpha, accent), 2);
			Shapes.softDisc(graphics, itemX, itemY, itemSize * 0.8F * in, FxMath.argb(0.1F * alpha, accent), 2);
		} else {
			Shapes.softDisc(graphics, itemX, itemY, itemSize * 0.8F * in, FxMath.argb(0.06F * alpha, accent), 2);
		}

		float pop = FxMath.easeOutBack(FxMath.clamp01((since - 0.05F) / 0.5F));
		float bob = (float) Math.sin(t * 2.2F) * itemSize * 0.03F;
		float size = itemSize * pop;
		if (size > 0.5F) {
			ItemImages.draw(graphics, imageName(event), fallback, itemX, itemY + bob, size);
		}

		float textAlpha = alpha * FxMath.clamp01((since - 0.3F) / 0.4F);
		if (textAlpha <= 0.02F) {
			return;
		}
		float y = textY;
		String headline = event.headline().isEmpty()
				? Component.translatable(event.tier().translationKey()).getString().toUpperCase(Locale.ROOT) + "!"
				: event.headline();
		centered(graphics, font, headline, textX, y, big ? 1.0F : 0.8F, FxMath.argb(textAlpha, event.tier().color()), true);
		y += big ? 12.0F : 10.0F;
		String name = event.itemName();
		float nameScale = big ? 1.7F : 1.15F;
		float maxWidth = SceneFrame.WIDTH - 20.0F;
		float nameWidth = DropAnimation.textWidth(font, name, true) * nameScale;
		if (nameWidth > maxWidth) {
			nameScale *= maxWidth / nameWidth;
			nameWidth = maxWidth;
		}
		int itemColor = event.itemColor() == 0 ? 0xFFFFFF : event.itemColor();
		float unscaled = nameWidth / nameScale;
		float nameCenter = Math.max(10.0F + nameWidth / 2.0F, Math.min(SceneFrame.WIDTH - 10.0F - nameWidth / 2.0F, textX));
		DropAnimation.drawChars(graphics, font, name, nameCenter - nameWidth / 2.0F, y, nameScale, true, textAlpha, big ? 0.8F : 0.0F, t,
				(index, charCenter) -> DropAnimation.shine(itemColor, charCenter, t, unscaled));
		y += 9.0F * nameScale + 4.0F;
		if (!subtitle.isEmpty()) {
			fitted(graphics, font, subtitle, textX, y, 0.85F, FxMath.argb(textAlpha * 0.9F, 0xE0D8F0), true);
			y += 11.0F;
		}
		String footer = Component.translatable("rngdropfx.hud.footer", Component.translatable(event.tier().translationKey()).getString(),
				dropNumber).getString();
		if (!event.bonus().isEmpty()) {
			footer = footer + "  ·  " + event.bonus();
		}
		fitted(graphics, font, footer, textX, y, 0.7F, FxMath.argb(textAlpha * 0.75F, 0xC8C0D8), false);
	}

	/** Like {@link #centered}, but kept on the stage: moved in from the edge, and smaller if it is wider than the stage. */
	static void fitted(GuiGraphicsExtractor graphics, Font font, String text, float centerX, float y, float scale, int argb, boolean shadow) {
		float margin = 6.0F;
		float width = font.width(text) * scale;
		float room = SceneFrame.WIDTH - 2.0F * margin;
		if (width > room) {
			scale *= room / width;
			width = room;
		}
		float x = Math.max(margin + width / 2.0F, Math.min(SceneFrame.WIDTH - margin - width / 2.0F, centerX));
		centered(graphics, font, text, x, y, scale, argb, shadow);
	}

	/** Pets are listed as "… Pet" in the item list. */
	static String imageName(DropEvent event) {
		String name = event.itemName();
		if (event.headline().toUpperCase(Locale.ROOT).startsWith("PET") && !name.toLowerCase(Locale.ROOT).endsWith(" pet")) {
			return name + " Pet";
		}
		return name;
	}

	static void centered(GuiGraphicsExtractor graphics, Font font, String text, float centerX, float y, float scale, int argb, boolean shadow) {
		if ((argb >>> 24) <= 3 || text.isEmpty()) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX - font.width(text) * scale / 2.0F, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, 0, 0, argb, shadow);
		graphics.pose().popMatrix();
	}

	/** The skip hint in the bottom right corner of the screen, in screen coordinates. */
	static void skipHint(GuiGraphicsExtractor graphics, Font font, float alpha) {
		String key = dev.rngdropfx.RngDropFxClient.skipKeyName();
		if (key.isEmpty() || alpha <= 0.02F) {
			return;
		}
		String hint = Component.translatable("rngdropfx.movie.skip", key).getString();
		graphics.text(font, hint, graphics.guiWidth() - font.width(hint) - 6, graphics.guiHeight() - 12, FxMath.argb(0.45F * alpha, 0xFFFFFF), false);
	}
}
