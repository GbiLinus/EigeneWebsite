package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.PriceTag;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.stats.Album;
import dev.rngdropfx.stats.Trophies;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The trophy cabinet as a sticker album, like a football sticker book: a page per area or event, a
 * numbered place for every drop known there, from the commonest to the rarest. A found drop is a sticker
 * with its picture; finding it again counts up on the sticker ("×3") instead of adding another card. Empty
 * places show their number and what belongs there. Chips choose the page, the arrows turn it.
 */
final class TrophyAlbum extends Rows.Row {
	private static final int HEADER = 30;
	private static final int CHIP_HEIGHT = 15;
	private static final int CHIP_GAP = 4;
	private static final int BAND = 30;
	private static final int GAP = 5;
	private static final int GOLD = 0xF2C94C;
	private static final int PAPER = 0xF1EAD7;

	private List<Album.Page> pages = List.of();
	private int pagesVersion = -1;
	/** The page shown, by its area; the first page with a find when nothing was chosen yet. */
	private DropCategory page;

	private record Chip(int x, int y, int width, DropCategory category) {
	}

	/** A sticker on screen, for clicks and the tooltip. */
	private record Slot(int x, int y, int width, int height, Album.Sticker sticker, Album.Found found) {
	}

	private final List<Chip> chips = new ArrayList<>();
	private final List<Slot> slots = new ArrayList<>();
	private final Map<String, Float> hovers = new HashMap<>();
	/** The item key waiting for its second Shift+right-click to leave the album, and until when. */
	private String removeArmed;
	private long removeArmedUntil;
	private int[] previous = new int[4];
	private int[] next = new int[4];

	TrophyAlbum(String title) {
		super(title, "");
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	boolean highlights() {
		return false;
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" trophy trophies album sticker sammelalbum");
		for (Trophies.Trophy trophy : Trophies.all()) {
			text.append(' ').append(trophy.item == null ? "" : trophy.item.toLowerCase(Locale.ROOT));
		}
		return text.toString();
	}

	private List<Album.Page> pages() {
		int version = Trophies.version();
		if (version != pagesVersion) {
			pagesVersion = version;
			pages = Album.build(Trophies.all());
		}
		return pages;
	}

	private Album.Page current() {
		List<Album.Page> all = pages();
		if (all.isEmpty()) {
			return null;
		}
		if (page != null) {
			for (Album.Page candidate : all) {
				if (candidate.category() == page) {
					return candidate;
				}
			}
		}
		for (Album.Page candidate : all) {
			if (candidate.drops() > 0) {
				page = candidate.category();
				return candidate;
			}
		}
		page = all.get(0).category();
		return all.get(0);
	}

	/** Shows the page of this area; for the automated client test. */
	void showPage(DropCategory category) {
		page = category;
	}

	private void turn(int direction) {
		List<Album.Page> all = pages();
		Album.Page shown = current();
		if (shown == null) {
			return;
		}
		int index = all.indexOf(shown);
		page = all.get(Math.floorMod(index + direction, all.size())).category();
	}

	// ----- Layout -----

	private static int columns(int width) {
		return width >= 560 ? 7 : width >= 470 ? 6 : width >= 380 ? 5 : width >= 300 ? 4 : 3;
	}

	private int stickerWidth() {
		int inner = w - 2 * Rows.PAD_X;
		int columns = columns(w);
		return (inner - (columns - 1) * GAP) / columns;
	}

	private int stickerHeight() {
		return Math.max(58, Math.min(80, Math.round(stickerWidth() * 1.22F)));
	}

	private int layChips(Font font, int left, int top, int right) {
		chips.clear();
		int cx = left;
		int cy = top;
		for (Album.Page candidate : pages()) {
			String label = chipLabel(candidate);
			int width = font.width(label) + 22;
			if (cx + width > right && cx > left) {
				cx = left;
				cy += CHIP_HEIGHT + CHIP_GAP;
			}
			chips.add(new Chip(cx, cy, width, candidate.category()));
			cx += width + CHIP_GAP;
		}
		return chips.isEmpty() ? 0 : cy + CHIP_HEIGHT - top;
	}

	private static String chipLabel(Album.Page candidate) {
		// The short name of the page ("Revenant", "Dungeons"); the band above the stickers has the full one.
		String name = tr("rngdropfx.album.page." + candidate.category().id());
		return candidate.total() > 0 ? name + " " + candidate.collected() + "/" + candidate.total() : name + " " + candidate.drops();
	}

