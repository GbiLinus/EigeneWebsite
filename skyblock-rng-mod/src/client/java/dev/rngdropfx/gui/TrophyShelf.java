package dev.rngdropfx.gui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.PriceTag;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.stats.Trophies;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The clips of the trophy cabinet: a card per drop with a clip (and per clip saved by hand), with the
 * picture of the clip, the name in its rarity colour, tier, date and price; a click opens the player.
 * The drops themselves are in the sticker album ({@link TrophyAlbum}). Without {@code clipList} it shows
 * every trophy, newest first, with chips for all or only those with a clip.
 */
final class TrophyShelf extends Rows.Row {
	private static final int TOP = 28;
	private static final int GAP = 6;
	private static final int TEXT_HEIGHT = 37;
	private static final int MAX_CARDS = 120;
	private static final int PREVIEW_ROWS = 4;
	private static final int MORE_HEIGHT = 20;
	private static final int GOLD = 0xF2C94C;

	private boolean clipsOnly;
	/** Only the first rows are shown until the player asks for all; the settings below stay in reach. */
	private boolean expanded;
	private float moreHover;
	private int moreY = -1000;
	private List<Trophies.Trophy> shown = List.of();
	private int shownVersion = -1;
	private boolean shownFilter;
	private final Map<String, Float> hovers = new HashMap<>();
	private float allHover;
	private float clipHover;
	private int chipAllX;
	private int chipClipX;
	private int chipWidthAll;
	private int chipWidthClip;

	/** Only clips, without the chips and the worth (the album shows those). */
	private final boolean clipList;

	TrophyShelf(String title) {
		this(title, false);
	}

