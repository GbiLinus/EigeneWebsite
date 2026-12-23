package dev.rngdropfx.fx;

import java.util.Locale;

import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.items.ItemPrices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The line under a drop that says what it is worth: "≈ 82.5M Coins · Lowest BIN" in coin gold, a
 * quiet "Price loading …" until the price has arrived, or "No market price".
 */
public final class PriceTag {
	/** The gold of SkyBlock's coins. */
	static final int GOLD = 0xFFD45A;
	private static final int QUIET = 0xB8B0C8;

	private PriceTag() {
	}

	/** The line for this drop, or null if prices are switched off or it is no item. */
	static Line line(DropEvent event) {
		return isItem(event) ? line(ItemPrices.lookup(priceName(event), petRarity(event))) : null;
	}

	/** The line for an item, or null if prices are switched off. */
	static Line line(String itemName) {
		return line(ItemPrices.lookup(itemName));
	}

	private static Line line(ItemPrices.Lookup lookup) {
		return switch (lookup.state()) {
			case OFF -> null;
			case LOADING -> new Line(Component.translatable("rngdropfx.price.loading").getString(), QUIET, false);
			case NONE -> new Line(Component.translatable("rngdropfx.price.none").getString(), QUIET, false);
			case KNOWN -> new Line(Component.translatable("rngdropfx.price.known", ItemPrices.format(lookup.coins(), decimalComma()),
					Component.translatable(lookup.market() == ItemPrices.Market.BAZAAR ? "rngdropfx.price.bazaar" : "rngdropfx.price.auction")
							.getString()).getString(), GOLD, true);
		};
	}

	/** True for drops that are items; a sea creature or a boss that spawned has no price. */
	public static boolean isItem(DropEvent event) {
		return !event.headline().toUpperCase(Locale.ROOT).contains("SPAWN");
	}

	/** Starts loading the drop's price, so it is there when the animation shows it. */
	public static void prefetch(DropEvent event) {
		if (isItem(event)) {
			ItemPrices.prefetch(priceName(event), petRarity(event));
		}
	}

	/** The name to look the price up by: a pet drop ("PET DROP! Phoenix") is the pet, not an item called Phoenix. */
	public static String priceName(DropEvent event) {
		String name = event.itemName();
		if (isPet(event) && !name.toLowerCase(Locale.ROOT).endsWith(" pet")) {
			return name + " Pet";
		}
		return name;
	}

	/** A pet's rarity from the colour its name has in chat, or null for an item. */
	public static String petRarity(DropEvent event) {
		if (!isPet(event)) {
			return null;
		}
		return switch (event.itemColor()) {
			case 0xFFFFFF -> "COMMON";
			case 0x55FF55 -> "UNCOMMON";
			case 0x5555FF -> "RARE";
			case 0xAA00AA -> "EPIC";
			case 0xFFAA00 -> "LEGENDARY";
			case 0xFF55FF -> "MYTHIC";
			default -> null;
		};
	}

	private static boolean isPet(DropEvent event) {
		return event.headline().toUpperCase(Locale.ROOT).startsWith("PET DROP");
	}

	/**
	 * Draws the drop's line centred at {@code centerX}, kept between {@code left} and {@code right}.
	 *
	 * @return the height it took, 0 if there is no line
	 */
	static float draw(GuiGraphicsExtractor graphics, Font font, DropEvent event, float centerX, float y, float scale, float alpha, float left,
			float right) {
		return draw(graphics, line(event), font, centerX, y, scale, alpha, left, right);
	}

	/** Draws a line from {@link #line}; nothing for null. Returns the height it took. */
	static float draw(GuiGraphicsExtractor graphics, Line line, Font font, float centerX, float y, float scale, float alpha, float left,
			float right) {
		if (line == null) {
			return 0.0F;
		}
		if (alpha > 0.02F) {
			float a = line.known() ? alpha : alpha * 0.7F;
			SceneReveal.fitted(graphics, font, line.text(), centerX, y, scale, FxMath.argb(a, line.color()), line.known(), left, right);
		}
		return 9.0F * scale + 2.0F;
	}

	/**
	 * The widest the line can get, in unscaled pixels: room kept for it from the start, so a panel
	 * does not jump when the price arrives.
	 */
	static int reservedWidth(Font font) {
		int width = Math.max(font.width(Component.translatable("rngdropfx.price.loading").getString()),
				font.width(Component.translatable("rngdropfx.price.none").getString()));
		for (String market : new String[] {"rngdropfx.price.bazaar", "rngdropfx.price.auction"}) {
			width = Math.max(width, font.width(Component.translatable("rngdropfx.price.known", "888.8M",
					Component.translatable(market).getString()).getString()));
		}
		return width;
	}

	/** Coins written short in the player's language, e.g. 82.5M or 82,5M. */
	public static String coins(long coins) {
		return ItemPrices.format(coins, decimalComma());
	}

	/** A count, shortened from ten thousand on: 640, 4325, 43k. */
	static String count(long count) {
		return count >= 10_000L ? coins(count) : String.valueOf(count);
	}

	/** German and many other languages write 82,5 instead of 82.5. */
	private static boolean decimalComma() {
		String language = Minecraft.getInstance().getLanguageManager().getSelected();
		if (language == null || language.length() < 2) {
			return false;
		}
		return switch (language.substring(0, 2)) {
			case "de", "fr", "es", "it", "nl", "pl", "pt", "ru", "cs", "da", "fi", "nb", "nn", "sv", "tr", "uk", "hu", "ro", "id" -> true;
			default -> false;
		};
	}

	/** One line of text and its colour; {@code known} is true when it shows a price. */
	record Line(String text, int color, boolean known) {
	}
}
