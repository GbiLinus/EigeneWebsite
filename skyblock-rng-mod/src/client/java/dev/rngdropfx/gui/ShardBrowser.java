package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.Shards;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The shard book: every shard to look up, not a setting. A search field, coloured chips for the skill, the
 * stat and the rarity, and the list of the shards that fit, each with its picture, rarity, skill and what
 * its attribute does. A click opens a shard: its attribute, family and stats and every way to get it.
 * Nothing here is saved; the chips and the search only change what the list shows.
 */
final class ShardBrowser extends Rows.Row {
	private static final int CHIP_HEIGHT = 15;
	private static final int CHIP_GAP = 4;
	private static final int SEARCH_HEIGHT = 16;
	private static final int ENTRY = 26;
	private static final int LINE = 10;

	/** A chip: where it is, what it says, its colour, whether it is chosen and what a click does. */
	private record Chip(int x, int y, int width, String label, int color, boolean on, Runnable action, String key) {
	}

	private final TextInput search = new TextInput(48, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
	});
	private Shards.Skill skill;
	private Shards.Filter filter;
	private Shards.Rarity rarity;
	/** The id of the open shard, or null. */
	private String open;

	private final List<Chip> chips = new ArrayList<>();
	private final Map<String, Float> hovers = new HashMap<>();
	private final List<int[]> entryBoxes = new ArrayList<>();
	private final List<String> entryIds = new ArrayList<>();
	private int searchTextLeft;

	ShardBrowser(String title) {
		super(title, "");
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" shard shards attribute magic find attack speed");
		for (Shards.Filter value : Shards.Filter.values()) {
			text.append(' ').append(tr(value.translationKey()).toLowerCase(Locale.ROOT));
		}
		return text.toString();
	}

	@Override
	boolean highlights() {
		return false;
	}

	// ----- What the list shows -----

	/** The list for the search and chips it was made for; made again only when they change. */
	private List<Shards.Shard> shownCache = List.of();
	private String shownKey;

	/** The shards that fit the search and the chosen chips, in the wiki's order. */
	List<Shards.Shard> shown() {
		String text = search.value();
		String key = text + "|" + skill + "|" + filter + "|" + rarity;
		if (key.equals(shownKey)) {
			return shownCache;
		}
		List<Shards.Shard> list = new ArrayList<>();
		for (Shards.Shard shard : Shards.all()) {
			if ((skill == null || shard.skill() == skill) && (filter == null || filter.matches(shard)) && (rarity == null || shard.rarity() == rarity)
					&& shard.matches(text)) {
				list.add(shard);
			}
		}
		shownKey = key;
		shownCache = list;
		return list;
	}

	/** For the automated client test: what the list shows with this search and these chips (null for all). */
	void show(String text, Shards.Skill skill, Shards.Filter filter, Shards.Rarity rarity, String openName) {
		search.setValue(text == null ? "" : text);
		this.skill = skill;
		this.filter = filter;
		this.rarity = rarity;
		Shards.Shard shard = openName == null ? null : Shards.find(openName);
		this.open = shard == null ? null : shard.id();
	}

	int shownCount() {
		return shown().size();
	}

	// ----- Layout -----

	private int lay(Font font, int left, int top, int right) {
		chips.clear();
		int[] cursor = {left, top};
		addChip(font, cursor, left, right, tr("rngdropfx.shards.all"), 0xC8CEDC, skill == null, () -> skill = null, "skill:all");
		for (Shards.Skill value : Shards.Skill.values()) {
			addChip(font, cursor, left, right, tr(value.translationKey()) + " " + Shards.count(value), value.color(), skill == value,
					() -> skill = skill == value ? null : value, "skill:" + value);
		}
		newLine(cursor, left);
		addChip(font, cursor, left, right, tr("rngdropfx.shards.every_stat"), 0xC8CEDC, filter == null, () -> filter = null, "stat:all");
		for (Shards.Filter value : Shards.Filter.values()) {
			addChip(font, cursor, left, right, tr(value.translationKey()), value.color(), filter == value, () -> filter = filter == value ? null : value,
					"stat:" + value);
		}
		newLine(cursor, left);
		addChip(font, cursor, left, right, tr("rngdropfx.shards.every_rarity"), 0xC8CEDC, rarity == null, () -> rarity = null, "rarity:all");
		for (Shards.Rarity value : Shards.Rarity.values()) {
			addChip(font, cursor, left, right, tr(value.translationKey()), value.color(), rarity == value, () -> rarity = rarity == value ? null : value,
					"rarity:" + value);
		}
		return cursor[1] + CHIP_HEIGHT - top;
	}

	private void addChip(Font font, int[] cursor, int left, int right, String label, int color, boolean on, Runnable action, String key) {
		int width = font.width(label) + 12;
		if (cursor[0] + width > right && cursor[0] > left) {
			newLine(cursor, left);
		}
		chips.add(new Chip(cursor[0], cursor[1], width, label, color, on, action, key));
		cursor[0] += width + CHIP_GAP;
	}

	private static void newLine(int[] cursor, int left) {
		if (cursor[0] > left) {
			cursor[0] = left;
			cursor[1] += CHIP_HEIGHT + CHIP_GAP;
		}
	}

	private int textWidth() {
		return w - 2 * Rows.PAD_X - 30;
	}

	private int entryHeight(Font font, Shards.Shard shard) {
		if (!shard.id().equals(open)) {
			return ENTRY;
		}
		int width = textWidth();
		int height = 4 + LINE + Math.max(1, Rows.wrap(font, effect(shard), width, 6).size()) * LINE + 4 + Rows.wrap(font, facts(shard), width, 3).size() * LINE;
		if (!shard.sources().isEmpty()) {
			height += 3 + LINE;
			for (String source : shard.sources()) {
				height += Math.max(1, Rows.wrap(font, source, width - 8, 4).size()) * LINE;
			}
		}
		return height + 6;
	}

	/** Attribute and family. */
	private static String facts(Shards.Shard shard) {
		return tr("rngdropfx.shards.attribute", shard.attribute()) + (shard.family().isEmpty() ? "" : "  ·  " + tr("rngdropfx.shards.family", shard.family()));
	}

	private static String effect(Shards.Shard shard) {
		return shard.effect().isEmpty() ? tr("rngdropfx.shards.no_effect") : shard.effect();
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		w = width;
		Font font = ui.font();
		int height = Rows.PAD_Y + SEARCH_HEIGHT + 6 + lay(font, Rows.PAD_X, 0, width - Rows.PAD_X) + 8 + 12;
		List<Shards.Shard> shards = shown();
		for (Shards.Shard shard : shards) {
			height += entryHeight(font, shard) + 2;
		}
		if (shards.isEmpty()) {
			height += ENTRY;
		}
		return height + Rows.PAD_Y;
	}

	// ----- Drawing -----

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		Font font = ui.font();
		Theme.Palette palette = ui.palette();
		int left = x + Rows.PAD_X;
		int right = x + w - Rows.PAD_X;
		int top = y + Rows.PAD_Y;

		search.x = left;
		search.y = top;
		search.width = right - left;
		search.height = SEARCH_HEIGHT;
		searchTextLeft = search.render(graphics, font, palette, ui.dt(), hovered && search.contains(mouseX, mouseY),
				tr("rngdropfx.shards.search"), "", false, true);

		int chipsTop = top + SEARCH_HEIGHT + 6;
		int chipsHeight = lay(font, left, chipsTop, right);
		for (Chip chip : chips) {
			boolean over = hovered && inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT);
			float hover = hover(chip.key(), over, ui);
			int fill = chip.on() ? Theme.mix(Theme.TILE, chip.color(), 0.38F + 0.1F * hover) : Theme.mix(Theme.TILE, chip.color(), 0.08F + 0.12F * hover);
			int border = chip.on() ? chip.color() : Theme.mix(Theme.LINE_STRONG, chip.color(), 0.3F + 0.4F * hover);
			UiDraw.panel(graphics, chip.x(), chip.y(), chip.x() + chip.width(), chip.y() + CHIP_HEIGHT, 7, Theme.argb(1.0F, fill),
					Theme.argb(1.0F, border));
			int text = chip.on() ? 0xFFFFFF : Theme.mix(Theme.TEXT_SUB, chip.color(), 0.45F);
			UiDraw.text(graphics, font, chip.label(), chip.x() + 6, chip.y() + 4, Theme.argb(1.0F, text));
		}

		List<Shards.Shard> shards = shown();
		int statusY = chipsTop + chipsHeight + 8;
		UiDraw.circle(graphics, left + 2.5F, statusY + 3.5F, 2.5F, Theme.argb(1.0F, shards.isEmpty() ? Theme.WARNING : palette.accent()));
		UiDraw.text(graphics, font, tr("rngdropfx.shards.shown", shards.size(), Shards.all().size()), left + 9, statusY,
				Theme.argb(1.0F, Theme.TEXT_SUB));

		entryBoxes.clear();
		entryIds.clear();
		int rowY = statusY + 12;
		ItemStack fallback = Stacks.of(Items.PRISMARINE_SHARD);
		for (Shards.Shard shard : shards) {
			int height = entryHeight(font, shard);
			if (rowY < ui.height && rowY + height > 0) {
				drawEntry(graphics, font, ui, shard, left, rowY, right, height, fallback, hovered, mouseX, mouseY);
			}
			entryBoxes.add(new int[] {left, rowY, right - left, height});
			entryIds.add(shard.id());
			rowY += height + 2;
		}
		if (shards.isEmpty()) {
			UiDraw.text(graphics, font, tr("rngdropfx.shards.none"), left, rowY + 4, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}
	}

	private void drawEntry(GuiGraphicsExtractor graphics, Font font, RngMenuScreen ui, Shards.Shard shard, int left, int top, int right, int height,
			ItemStack fallback, boolean hovered, int mouseX, int mouseY) {
		boolean isOpen = shard.id().equals(open);
		boolean over = hovered && inside(mouseX, mouseY, left, top, right - left, height);
		float hover = hover("entry:" + shard.id(), over, ui);
		int color = shard.rarity().color();
		int fill = Theme.mix(Theme.TILE, color, isOpen ? 0.12F : 0.03F + 0.07F * hover);
		int border = Theme.mix(Theme.LINE, color, isOpen ? 0.6F : 0.15F + 0.35F * hover);
		UiDraw.panel(graphics, left, top, right, top + height, 5, Theme.argb(1.0F, fill), Theme.argb(1.0F, border));
		// A strip in the rarity's colour on the left.
		Paint.fill(graphics, left + 1, top + 3, left + 3, top + height - 3, Theme.argb(1.0F, color));

		ItemImages.draw(graphics, shard.name(), fallback, left + 15.0F, top + 13.0F, 16.0F);
		int textLeft = left + 26;
		int width = right - textLeft - 6;
		String tag = tr(shard.rarity().translationKey()) + " · " + tr(shard.skill().translationKey());
		int tagWidth = font.width(tag);
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, shard.name(), width - tagWidth - 8), textLeft, top + 4, Theme.argb(1.0F, color));
		UiDraw.text(graphics, font, tr(shard.rarity().translationKey()), right - 6 - tagWidth, top + 4, Theme.argb(1.0F, color));
		UiDraw.text(graphics, font, " · " + tr(shard.skill().translationKey()), right - 6 - tagWidth + font.width(tr(shard.rarity().translationKey())),
				top + 4, Theme.argb(1.0F, shard.skill().color()));
		if (!isOpen) {
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, effect(shard), width), textLeft, top + 14, Theme.argb(1.0F, Theme.TEXT_SUB));
			return;
		}
		int lineY = top + 4 + LINE;
		for (String line : Rows.wrap(font, effect(shard), textWidth(), 6)) {
			UiDraw.text(graphics, font, line, textLeft, lineY, Theme.argb(1.0F, Theme.TEXT));
			lineY += LINE;
		}
		lineY += 4;
		for (String line : Rows.wrap(font, facts(shard), textWidth(), 3)) {
			UiDraw.text(graphics, font, line, textLeft, lineY, Theme.argb(1.0F, Theme.TEXT_MUTED));
			lineY += LINE;
		}
		if (!shard.sources().isEmpty()) {
			lineY += 3;
			UiDraw.text(graphics, font, tr("rngdropfx.shards.sources"), textLeft, lineY, Theme.argb(1.0F, ui.palette().accent()));
			lineY += LINE;
			for (String source : shard.sources()) {
				List<String> lines = Rows.wrap(font, source, textWidth() - 8, 4);
				UiDraw.circle(graphics, textLeft + 2.0F, lineY + 3.5F, 1.5F, Theme.argb(1.0F, shard.skill().color()));
				for (String line : lines) {
					UiDraw.text(graphics, font, line, textLeft + 8, lineY, Theme.argb(1.0F, Theme.TEXT_SUB));
					lineY += LINE;
				}
			}
		}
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
		if (search.contains(mouseX, mouseY)) {
			return true;
		}
		for (Chip chip : chips) {
			if (inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT)) {
				return true;
			}
		}
		for (int[] box : entryBoxes) {
			if (inside(mouseX, mouseY, box[0], box[1], box[2], box[3])) {
				return true;
			}
		}
		return false;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		if (search.contains(mouseX, mouseY)) {
			search.click(ui.font(), mouseX, searchTextLeft);
			ui.focus(search);
			return true;
		}
		for (Chip chip : chips) {
			if (inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT)) {
				chip.action().run();
				ui.clickSound(chip.on() ? 0.9F : 1.2F);
				return true;
			}
		}
		for (int i = 0; i < entryBoxes.size(); i++) {
			int[] box = entryBoxes.get(i);
			if (inside(mouseX, mouseY, box[0], box[1], box[2], box[3])) {
				String id = entryIds.get(i);
				open = id.equals(open) ? null : id;
				ui.clickSound(open == null ? 0.9F : 1.15F);
				return true;
			}
		}
		return false;
	}
}