	TrophyShelf(String title, boolean clipList) {
		super(title, "");
		this.clipList = clipList;
		this.clipsOnly = clipList;
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" trophy trophies clip clips");
		for (Trophies.Trophy trophy : Trophies.all()) {
			text.append(' ').append(trophy.item == null ? "" : trophy.item.toLowerCase(Locale.ROOT));
		}
		return text.toString();
	}

	private List<Trophies.Trophy> trophies() {
		int version = Trophies.version();
		if (version != shownVersion || shownFilter != clipsOnly) {
			shownVersion = version;
			shownFilter = clipsOnly;
			List<Trophies.Trophy> list = new ArrayList<>();
			for (Trophies.Trophy trophy : Trophies.all()) {
				if (!clipsOnly || trophy.hasClip()) {
					list.add(trophy);
				}
				if (list.size() >= MAX_CARDS) {
					break;
				}
			}
			shown = list;
		}
		return shown;
	}

	/** The cards drawn now: the first rows, or all after "show all". */
	private List<Trophies.Trophy> visible(int width) {
		List<Trophies.Trophy> list = trophies();
		int preview = columns(width) * PREVIEW_ROWS;
		return expanded || list.size() <= preview ? list : list.subList(0, preview);
	}

	private boolean hasMore(int width) {
		return trophies().size() > columns(width) * PREVIEW_ROWS;
	}

	private static int columns(int width) {
		return width >= 520 ? 4 : width >= 360 ? 3 : 2;
	}

	private static int cardWidth(int width) {
		int columns = columns(width);
		return (width - 8 - (columns - 1) * GAP) / columns;
	}

	private static int thumbHeight(int cardWidth) {
		return (cardWidth - 6) * 9 / 16;
	}

	private static int cardHeight(int cardWidth) {
		return 3 + thumbHeight(cardWidth) + TEXT_HEIGHT;
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		List<Trophies.Trophy> list = visible(width);
		if (list.isEmpty()) {
			return TOP + 46;
		}
		int columns = columns(width);
		int rows = (list.size() + columns - 1) / columns;
		return TOP + rows * (cardHeight(cardWidth(width)) + GAP) + 2 + (hasMore(width) ? MORE_HEIGHT : 0);
	}

	private boolean inMore(double mouseX, double mouseY) {
		return hasMore(w) && mouseY >= moreY && mouseY < moreY + MORE_HEIGHT - 4 && mouseX >= x + w / 2 - 70 && mouseX < x + w / 2 + 70;
	}

	private int cardAt(double mouseX, double mouseY) {
		int columns = columns(w);
		int cardWidth = cardWidth(w);
		int cardHeight = cardHeight(cardWidth);
		double localX = mouseX - x - 4;
		double localY = mouseY - y - TOP;
		if (localX < 0 || localY < 0) {
			return -1;
		}
		int column = (int) (localX / (cardWidth + GAP));
		int row = (int) (localY / (cardHeight + GAP));
		if (column >= columns || localX - column * (cardWidth + GAP) > cardWidth || localY - row * (cardHeight + GAP) > cardHeight) {
			return -1;
		}
		int index = row * columns + column;
		return index < visible(w).size() ? index : -1;
	}

	private boolean inChip(double mouseX, double mouseY, int chipX, int chipWidth) {
		return mouseX >= chipX && mouseX < chipX + chipWidth && mouseY >= y + 6 && mouseY < y + 20;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		Font font = ui.font();
		List<Trophies.Trophy> list = visible(w);
		renderHeader(graphics, ui, font, mouseX, mouseY, hovered);
		if (list.isEmpty()) {
			String key = clipsOnly ? "rngdropfx.trophies.empty_clips" : "rngdropfx.trophies.empty";
			String text = Component.translatable(key).getString();
			List<String> lines = Rows.wrap(font, text, w - 40, 3);
			for (int i = 0; i < lines.size(); i++) {
				UiDraw.text(graphics, font, lines.get(i), x + (w - font.width(lines.get(i))) / 2, y + TOP + 10 + i * 11,
						Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
			return;
		}
		int columns = columns(w);
		int cardWidth = cardWidth(w);
		int cardHeight = cardHeight(cardWidth);
		int under = hovered ? cardAt(mouseX, mouseY) : -1;
		int priceChecks = 0;
		for (int i = 0; i < list.size(); i++) {
			Trophies.Trophy trophy = list.get(i);
			int cardX = x + 4 + (i % columns) * (cardWidth + GAP);
			int cardY = y + TOP + (i / columns) * (cardHeight + GAP);
			float hover = UiDraw.approach(hovers.getOrDefault(trophy.id, 0.0F), under == i ? 1.0F : 0.0F, ui.dt(), 14.0F);
			hovers.put(trophy.id, hover);
			if (trophy.coins < 0L && trophy.priceName != null && !trophy.manual && priceChecks < 4) {
				priceChecks++;
				ItemPrices.Lookup lookup = ItemPrices.lookup(trophy.priceName, trophy.priceRarity);
				if (lookup.known()) {
					Trophies.setPrice(trophy.id, lookup.coins(), lookup.market() == null ? null : lookup.market().name());
				}
			}
			renderCard(graphics, ui, font, trophy, cardX, cardY, cardWidth, cardHeight, hover);
		}
		if (under >= 0) {
			ui.tooltip(Component.literal(cardTip(list.get(under))), mouseX, mouseY);
		}
		if (hasMore(w)) {
			int rows = (list.size() + columns - 1) / columns;
			moreY = y + TOP + rows * (cardHeight + GAP) + 1;
			moreHover = UiDraw.approach(moreHover, hovered && inMore(mouseX, mouseY) ? 1.0F : 0.0F, ui.dt(), 16.0F);
			String label = expanded ? Component.translatable("rngdropfx.trophies.less").getString()
					: Component.translatable("rngdropfx.trophies.more", trophies().size()).getString();
			int labelWidth = font.width(label) + 16;
			int left = x + (w - labelWidth) / 2;
			UiDraw.roundRect(graphics, left, moreY, left + labelWidth, moreY + 14, 7, Theme.argb(0.45F + 0.45F * moreHover, Theme.HOVER));
			UiDraw.text(graphics, font, label, left + 8, moreY + 3, Theme.argb(1.0F, Theme.mix(Theme.TEXT_MUTED, ui.palette().text(), moreHover)));
		}
	}

	private void renderHeader(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, int mouseX, int mouseY, boolean hovered) {
		long total = Trophies.totalCoins();
		List<Trophies.Trophy> all = Trophies.all();
		int clips = 0;
		for (Trophies.Trophy trophy : all) {
			if (trophy.hasClip()) {
				clips++;
			}
		}
		if (clipList) {
			String count = Component.translatable("rngdropfx.album.clips", clips).getString();
			UiDraw.text(graphics, font, count, x + Rows.PAD_X, y + 9, Theme.argb(1.0F, Theme.TEXT_SUB));
			Paint.fill(graphics, x + Rows.PAD_X, y + TOP - 4, x + w - Rows.PAD_X, y + TOP - 3, Theme.argb(1.0F, Theme.LINE));
			chipAllX = -1000;
			chipClipX = -1000;
			return;
		}
		String worth = Component.translatable("rngdropfx.trophies.total", total > 0 ? PriceTag.coins(total) : "–").getString();
		UiDraw.text(graphics, font, worth, x + Rows.PAD_X, y + 9, Theme.argb(1.0F, GOLD));
		String counts = Component.translatable("rngdropfx.trophies.counts", all.size(), clips).getString();
		int countsX = x + Rows.PAD_X + font.width(worth) + 10;

		String allLabel = Component.translatable("rngdropfx.trophies.filter_all").getString();
		String clipLabel = Component.translatable("rngdropfx.trophies.filter_clips").getString();
		chipWidthAll = font.width(allLabel) + 14;
		chipWidthClip = font.width(clipLabel) + 14;
		chipClipX = x + w - Rows.PAD_X - chipWidthClip;
		chipAllX = chipClipX - 4 - chipWidthAll;
		if (countsX + font.width(counts) < chipAllX - 6) {
			UiDraw.text(graphics, font, counts, countsX, y + 9, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}
		allHover = UiDraw.approach(allHover, hovered && inChip(mouseX, mouseY, chipAllX, chipWidthAll) ? 1.0F : 0.0F, ui.dt(), 16.0F);
		clipHover = UiDraw.approach(clipHover, hovered && inChip(mouseX, mouseY, chipClipX, chipWidthClip) ? 1.0F : 0.0F, ui.dt(), 16.0F);
		chip(graphics, ui, font, allLabel, chipAllX, chipWidthAll, !clipsOnly, allHover);
		chip(graphics, ui, font, clipLabel, chipClipX, chipWidthClip, clipsOnly, clipHover);
		Paint.fill(graphics, x + Rows.PAD_X, y + TOP - 4, x + w - Rows.PAD_X, y + TOP - 3, Theme.argb(1.0F, Theme.LINE));
	}

	private void chip(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, String label, int chipX, int chipWidth, boolean on, float hover) {
		int fill = on ? Theme.argb(0.9F, ui.palette().accent()) : Theme.argb(0.5F + 0.4F * hover, Theme.HOVER);
		UiDraw.roundRect(graphics, chipX, y + 6, chipX + chipWidth, y + 20, 7, fill);
		int color = on ? Theme.argb(1.0F, ui.palette().text()) : Theme.argb(1.0F, Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hover));
		UiDraw.text(graphics, font, label, chipX + 7, y + 9, color);
	}

	private void renderCard(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, Trophies.Trophy trophy, int cardX, int cardY,
			int cardWidth, int cardHeight, float hover) {
		int lift = Math.round(hover * 2.0F);
		int top = cardY - lift;
		DropTier tier = DropTier.parse(trophy.tier, DropTier.RARE);
		int rarity = trophy.color != 0 ? trophy.color & 0xFFFFFF : tier.color();
		UiDraw.roundRect(graphics, cardX, top, cardX + cardWidth, top + cardHeight, 5, Theme.argb(1.0F, Theme.mix(Theme.TILE, Theme.HOVER, hover)));
		if (hover > 0.01F) {
			UiDraw.roundBorder(graphics, cardX, top, cardX + cardWidth, top + cardHeight, 5, Theme.argb(0.9F * hover,
					trophy.hasClip() ? ui.palette().accent() : Theme.LINE_HOVER));
		}

		int thumbX = cardX + 3;
		int thumbY = top + 3;
		int thumbWidth = cardWidth - 6;
		int thumbHeight = thumbHeight(cardWidth);
		ClipThumbnails.Thumb thumb = trophy.hasClip() ? ClipThumbnails.get(trophy.clip) : null;
		ItemStack fallback = fallback(trophy);
		if (thumb != null) {
			drawCover(graphics, thumb, thumbX, thumbY, thumbWidth, thumbHeight);
			Paint.fillGradient(graphics, thumbX, thumbY + thumbHeight - 16, thumbX + thumbWidth, thumbY + thumbHeight, 0x00000000, 0xA0000000);
			ItemImages.draw(graphics, trophy.manual ? null : trophy.item, fallback, thumbX + 10.0F, thumbY + thumbHeight - 9.0F, 14.0F);
		} else {
			Paint.fillGradient(graphics, thumbX, thumbY, thumbX + thumbWidth, thumbY + thumbHeight, Theme.argb(1.0F, Theme.mix(Theme.BG, rarity, 0.12F)),
					Theme.argb(1.0F, Theme.BG_DEEP));
			UiDraw.circle(graphics, thumbX + thumbWidth / 2.0F, thumbY + thumbHeight / 2.0F, thumbHeight * 0.42F, Theme.argb(0.10F, rarity));
			UiDraw.circle(graphics, thumbX + thumbWidth / 2.0F, thumbY + thumbHeight / 2.0F, thumbHeight * 0.28F, Theme.argb(0.12F, rarity));
			float itemSize = Math.min(thumbHeight * 0.55F, 40.0F) * (1.0F + 0.06F * hover);
			ItemImages.draw(graphics, trophy.manual ? null : trophy.item, fallback, thumbX + thumbWidth / 2.0F, thumbY + thumbHeight / 2.0F, itemSize);
		}
		if (trophy.hasClip()) {
			String time = ClipRecorder.duration(trophy.clipSeconds);
			int badgeWidth = font.width(time) + 15 + (trophy.clipMic ? 8 : 0);
			int badgeX = thumbX + thumbWidth - badgeWidth - 3;
			int badgeY = thumbY + thumbHeight - 13;
			UiDraw.roundRect(graphics, badgeX, badgeY, badgeX + badgeWidth, badgeY + 10, 3, 0xC0000000);
			playTriangle(graphics, badgeX + 4, badgeY + 2, 6, 0xFFFFFFFF);
			UiDraw.text(graphics, font, time, badgeX + 11, badgeY + 1, 0xFFFFFFFF);
			if (trophy.clipMic) {
				micIcon(graphics, badgeX + badgeWidth - 7, badgeY + 2, 0xFFFFFFFF);
			}
			if (hover > 0.01F) {
				float cx = thumbX + thumbWidth / 2.0F;
				float cy = thumbY + thumbHeight / 2.0F;
				UiDraw.circle(graphics, cx, cy, 6.0F + 5.0F * hover, Theme.argb(0.55F * hover, 0x000000));
				playTriangle(graphics, Math.round(cx - 2), Math.round(cy - 4), 9, Theme.argb(hover, 0xFFFFFF));
			}
		}

		int textX = cardX + 5;
		int textWidth = cardWidth - 10;
		int textY = thumbY + thumbHeight + 4;
		String name = trophy.manual ? Component.translatable("rngdropfx.trophies.manual").getString() : trophy.item;
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, name == null ? "" : name, textWidth), textX, textY, Theme.argb(1.0F, rarity));
		String tierName = trophy.manual ? Component.translatable("rngdropfx.trophies.manual_tier").getString()
				: Component.translatable(tier.translationKey()).getString();
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, tierName, textWidth), textX, textY + 11,
				Theme.argb(1.0F, trophy.manual ? Theme.TEXT_MUTED : tier.color()));
		String price;
		int priceColor;
		if (trophy.manual) {
			price = "";
			priceColor = Theme.TEXT_FAINT;
		} else if (trophy.coins > 0L) {
			price = "≈ " + PriceTag.coins(trophy.coins);
			priceColor = GOLD;
		} else {
			price = Component.translatable("rngdropfx.trophies.no_price").getString();
			priceColor = Theme.TEXT_FAINT;
		}
		String when = shortDate(trophy.time);
		int whenWidth = font.width(when);
		UiDraw.text(graphics, font, when, textX + textWidth - whenWidth, textY + 22, Theme.argb(1.0F, Theme.TEXT_FAINT));
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, price, textWidth - whenWidth - 4), textX, textY + 22, Theme.argb(1.0F, priceColor));
	}

	/** What a click and a right-click on this card do. */
	private static String cardTip(Trophies.Trophy trophy) {
		String first = Component.translatable(trophy.hasClip() ? "rngdropfx.trophies.tip_play" : "rngdropfx.trophies.no_clip").getString();
		if (trophy.manual || trophy.item == null) {
			return first;
		}
		boolean clipped = RngConfig.get().clipFor(trophy.item, DropTier.parse(trophy.tier, DropTier.RARE));
		return first + "  ·  " + Component.translatable(clipped ? "rngdropfx.trophies.tip_clip_off" : "rngdropfx.trophies.tip_clip_on",
				trophy.item).getString();
	}

	/** Draws the picture so it fills the frame, cutting off what sticks out. */
	private static void drawCover(GuiGraphicsExtractor graphics, ClipThumbnails.Thumb thumb, int frameX, int frameY, int frameWidth, int frameHeight) {
		float frameAspect = frameWidth / (float) frameHeight;
		float textureAspect = thumb.width() / (float) thumb.height();
		int regionWidth = thumb.width();
		int regionHeight = thumb.height();
		if (textureAspect > frameAspect) {
			regionWidth = Math.round(thumb.height() * frameAspect);
		} else {
			regionHeight = Math.round(thumb.width() / frameAspect);
		}
		float u = (thumb.width() - regionWidth) / 2.0F;
		float v = (thumb.height() - regionHeight) / 2.0F;
		graphics.blit(RenderPipelines.GUI_TEXTURED, thumb.texture(), frameX, frameY, u, v, frameWidth, frameHeight, regionWidth, regionHeight,
				thumb.width(), thumb.height());
	}

	/** A small "play" triangle pointing right, {@code size} pixels tall. */
	static void playTriangle(GuiGraphicsExtractor graphics, int left, int top, int size, int argb) {
		for (int column = 0; column < (size + 1) / 2 + 1; column++) {
			int inset = column;
			if (top + inset >= top + size - inset) {
				break;
			}
			Paint.fill(graphics, left + column, top + inset, left + column + 1, top + size - inset, argb);
		}
	}

	/** A small microphone. */
	static void micIcon(GuiGraphicsExtractor graphics, int left, int top, int argb) {
		UiDraw.roundRect(graphics, left + 1, top, left + 4, top + 4, 1, argb);
		Paint.fill(graphics, left, top + 3, left + 1, top + 5, argb);
		Paint.fill(graphics, left + 4, top + 3, left + 5, top + 5, argb);
		Paint.fill(graphics, left + 1, top + 5, left + 4, top + 6, argb);
		Paint.fill(graphics, left + 2, top + 6, left + 3, top + 7, argb);
	}

	private static ItemStack fallback(Trophies.Trophy trophy) {
		if (trophy.manual) {
			return new ItemStack(Items.ENDER_EYE);
		}
		for (DropCategory category : DropCategory.values()) {
			if (category.name().equals(trophy.category)) {
				return category.icon();
			}
		}
		return new ItemStack(Items.CHEST);
	}

	/** Day and time, the year only if it is not this year: "16.12. 09:41" or "Dec 16, 09:41". */
	static String shortDate(long millis) {
		String language = Minecraft.getInstance().getLanguageManager().getSelected();
		boolean german = language != null && language.startsWith("de");
		Instant instant = Instant.ofEpochMilli(millis);
		boolean thisYear = instant.atZone(ZoneId.systemDefault()).getYear() == java.time.LocalDate.now().getYear();
		String pattern = german ? (thisYear ? "dd.MM. HH:mm" : "dd.MM.yy") : (thisYear ? "MMM d, HH:mm" : "MMM d, yyyy");
		return DateTimeFormatter.ofPattern(pattern, german ? Locale.GERMAN : Locale.ENGLISH).withZone(ZoneId.systemDefault()).format(instant);
	}

	static String date(long millis) {
		String language = Minecraft.getInstance().getLanguageManager().getSelected();
		String pattern = language != null && language.startsWith("de") ? "dd.MM.yy HH:mm" : "yyyy-MM-dd HH:mm";
		return DateTimeFormatter.ofPattern(pattern).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis));
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		if (inChip(mouseX, mouseY, chipAllX, chipWidthAll) && clipsOnly) {
			clipsOnly = false;
			ui.clickSound(1.0F);
			return true;
		}
		if (inChip(mouseX, mouseY, chipClipX, chipWidthClip) && !clipsOnly) {
			clipsOnly = true;
			ui.clickSound(1.0F);
			return true;
		}
		if (inMore(mouseX, mouseY)) {
			expanded = !expanded;
			ui.clickSound(1.0F);
			return true;
		}
		int index = cardAt(mouseX, mouseY);
		if (index < 0) {
			return false;
		}
		Trophies.Trophy trophy = visible(w).get(index);
		if (button == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			if (trophy.manual || trophy.item == null) {
				return false;
			}
			// Right-click: clips of this item on or off from now on.
			RngConfig config = RngConfig.get();
			boolean next = !config.clipFor(trophy.item, DropTier.parse(trophy.tier, DropTier.RARE));
			config.setClipItem(trophy.item, next);
			ui.changed();
			ui.clickSound(next ? 1.15F : 0.9F);
			return true;
		}
		if (!trophy.hasClip()) {
			return false;
		}
		ui.clickSound(1.1F);
		ui.openClip(trophy);
		return true;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		if (inChip(mouseX, mouseY, chipAllX, chipWidthAll) || inChip(mouseX, mouseY, chipClipX, chipWidthClip) || inMore(mouseX, mouseY)) {
			return true;
		}
		return cardAt(mouseX, mouseY) >= 0;
	}

	@Override
	boolean highlights() {
		return false;
	}
}
