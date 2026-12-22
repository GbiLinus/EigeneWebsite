package dev.rngdropfx.ui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * Texts, lines and item pictures laid out once and drawn many times. The HUD's panels change a few times a
 * second at most; measuring, shortening and formatting their texts anew for every frame costs far more than
 * drawing them.
 */
public final class DrawList {
	private record Text(FormattedCharSequence text, int x, int y, int rgb, float strength, boolean shadow) {
	}

	private record Bar(int x1, int y1, int x2, int y2, int rgb, float strength) {
	}

	private record Picture(ItemStack stack, float x, float y, float scale) {
	}

	private final List<Text> texts = new ArrayList<>();
	private final List<Bar> bars = new ArrayList<>();
	private final List<Picture> pictures = new ArrayList<>();

	public void text(String text, int x, int y, int rgb) {
		if (!text.isEmpty()) {
			texts.add(new Text(Language.getInstance().getVisualOrder(FormattedText.of(text)), x, y, rgb, 1.0F, false));
		}
	}

	public void text(Component text, int x, int y, int rgb, boolean shadow) {
		texts.add(new Text(text.getVisualOrderText(), x, y, rgb, 1.0F, shadow));
	}

	public void bar(int x1, int y1, int x2, int y2, int rgb, float strength) {
		bars.add(new Bar(x1, y1, x2, y2, rgb, strength));
	}

	/** An item's picture with its top left corner at ({@code x}, {@code y}); 1 is 16 units. */
	public void item(ItemStack stack, float x, float y, float scale) {
		pictures.add(new Picture(stack, x, y, scale));
	}

	/** Draws everything: lines first, then the pictures, then the texts. */
	public void draw(GuiGraphicsExtractor graphics, Font font, float alpha) {
		for (Bar bar : bars) {
			Paint.fill(graphics, bar.x1, bar.y1, bar.x2, bar.y2, Theme.argb(bar.strength * alpha, bar.rgb));
		}
		for (Picture picture : pictures) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(picture.x, picture.y);
			graphics.pose().scale(picture.scale, picture.scale);
			graphics.item(picture.stack, 0, 0);
			graphics.pose().popMatrix();
		}
		for (Text text : texts) {
			int argb = Theme.argb(text.strength * alpha, text.rgb);
			if ((argb >>> 24) > 3) {
				graphics.text(font, text.text, text.x, text.y, argb, text.shadow);
			}
		}
	}
}