	private int gridHeight(int count) {
		if (count == 0) {
			return 0;
		}
		int columns = columns(w);
		int rows = (count + columns - 1) / columns;
		return rows * (stickerHeight() + GAP) - GAP;
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		w = width;
		Font font = ui.font();
		int height = HEADER + layChips(font, Rows.PAD_X, 0, width - Rows.PAD_X) + 8;
		Album.Page shown = current();
		if (shown == null) {
			return height + 30;
		}
		height += BAND + 8 + gridHeight(shown.stickers().size());
		if (!shown.extras().isEmpty()) {
			height += (shown.stickers().isEmpty() ? 0 : 14) + 12 + gridHeight(shown.extras().size());
		}
		return height + Rows.PAD_Y + 4;
	}

	// ----- Drawing -----

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		Font font = ui.font();
		int left = x + Rows.PAD_X;
		int right = x + w - Rows.PAD_X;
		List<Album.Page> all = pages();
		int[] progress = Album.progress(all);

		// Worth, stickers in all, and a bar that fills as the album does.
		long worth = Trophies.totalCoins();
		String worthText = tr("rngdropfx.trophies.total", worth > 0 ? PriceTag.coins(worth) : "–");
		UiDraw.text(graphics, font, worthText, left, y + 7, Theme.argb(1.0F, GOLD));
		String count = tr("rngdropfx.album.progress", progress[0], progress[1]);
		UiDraw.text(graphics, font, count, right - font.width(count), y + 7, Theme.argb(1.0F, Theme.TEXT_SUB));
		UiDraw.roundRect(graphics, left, y + 19, right, y + 23, 2, Theme.argb(1.0F, Theme.TILE));
		if (progress[1] > 0 && progress[0] > 0) {
			int filled = left + Math.max(3, Math.round((right - left) * progress[0] / (float) progress[1]));
			Paint.fillGradient(graphics, left, y + 19, filled, y + 23, Theme.argb(1.0F, 0xF7DD7A), Theme.argb(1.0F, GOLD));
		}

