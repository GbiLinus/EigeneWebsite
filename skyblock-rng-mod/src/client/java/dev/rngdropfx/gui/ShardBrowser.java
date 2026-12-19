package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.Shards;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The shard filters and the list of shards they let through. Filters are chips (Magic Find, Attack Speed,
 * Fortune, ...): a click turns one on or off; with none on, every shard of the skill groups that are on
 * counts. Below, every shard that would play an animation now, with its picture, rarity colour, skill and
 * attribute.
 */
final class ShardBrowser extends Rows.Row {
	private static final int CHIP_HEIGHT = 16;
	private static final int CHIP_GAP = 4;
	private static final int LINE = 15;

	private final Map<Shards.Filter, int[]> chips = new EnumMap<>(Shards.Filter.class);
	private final Map<Shards.Filter, Float> hovers = new EnumMap<>(Shards.Filter.class);
	private int[] clearButton;
	private float clearHover;
	private int listTop;

	ShardBrowser(String title) {
		super(title, "");
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" shard shards filter magic find attack speed");
		for (Shards.Filter filter : Shards.Filter.values()) {
			text.append(' ').append(tr(filter.translationKey()).toLowerCase(java.util.Locale.ROOT));
		}
		return text.toString();
	}

	@Override
	boolean highlights() {
		return false;
	}

	/** The shards the settings let through, in the list's order. */
	static List<Shards.Shard> passing(RngConfig config) {
		List<Shards.Shard> list = new ArrayList<>();
		for (Shards.Shard shard : Shards.all()) {
			if (Shards.wanted(config, shard)) {
				list.add(shard);
			}
		}
		return list;
	}

	private int columns() {
		return w >= 380 ? 2 : 1;
	}

	/** Lays the chips out in lines; returns the height they take. */
	private int layoutChips(Font font, int left, int top, int right) {
		int cx = left;
		int cy = top;
		for (Shards.Filter filter : Shards.Filter.values()) {
			String label = chipLabel(filter);
			int width = font.width(label) + 14;
			if (cx + width > right && cx > left) {
				cx = left;
				cy += CHIP_HEIGHT + CHIP_GAP;
			}
			chips.put(filter, new int[] {cx, cy, width});
			cx += width + CHIP_GAP;
		}
		String clear = tr("rngdropfx.shards.filter_clear");
		int clearWidth = font.width(clear) + 14;
		if (cx + clearWidth > right && cx > left) {
			cx = left;
			cy += CHIP_HEIGHT + CHIP_GAP;
		}
		clearButton = new int[] {cx, cy, clearWidth};
		return cy + CHIP_HEIGHT - top;
	}

	private static String chipLabel(Shards.Filter filter) {
		int count = 0;
		for (Shards.Shard shard : Shards.all()) {
			if (filter.matches(shard)) {
				count++;
			}
		}
		return tr(filter.translationKey()) + "  " + count;
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		w = width;
		int chipsHeight = layoutChips(ui.font(), Rows.PAD_X, 0, width - Rows.PAD_X);
		int shards = passing(RngConfig.get()).size();
		int lines = (shards + columns() - 1) / columns();
		return Rows.PAD_Y + chipsHeight + 8 + 12 + Math.max(1, lines) * LINE + Rows.PAD_Y;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		RngConfig config = RngConfig.get();
		Font font = ui.font();
		Theme.Palette palette = ui.palette();
		int top = y + Rows.PAD_Y;
		int chipsHeight = layoutChips(font, x + Rows.PAD_X, top, x + w - Rows.PAD_X);
		List<Shards.Filter> active = config.shardFilterValues();
		for (Shards.Filter filter : Shards.Filter.values()) {
			int[] chip = chips.get(filter);
			boolean on = active.contains(filter);
			boolean over = hovered && inside(mouseX, mouseY, chip);
			float hover = UiDraw.approach(hovers.getOrDefault(filter, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
			hovers.put(filter, hover);
			int fill = on ? Theme.mix(palette.strong(), palette.accent(), 0.25F * hover) : Theme.mix(Theme.TILE, Theme.HOVER, hover);
			int border = on ? palette.accent() : Theme.mix(Theme.LINE_STRONG, palette.accent(), 0.5F * hover);
			UiDraw.panel(graphics, chip[0], chip[1], chip[0] + chip[2], chip[1] + CHIP_HEIGHT, 8, Theme.argb(1.0F, fill), Theme.argb(1.0F, border));
			UiDraw.text(graphics, font, chipLabel(filter), chip[0] + 7, chip[1] + 4, Theme.argb(1.0F, on ? 0xFFFFFF : Theme.TEXT_SUB));
		}
		boolean overClear = hovered && inside(mouseX, mouseY, clearButton);
		clearHover = UiDraw.approach(clearHover, overClear ? 1.0F : 0.0F, ui.dt(), 16.0F);
		Rows.drawButton(graphics, font, palette, clearButton[0], clearButton[1], clearButton[2], CHIP_HEIGHT, tr("rngdropfx.shards.filter_clear"),
				false, clearHover);

		List<Shards.Shard> shards = passing(config);
		int statusY = top + chipsHeight + 8;
		String status = active.isEmpty() ? tr("rngdropfx.shards.count_all", shards.size(), Shards.all().size())
				: tr("rngdropfx.shards.count", shards.size(), Shards.all().size());
		UiDraw.circle(graphics, x + Rows.PAD_X + 2.5F, statusY + 3.5F, 2.5F, Theme.argb(1.0F, shards.isEmpty() ? Theme.WARNING : Theme.SUCCESS));
		UiDraw.text(graphics, font, status, x + Rows.PAD_X + 9, statusY, Theme.argb(1.0F, Theme.TEXT_SUB));
		listTop = statusY + 12;

		int columns = columns();
		int columnWidth = (w - 2 * Rows.PAD_X) / columns;
		ItemStack fallback = new ItemStack(Items.PRISMARINE_SHARD);
		for (int i = 0; i < shards.size(); i++) {
			int column = i % columns;
			int line = i / columns;
			int rowY = listTop + line * LINE;
			if (rowY > ui.height || rowY + LINE < 0) {
				continue;
			}
			Shards.Shard shard = shards.get(i);
			int left = x + Rows.PAD_X + column * columnWidth;
			ItemImages.draw(graphics, shard.name(), fallback, left + 7.0F, rowY + 6.5F, 12.0F);
			String detail = tr(shard.skill().translationKey()) + " · " + shard.attribute();
			int detailWidth = Math.min(font.width(detail), columnWidth / 2);
			String name = UiDraw.ellipsize(font, shard.name(), columnWidth - 22 - detailWidth - 8);
			UiDraw.text(graphics, font, name, left + 16, rowY + 2, Theme.argb(1.0F, shard.rarity().color()));
			String shown = UiDraw.ellipsize(font, detail, detailWidth);
			UiDraw.text(graphics, font, shown, left + columnWidth - 8 - font.width(shown), rowY + 2, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}
		if (shards.isEmpty()) {
			UiDraw.text(graphics, font, tr("rngdropfx.shards.none"), x + Rows.PAD_X, listTop + 2, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}
	}

	private static boolean inside(double mouseX, double mouseY, int[] box) {
		return box != null && mouseX >= box[0] && mouseX < box[0] + box[2] && mouseY >= box[1] && mouseY < box[1] + CHIP_HEIGHT;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		if (inside(mouseX, mouseY, clearButton)) {
			return true;
		}
		for (int[] chip : chips.values()) {
			if (inside(mouseX, mouseY, chip)) {
				return true;
			}
		}
		return false;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		RngConfig config = RngConfig.get();
		if (inside(mouseX, mouseY, clearButton)) {
			config.shardFilters.clear();
			ui.clickSound(0.9F);
			ui.changed();
			return true;
		}
		for (Map.Entry<Shards.Filter, int[]> chip : chips.entrySet()) {
			if (inside(mouseX, mouseY, chip.getValue())) {
				boolean on = !config.shardFilterValues().contains(chip.getKey());
				config.setShardFilter(chip.getKey(), on);
				ui.clickSound(on ? 1.2F : 0.9F);
				ui.changed();
				return true;
			}
		}
		return false;
	}

	/** Turns a filter on or off as a click on its chip would; used by the automated client test. */
	static void toggle(RngConfig config, Shards.Filter filter) {
		config.setShardFilter(filter, !config.shardFilterValues().contains(filter));
	}
}