		// The pages to choose from.
		int chipsTop = y + HEADER;
		int chipsHeight = layChips(font, left, chipsTop, right);
		for (Chip chip : chips) {
			Album.Page candidate = find(all, chip.category());
			boolean selected = chip.category() == page;
			boolean over = hovered && inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT);
			float hover = hover("chip:" + chip.category(), over, ui);
			int color = chip.category().color();
			boolean complete = candidate != null && candidate.complete();
			int fill = selected ? Theme.mix(Theme.TILE, color, 0.42F) : Theme.mix(Theme.TILE, color, 0.08F + 0.12F * hover);
			int border = complete ? GOLD : selected ? color : Theme.mix(Theme.LINE_STRONG, color, 0.3F + 0.4F * hover);
			UiDraw.panel(graphics, chip.x(), chip.y(), chip.x() + chip.width(), chip.y() + CHIP_HEIGHT, 7, Theme.argb(1.0F, fill), Theme.argb(1.0F, border));
			graphics.pose().pushMatrix();
			graphics.pose().translate(chip.x() + 4, chip.y() + 2.5F);
			graphics.pose().scale(0.625F, 0.625F);
			graphics.item(chip.category().icon(), 0, 0);
			graphics.pose().popMatrix();
			int text = selected ? 0xFFFFFF : Theme.mix(Theme.TEXT_SUB, color, 0.45F);
			UiDraw.text(graphics, font, candidate == null ? "" : chipLabel(candidate), chip.x() + 17, chip.y() + 4, Theme.argb(1.0F, text));
		}

		Album.Page shown = current();
		slots.clear();
		if (shown == null) {
			UiDraw.text(graphics, font, tr("rngdropfx.album.empty"), left, chipsTop + chipsHeight + 14, Theme.argb(1.0F, Theme.TEXT_MUTED));
			return;
		}
		int bandTop = chipsTop + chipsHeight + 8;
		drawBand(graphics, ui, font, shown, left, bandTop, right, mouseX, mouseY, hovered);

		int gridTop = bandTop + BAND + 8;
		int sw = stickerWidth();
		int sh = stickerHeight();
		int columns = columns(w);
		for (int i = 0; i < shown.stickers().size(); i++) {
			Album.Sticker sticker = shown.stickers().get(i);
			int sx = left + (i % columns) * (sw + GAP);
			int sy = gridTop + (i / columns) * (sh + GAP);
			Album.Found found = shown.found().get(sticker.key());
			slots.add(new Slot(sx, sy, sw, sh, sticker, found));
			if (sy > ui.height || sy + sh < 0) {
				continue;
			}
			boolean over = hovered && inside(mouseX, mouseY, sx, sy, sw, sh);
			float hover = hover("s:" + shown.category() + sticker.number(), over, ui);
			if (found == null) {
				drawEmpty(graphics, font, sticker, sx, sy, sw, sh, hover);
			} else {
				drawSticker(graphics, ui, font, String.valueOf(sticker.number()), found, shown.category(), sx, sy, sw, sh, hover);
				drawArmed(graphics, font, found, sx, sy, sw, sh);
			}
		}
		if (!shown.extras().isEmpty()) {
			int extrasTop = gridTop + gridHeight(shown.stickers().size()) + (shown.stickers().isEmpty() ? 0 : 14);
			UiDraw.label(graphics, font, tr("rngdropfx.album.extras"), left, extrasTop, Theme.argb(1.0F, Theme.TEXT_FAINT));
			int extraTop = extrasTop + 12;
			for (int i = 0; i < shown.extras().size(); i++) {
				Album.Found found = shown.extras().get(i);
				int sx = left + (i % columns) * (sw + GAP);
				int sy = extraTop + (i / columns) * (sh + GAP);
				slots.add(new Slot(sx, sy, sw, sh, null, found));
				if (sy > ui.height || sy + sh < 0) {
					continue;
				}
				boolean over = hovered && inside(mouseX, mouseY, sx, sy, sw, sh);
				float hover = hover("e:" + shown.category() + found.key(), over, ui);
				drawSticker(graphics, ui, font, "+", found, shown.category(), sx, sy, sw, sh, hover);
				drawArmed(graphics, font, found, sx, sy, sw, sh);
			}
		}
		lookUpPrices(shown);

		for (Slot slot : slots) {
			if (hovered && inside(mouseX, mouseY, slot.x(), slot.y(), slot.width(), slot.height())) {
				ui.tooltipLines(tooltip(slot), mouseX, mouseY);
				break;
			}
		}
	}

	/** The page's title band: icon, name, how full it is, and the arrows to turn the page. */
	private void drawBand(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, Album.Page shown, int left, int top, int right, int mouseX,
			int mouseY, boolean hovered) {
		int color = shown.category().color();
		UiDraw.panel(graphics, left, top, right, top + BAND, 6, Theme.argb(1.0F, Theme.mix(Theme.TILE, color, 0.16F)),
				Theme.argb(1.0F, shown.complete() ? GOLD : Theme.mix(Theme.LINE_STRONG, color, 0.5F)));
		Paint.fillGradient(graphics, left + 1, top + 1, right - 1, top + BAND / 2, Theme.argb(0.18F, color), Theme.argb(0.0F, color));
		previous = new int[] {left + 4, top + 7, 16, 16};
		next = new int[] {right - 20, top + 7, 16, 16};
		for (int[] arrow : new int[][] {previous, next}) {
			boolean over = hovered && inside(mouseX, mouseY, arrow[0], arrow[1], arrow[2], arrow[3]);
			float hover = hover(arrow == previous ? "prev" : "next", over, ui);
			Rows.drawButton(graphics, font, ui.palette(), arrow[0], arrow[1], arrow[2], arrow[3], arrow == previous ? "◀" : "▶", false, hover);
		}
		graphics.item(shown.category().icon(), left + 26, top + 7);
		String name = tr(shown.category().translationKey());
		graphics.text(font, Component.literal(name).withStyle(ChatFormatting.BOLD), left + 46, top + 6, Theme.argb(1.0F, Theme.mix(Theme.TEXT, color, 0.25F)),
				false);
		String sub;
		if (shown.total() > 0) {
			sub = shown.complete() ? tr("rngdropfx.album.page_complete") : tr("rngdropfx.album.page_progress", shown.collected(), shown.total());
		} else {
			sub = tr("rngdropfx.album.page_extras", shown.drops());
		}
		UiDraw.text(graphics, font, sub, left + 46, top + 17, Theme.argb(1.0F, shown.complete() ? GOLD : Theme.TEXT_MUTED));
		if (shown.total() > 0) {
			int barRight = right - 28;
			int barLeft = Math.max(left + 46 + font.width(name) + 40, barRight - 120);
			if (barRight - barLeft > 20) {
				UiDraw.roundRect(graphics, barLeft, top + 13, barRight, top + 17, 2, Theme.argb(1.0F, Theme.BG));
				int filled = barLeft + Math.round((barRight - barLeft) * shown.collected() / (float) shown.total());
				if (filled > barLeft) {
					UiDraw.roundRect(graphics, barLeft, top + 13, Math.max(barLeft + 3, filled), top + 17, 2, Theme.argb(1.0F, shown.complete() ? GOLD : color));
				}
			}
		}
	}

	/** A red veil over a sticker waiting for its second Shift+right-click. */
	private void drawArmed(GuiGraphicsExtractor graphics, Font font, Album.Found found, int sx, int sy, int sw, int sh) {
		if (!found.key().equals(removeArmed) || System.currentTimeMillis() >= removeArmedUntil) {
			return;
		}
		UiDraw.roundRect(graphics, sx, sy, sx + sw, sy + sh, 3, Theme.argb(0.72F, 0x5A0E16));
		UiDraw.roundBorder(graphics, sx, sy, sx + sw, sy + sh, 3, Theme.argb(1.0F, Theme.DANGER));
		List<String> lines = Rows.wrap(font, tr("rngdropfx.album.remove_again"), sw - 6, 4);
		int ty = sy + (sh - lines.size() * 10) / 2;
		for (String line : lines) {
			UiDraw.text(graphics, font, line, sx + (sw - font.width(line)) / 2, ty, Theme.argb(1.0F, 0xFFFFFF));
			ty += 10;
		}
	}

	/** An empty place: a dashed frame, its number, and what belongs there in faint letters. */
	private static void drawEmpty(GuiGraphicsExtractor graphics, Font font, Album.Sticker sticker, int sx, int sy, int sw, int sh, float hover) {
		Paint.fill(graphics, sx, sy, sx + sw, sy + sh, Theme.argb(0.55F + 0.25F * hover, Theme.BG));
		int dash = Theme.argb(0.7F + 0.3F * hover, Theme.LINE_STRONG);
		for (int dx = sx; dx < sx + sw; dx += 6) {
			Paint.fill(graphics, dx, sy, Math.min(sx + sw, dx + 3), sy + 1, dash);
			Paint.fill(graphics, dx, sy + sh - 1, Math.min(sx + sw, dx + 3), sy + sh, dash);
		}
		for (int dy = sy; dy < sy + sh; dy += 6) {
			Paint.fill(graphics, sx, dy, sx + 1, Math.min(sy + sh, dy + 3), dash);
			Paint.fill(graphics, sx + sw - 1, dy, sx + sw, Math.min(sy + sh, dy + 3), dash);
		}
		String number = String.valueOf(sticker.number());
		graphics.pose().pushMatrix();
		graphics.pose().translate(sx + sw / 2.0F, sy + sh / 2.0F - 9.0F);
		graphics.pose().scale(1.6F, 1.6F);
		graphics.text(font, number, -font.width(number) / 2, 0, Theme.argb(0.55F + 0.3F * hover, Theme.TEXT_FAINT), false);
		graphics.pose().popMatrix();
		UiDraw.circle(graphics, sx + sw - 5.0F, sy + 5.0F, 2.0F, Theme.argb(0.8F, sticker.tier().color()));
		String name = UiDraw.ellipsize(font, sticker.name(), sw - 6);
		UiDraw.text(graphics, font, name, sx + (sw - font.width(name)) / 2, sy + sh - 11, Theme.argb(0.5F + 0.4F * hover, Theme.TEXT_FAINT));
	}

	/** A found sticker: paper edge, the area's colour, the picture, the name, how often it was found. */
	private static void drawSticker(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, String number, Album.Found found, DropCategory category,
			int sx, int sy, int sw, int sh, float hover) {
		int lift = Math.round(hover * 2.0F);
		int top = sy - lift;
		DropTier tier = found.bestTier();
		int rarity = found.color() != 0 ? found.color() : tier.color();
		// The paper of the sticker, then the picture area in the colour of the area.
		UiDraw.roundRect(graphics, sx, top, sx + sw, top + sh, 3, Theme.argb(1.0F, PAPER));
		Paint.fillGradient(graphics, sx + 2, top + 2, sx + sw - 2, top + sh - 13, Theme.argb(1.0F, Theme.mix(0x1A2033, category.color(), 0.45F)),
				Theme.argb(1.0F, Theme.mix(0x0D111C, category.color(), 0.18F)));
		UiDraw.roundBorder(graphics, sx + 2, top + 2, sx + sw - 2, top + sh - 13, 2, Theme.argb(1.0F, tier.color()));
		UiDraw.circle(graphics, sx + sw / 2.0F, top + (sh - 13) / 2.0F + 2.0F, Math.min(sw, sh) * 0.28F, Theme.argb(0.18F, rarity));
		float size = Math.min(sw - 14, sh - 30) * (1.0F + 0.06F * hover);
		ItemImages.draw(graphics, found.item(), category.icon(), sx + sw / 2.0F, top + (sh - 13) / 2.0F + 2.0F, Math.max(14.0F, size));
		// A shine passing over the rarest stickers.
		if (tier.atLeast(DropTier.PRAY_RNGESUS)) {
			float phase = ((System.nanoTime() / 1.0E9F) * 0.45F + number.hashCode() * 0.13F) % 1.0F;
			int band = sx + Math.round((sw + 20) * phase) - 14;
			for (int row = 0; row < sh - 15; row += 2) {
				int bx = band + row / 2;
				int from = Math.max(sx + 2, bx);
				int to = Math.min(sx + sw - 2, bx + 5);
				if (to > from) {
					Paint.fill(graphics, from, top + 2 + row, to, top + 4 + row, Theme.argb(0.16F, 0xFFFFFF));
				}
			}
		}
		// The number, on the paper strip below the picture, and the name.
		UiDraw.text(graphics, font, number, sx + 3, top + sh - 11, Theme.argb(1.0F, 0x7A6F58));
		int numberWidth = font.width(number) + 6;
		String name = UiDraw.ellipsize(font, found.item(), sw - numberWidth - 3);
		UiDraw.text(graphics, font, name, sx + numberWidth, top + sh - 11, Theme.argb(1.0F, Theme.mix(rarity, 0x000000, 0.35F)));
		if (found.count() > 1) {
			String times = "×" + found.count();
			int badge = font.width(times) + 6;
			UiDraw.roundRect(graphics, sx + sw - badge - 3, top + 4, sx + sw - 3, top + 14, 4, Theme.argb(1.0F, GOLD));
			UiDraw.text(graphics, font, times, sx + sw - badge, top + 5, Theme.argb(1.0F, 0x2A1E05));
		}
		if (found.newestClip() != null) {
			TrophyShelf.playTriangle(graphics, sx + 5, top + 5, 7, Theme.argb(1.0F, 0xFFFFFF));
		}
	}

	private static List<Component> tooltip(Slot slot) {
		List<Component> lines = new ArrayList<>();
		Album.Found found = slot.found();
		if (found == null) {
			Album.Sticker sticker = slot.sticker();
			lines.add(Component.literal("#" + sticker.number() + "  " + sticker.name()).withStyle(ChatFormatting.GRAY));
			lines.add(Component.literal(tr(sticker.tier().translationKey())).withColor(sticker.tier().color()));
			lines.add(Component.literal(tr("rngdropfx.album.missing")).withStyle(ChatFormatting.DARK_GRAY));
			return lines;
		}
		String prefix = slot.sticker() == null ? "" : "#" + slot.sticker().number() + "  ";
		lines.add(Component.literal(prefix + found.item()).withColor(found.color() != 0 ? found.color() : found.bestTier().color()));
		lines.add(Component.literal(tr(found.bestTier().translationKey())).withColor(found.bestTier().color()));
		lines.add(Component.literal(tr("rngdropfx.album.found_times", found.count())).withStyle(ChatFormatting.WHITE));
		lines.add(Component.literal(tr("rngdropfx.album.first", TrophyShelf.shortDate(found.first()))).withStyle(ChatFormatting.GRAY));
		if (found.count() > 1) {
			lines.add(Component.literal(tr("rngdropfx.album.last", TrophyShelf.shortDate(found.last()))).withStyle(ChatFormatting.GRAY));
		}
		if (found.bestCoins() > 0L) {
			lines.add(Component.literal("≈ " + PriceTag.coins(found.bestCoins())).withColor(GOLD));
		}
		if (found.newestClip() != null) {
			lines.add(Component.literal(tr("rngdropfx.album.play")).withStyle(ChatFormatting.AQUA));
		}
		if (found.newest() != null && !found.newest().manual) {
			boolean clipped = RngConfig.get().clipFor(found.item(), found.bestTier());
			lines.add(Component.literal(tr(clipped ? "rngdropfx.trophies.tip_clip_off" : "rngdropfx.trophies.tip_clip_on", found.item()))
					.withStyle(ChatFormatting.DARK_GRAY));
		}
		lines.add(Component.literal(tr("rngdropfx.album.remove_tip")).withStyle(ChatFormatting.DARK_GRAY));
		return lines;
	}

	/** Looks up a few missing prices each frame, for the stickers on the page. */
	private static void lookUpPrices(Album.Page shown) {
		int checks = 0;
		List<Album.Found> all = new ArrayList<>(shown.found().values());
		all.addAll(shown.extras());
		for (Album.Found found : all) {
			Trophies.Trophy trophy = found.newest();
			if (checks >= 3) {
				return;
			}
			if (trophy != null && trophy.coins < 0L && trophy.priceName != null && !trophy.manual) {
				checks++;
				ItemPrices.Lookup lookup = ItemPrices.lookup(trophy.priceName, trophy.priceRarity);
				if (lookup.known()) {
					Trophies.setPrice(trophy.id, lookup.coins(), lookup.market() == null ? null : lookup.market().name());
				}
			}
		}
	}

	private static Album.Page find(List<Album.Page> all, DropCategory category) {
		for (Album.Page candidate : all) {
			if (candidate.category() == category) {
				return candidate;
			}
		}
		return null;
	}

	private float hover(String key, boolean over, RngMenuScreen ui) {
		float value = UiDraw.approach(hovers.getOrDefault(key, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
		hovers.put(key, value);
		return value;
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	// ----- Clicks -----

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		for (Chip chip : chips) {
			if (inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT)) {
				return true;
			}
		}
		if (inside(mouseX, mouseY, previous[0], previous[1], previous[2], previous[3]) || inside(mouseX, mouseY, next[0], next[1], next[2], next[3])) {
			return true;
		}
		for (Slot slot : slots) {
			if (slot.found() != null && inside(mouseX, mouseY, slot.x(), slot.y(), slot.width(), slot.height())) {
				return true;
			}
		}
		return false;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		for (Chip chip : chips) {
			if (inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT)) {
				page = chip.category();
				ui.clickSound(1.1F);
				return true;
			}
		}
		if (inside(mouseX, mouseY, previous[0], previous[1], previous[2], previous[3])) {
			turn(-1);
			ui.clickSound(0.95F);
			return true;
		}
		if (inside(mouseX, mouseY, next[0], next[1], next[2], next[3])) {
			turn(1);
			ui.clickSound(1.05F);
			return true;
		}
		for (Slot slot : slots) {
			Album.Found found = slot.found();
			if (found == null || !inside(mouseX, mouseY, slot.x(), slot.y(), slot.width(), slot.height())) {
				continue;
			}
			if (button == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT && shiftDown()) {
				// Shift+right-click twice: the item leaves the album (a drop that was no real one).
				long now = System.currentTimeMillis();
				if (found.key().equals(removeArmed) && now < removeArmedUntil) {
					Trophies.removeItem(found.key());
					removeArmed = null;
					ui.clickSound(0.7F);
				} else {
					removeArmed = found.key();
					removeArmedUntil = now + 3000L;
					ui.clickSound(0.85F);
				}
				return true;
			}
			if (button == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
				// Right-click: clips of this item on or off from now on, as in the clip list.
				RngConfig config = RngConfig.get();
				boolean on = !config.clipFor(found.item(), found.bestTier());
				config.setClipItem(found.item(), on);
				ui.changed();
				ui.clickSound(on ? 1.15F : 0.9F);
				return true;
			}
			if (found.newestClip() != null) {
				ui.clickSound(1.1F);
				ui.openClip(found.newestClip());
				return true;
			}
			return false;
		}
		return false;
	}

	private static boolean shiftDown() {
		long window = net.minecraft.client.Minecraft.getInstance().getWindow().handle();
		return org.lwjgl.glfw.GLFW.glfwGetKey(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS
				|| org.lwjgl.glfw.GLFW.glfwGetKey(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
	}

	/** Takes an item out of the album as two Shift+right-clicks would; for the automated client test. */
	static int removeForTest(String key) {
		return Trophies.removeItem(key);
	}

	/** The stack used when an item has no picture. */
	static ItemStack icon(DropCategory category) {
		return category.icon();
	}
}
