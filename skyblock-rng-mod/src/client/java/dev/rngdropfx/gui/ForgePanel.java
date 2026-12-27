package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.forge.ForgeProfit;
import dev.rngdropfx.forge.ForgeRecipes;
import dev.rngdropfx.forge.ForgeReminder;
import dev.rngdropfx.forge.ForgeState;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.tools.CommandKeys;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The rows of the Forge page: what is forged now, and what would bring the most money. */
final class ForgePanel {
	private static final int GOLD = 0xF5C542;
	private static final int LINE = 10;

	private ForgePanel() {
	}

	static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	static String coins(double amount) {
		return ProfitTable.coins(Math.round(amount));
	}

	private static String signed(double amount) {
		return (amount > 0.0 ? "+" : "") + coins(amount);
	}

	private static int profitColor(double amount) {
		return amount > 0.0 ? GOLD : amount < 0.0 ? Theme.DANGER : Theme.TEXT_MUTED;
	}

	/** The recipes added up, made again once a second while a page shows them. */
	private static List<ForgeProfit.Result> ranking = List.of();
	private static ForgeProfit.Settings rankedFor;
	private static ForgeProfit.Sort rankedBy;
	private static long rankedAt;
	/** Prices for the automated client test; null for the live ones. */
	private static ForgeProfit.Market testMarket;

	/** Where the Forge's pages take their prices from. */
	static ForgeProfit.Market market() {
		return testMarket != null ? testMarket : ForgeProfit.LIVE;
	}

	static void useMarket(ForgeProfit.Market market) {
		testMarket = market;
		rankedAt = 0L;
	}

	static List<ForgeProfit.Result> ranking() {
		ForgeProfit.Settings settings = ForgeProfit.Settings.current();
		ForgeProfit.Sort sort = ForgeProfit.Sort.of(RngConfig.get().forgeSort);
		long now = System.currentTimeMillis();
		if (now - rankedAt > 1000L || !settings.equals(rankedFor) || sort != rankedBy) {
			ranking = ForgeProfit.ranking(settings, sort, market());
			rankedFor = settings;
			rankedBy = sort;
			rankedAt = now;
		}
		return ranking;
	}

	private static ForgeProfit.Result result(String item) {
		ForgeRecipes.Recipe recipe = ForgeRecipes.find(item);
		if (recipe != null) {
			for (ForgeProfit.Result result : ranking()) {
				if (result.recipe() == recipe) {
					return result;
				}
			}
		}
		return null;
	}

	/** Whether the player's settings let a recipe into the list. */
	private static boolean fits(ForgeProfit.Result result, RngConfig config) {
		int tier = config.forgeHotmValue();
		return (tier == 0 || result.recipe().hotm() <= tier) && (config.forgeShort || !ForgeProfit.isShort(result.recipe()))
				&& (config.forgeRare || result.perDay() < 0.0 || result.perDay() >= 1.0);
	}

	/** Whether there is a price, but not yet how often it sells. */
	private static boolean unsure(ForgeProfit.Result result) {
		return result.state() == ForgeProfit.State.KNOWN && result.perDay() < 0.0;
	}

	/**
	 * The best recipe for a free slot, or null while no price is known. How often it sells must be known too. Without a
	 * tier in the settings the slots tell it: every tier up to the seventh brings one.
	 */
	private static ForgeProfit.Result best() {
		RngConfig config = RngConfig.get();
		int slots = ForgeState.unlocked();
		int tier = config.forgeHotmValue() == 0 && slots >= 2 && slots < 7 ? slots : 10;
		ForgeProfit.Result best = null;
		for (ForgeProfit.Result result : ranking()) {
			if (result.state() == ForgeProfit.State.KNOWN && !ForgeProfit.isShort(result.recipe()) && fits(result, config) && result.perHour() > 0.0
					&& result.perDay() >= 0.0 && result.recipe().hotm() <= tier
					&& (best == null || result.perHour() > best.perHour())) {
				best = result;
			}
		}
		return best;
	}

	// ----- What is forged now -----

	/** One line per slot: the item, how far it is, how long it still takes and when it is done. */
	static final class Running extends Rows.Row {
		private static final int ENTRY = 26;

		Running(String title) {
			super(title, "");
		}

		@Override
		boolean highlights() {
			return false;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			w = width;
			List<ForgeState.Process> processes = ForgeState.processes();
			int height = Rows.PAD_Y * 2 + processes.size() * (ENTRY + 2);
			for (String line : footer(ui.font(), processes)) {
				height += line.isEmpty() ? 0 : LINE + 1;
			}
			return height;
		}

		private List<String> footer(Font font, List<ForgeState.Process> processes) {
			int width = w - 2 * Rows.PAD_X - 9;
			if (!ForgeState.known()) {
				return Rows.wrap(font, tr("rngdropfx.forge.unknown"), width, 8);
			}
			List<String> lines = new ArrayList<>();
			int free = Math.max(0, ForgeState.unlocked() - processes.size());
			double value = 0.0;
			for (ForgeState.Process process : processes) {
				ForgeProfit.Result result = result(process.item);
				value += result == null ? 0.0 : result.sale() - result.fee();
			}
			String used = tr("rngdropfx.forge.used", processes.size(), Math.max(ForgeState.unlocked(), processes.size()));
			lines.add(value > 0.0 ? used + " · " + tr("rngdropfx.forge.value", coins(value)) : used);
			if (free > 0) {
				ForgeProfit.Result best = best();
				if (best != null) {
					lines.addAll(Rows.wrap(font, tr("rngdropfx.forge.free", free, best.recipe().name(), signed(best.perHour())), width, 4));
				}
			}
			return lines;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			long now = System.currentTimeMillis();
			int left = x + Rows.PAD_X;
			int right = x + w - Rows.PAD_X;
			int top = y + Rows.PAD_Y;
			List<ForgeState.Process> processes = ForgeState.processes();
			for (ForgeState.Process process : processes) {
				drawProcess(graphics, font, ui, process, left, top, right, now);
				top += ENTRY + 2;
			}
			boolean first = true;
			for (String line : footer(font, processes)) {
				if (first) {
					UiDraw.circle(graphics, left + 2.5F, top + 4.5F, 2.5F, Theme.argb(1.0F, ForgeState.known() ? ui.palette().accent() : Theme.WARNING));
				}
				UiDraw.text(graphics, font, line, left + 9, top + 1, Theme.argb(1.0F, first ? Theme.TEXT_SUB : Theme.TEXT_MUTED));
				first = false;
				top += LINE + 1;
			}
		}

		private static void drawProcess(GuiGraphicsExtractor graphics, Font font, RngMenuScreen ui, ForgeState.Process process, int left, int top, int right,
				long now) {
			boolean ready = process.ready(now);
			int color = ready ? Theme.SUCCESS : ForgeReminder.COLOR;
			UiDraw.panel(graphics, left, top, right, top + ENTRY, 5, Theme.argb(1.0F, Theme.mix(Theme.TILE, color, ready ? 0.14F : 0.05F)),
					Theme.argb(1.0F, Theme.mix(Theme.LINE, color, ready ? 0.55F : 0.25F)));
			ItemImages.draw(graphics, process.item, ForgeReminder.fallback(), left + 14.0F, top + 13.0F, 18.0F);
			String time = ready ? tr("rngdropfx.forge.ready") : ForgeReminder.left(process.remaining(now));
			String below = ready ? "" : tr("rngdropfx.forge.done_at", ForgeReminder.clock(process.end, now, locale()));
			int timeWidth = Math.max(font.width(time), font.width(below));
			int textLeft = left + 28;
			int textRight = right - 7;
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, process.slot + " · " + process.item, textRight - textLeft - font.width(time) - 8), textLeft, top + 5,
					Theme.argb(1.0F, Theme.TEXT));
			UiDraw.text(graphics, font, time, textRight - font.width(time), top + 5, Theme.argb(1.0F, Theme.mix(color, 0xFFFFFF, 0.25F)));
			int barRight = textRight - (below.isEmpty() ? 0 : timeWidth + 8);
			UiDraw.roundRect(graphics, textLeft, top + 18, barRight, top + 21, 1, Theme.argb(1.0F, Theme.LINE_STRONG));
			int filled = Math.round((barRight - textLeft) * process.progress(now));
			if (filled > 2) {
				UiDraw.roundRect(graphics, textLeft, top + 18, textLeft + filled, top + 21, 1, Theme.argb(1.0F, color));
			}
			if (!below.isEmpty()) {
				UiDraw.text(graphics, font, below, textRight - font.width(below), top + 15, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
		}
	}

	private static Locale locale() {
		return Locale.forLanguageTag(dev.rngdropfx.config.ModTexts.code().replace('_', '-'));
	}

	// ----- What brings the most -----

	/** Every recipe with its profit: a search, chips for order, group and trade, and the list; a click opens the sum. */
	static final class Board extends Rows.Row {
		private static final int CHIP_HEIGHT = 15;
		private static final int CHIP_GAP = 4;
		private static final int SEARCH_HEIGHT = 16;
		private static final int ENTRY = 26;
		private static final int SHORT_LIST = 12;

		private record Chip(int x, int y, int width, String label, int color, boolean on, Runnable action, String key, String tip) {
		}

		private record Hit(int x, int y, int width, int height, Runnable action) {
		}

		private final TextInput search = new TextInput(40, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
		});
		private ForgeRecipes.Group group;
		private String open;
		private boolean everything;
		private final List<Chip> chips = new ArrayList<>();
		private final List<Hit> hits = new ArrayList<>();
		private final Map<String, Float> hovers = new HashMap<>();
		private int searchTextLeft;

		Board(String title) {
			super(title, "");
		}

		@Override
		String searchText() {
			return super.searchText() + " forge profit coins " + tr("rngdropfx.forge.search_words");
		}

		@Override
		boolean highlights() {
			return false;
		}

		@Override
		TextInput input() {
			return search;
		}

		/** For the automated client test: searches and opens a recipe. */
		void show(String text, String openName) {
			search.setValue(text == null ? "" : text);
			ForgeRecipes.Recipe recipe = openName == null ? null : ForgeRecipes.find(openName);
			open = recipe == null ? null : recipe.id();
		}

		/** The recipes that fit the search and the chips, best first. A search looks through all of them. */
		List<ForgeProfit.Result> shown() {
			RngConfig config = RngConfig.get();
			String text = search.value().trim().toLowerCase(Locale.ROOT);
			List<ForgeProfit.Result> list = new ArrayList<>();
			for (ForgeProfit.Result result : ranking()) {
				if (group != null && result.recipe().group() != group) {
					continue;
				}
				if (text.isEmpty() ? fits(result, config) : result.recipe().name().toLowerCase(Locale.ROOT).contains(text)) {
					list.add(result);
				}
			}
			if (ForgeProfit.Sort.of(config.forgeSort) == ForgeProfit.Sort.HOUR) {
				// Until it is known how often it sells, a profit per hour is only a guess: those wait below the others.
				list.sort(java.util.Comparator.comparing(ForgePanel::unsure));
			}
			return list;
		}

		private int lay(Font font, int left, int top, int right) {
			RngConfig c = RngConfig.get();
			chips.clear();
			int[] cursor = {left, top};
			ForgeProfit.Sort sort = ForgeProfit.Sort.of(c.forgeSort);
			for (ForgeProfit.Sort value : ForgeProfit.Sort.values()) {
				add(font, cursor, left, right, tr(value.translationKey()), GOLD, sort == value, () -> c.forgeSort = value.name(), "sort:" + value,
						tr(value.translationKey() + ".tip"));
			}
			line(cursor, left);
			add(font, cursor, left, right, tr(c.forgeBuyOrders ? "rngdropfx.forge.buy_order" : "rngdropfx.forge.buy_now"), 0x6C8CFF, true,
					() -> c.forgeBuyOrders = !c.forgeBuyOrders, "buy", tr("rngdropfx.forge.buy.tip"));
			add(font, cursor, left, right, tr(c.forgeInstaSell ? "rngdropfx.forge.sell_now" : "rngdropfx.forge.sell_order"), 0x79D65A, true,
					() -> c.forgeInstaSell = !c.forgeInstaSell, "sell", tr("rngdropfx.forge.sell.tip"));
			add(font, cursor, left, right, tr("rngdropfx.forge.short"), 0x22D3EE, c.forgeShort, () -> c.forgeShort = !c.forgeShort, "short",
					tr("rngdropfx.forge.short.tip"));
			add(font, cursor, left, right, tr("rngdropfx.forge.rare"), 0xFF6BB5, c.forgeRare, () -> c.forgeRare = !c.forgeRare, "rare",
					tr("rngdropfx.forge.rare.tip"));
			line(cursor, left);
			add(font, cursor, left, right, tr("rngdropfx.forge.group.all"), 0xC8CEDC, group == null, () -> group = null, "group:all", "");
			for (ForgeRecipes.Group value : ForgeRecipes.Group.values()) {
				add(font, cursor, left, right, tr(value.translationKey()), ForgeReminder.COLOR, group == value, () -> group = group == value ? null : value,
						"group:" + value, "");
			}
			return cursor[1] + CHIP_HEIGHT - top;
		}

		private void add(Font font, int[] cursor, int left, int right, String label, int color, boolean on, Runnable action, String key, String tip) {
			int width = font.width(label) + 12;
			if (cursor[0] + width > right && cursor[0] > left) {
				line(cursor, left);
			}
			chips.add(new Chip(cursor[0], cursor[1], width, label, color, on, action, key, tip));
			cursor[0] += width + CHIP_GAP;
		}

		private static void line(int[] cursor, int left) {
			if (cursor[0] > left) {
				cursor[0] = left;
				cursor[1] += CHIP_HEIGHT + CHIP_GAP;
			}
		}

		private int entryHeight(Font font, ForgeProfit.Result result, int width) {
			if (!result.recipe().id().equals(open)) {
				return ENTRY;
			}
			int notes = 0;
			for (String note : notes(result)) {
				notes += Rows.wrap(font, note, sumWidth(width), 4).size();
			}
			return ENTRY + 4 + (result.lines().size() + 3 + notes) * LINE + 6 + 20;
		}

		/** How wide the sum of an open recipe is in a page of this width: from its name to the right end. */
		private static int sumWidth(int width) {
			return width - 2 * Rows.PAD_X - 43 - 7;
		}

		/** What stands under the sum of an open recipe: what else it needs, then what limits it or what a click does. */
		private static List<String> notes(ForgeProfit.Result result) {
			String also = result.recipe().alsoNeeds();
			String last = result.state() == ForgeProfit.State.KNOWN && result.limited() ? tr("rngdropfx.forge.limited", amount(result.perDay()))
					: tr("rngdropfx.forge.look_up");
			return also.isEmpty() ? List.of(last) : List.of(tr("rngdropfx.forge.also", also), last);
		}

		private int count(List<ForgeProfit.Result> list) {
			return everything || !search.value().isBlank() ? list.size() : Math.min(SHORT_LIST, list.size());
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			w = width;
			List<ForgeProfit.Result> list = shown();
			int height = Rows.PAD_Y + SEARCH_HEIGHT + 6 + lay(ui.font(), Rows.PAD_X, 0, width - Rows.PAD_X) + 8 + 12;
			for (int i = 0; i < count(list); i++) {
				height += entryHeight(ui.font(), list.get(i), width) + 2;
			}
			if (list.isEmpty()) {
				height += ENTRY;
			}
			if (list.size() > SHORT_LIST && search.value().isBlank()) {
				height += 22;
			}
			return height + Rows.PAD_Y;
		}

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
			searchTextLeft = search.render(graphics, font, palette, ui.dt(), hovered && search.contains(mouseX, mouseY), tr("rngdropfx.forge.search"), "", false,
					true);
			int chipsTop = top + SEARCH_HEIGHT + 6;
			int statusY = chipsTop + lay(font, left, chipsTop, right) + 8;
			for (Chip chip : chips) {
				drawChip(graphics, font, ui, chip, hovered, mouseX, mouseY);
			}
			List<ForgeProfit.Result> list = shown();
			hits.clear();
			status(graphics, font, palette, list, left, statusY);
			int rowY = statusY + 12;
			int shown = count(list);
			for (int i = 0; i < shown; i++) {
				ForgeProfit.Result result = list.get(i);
				int height = entryHeight(font, result, w);
				if (ui.visible(rowY, rowY + height)) {
					drawEntry(graphics, font, ui, result, i + 1, left, rowY, right, height, hovered, mouseX, mouseY);
				}
				String id = result.recipe().id();
				hits.add(new Hit(left, rowY, right - left, ENTRY, () -> open = id.equals(open) ? null : id));
				rowY += height + 2;
			}
			if (list.isEmpty()) {
				UiDraw.text(graphics, font, tr("rngdropfx.forge.none"), left, rowY + 4, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
			if (list.size() > SHORT_LIST && search.value().isBlank()) {
				String label = everything ? tr("rngdropfx.forge.less") : tr("rngdropfx.forge.more", list.size());
				int width = Rows.buttonWidth(font, label);
				int buttonLeft = (left + right - width) / 2;
				boolean over = hovered && inside(mouseX, mouseY, buttonLeft, rowY + 3, width, 16);
				Rows.drawButton(graphics, font, palette, buttonLeft, rowY + 3, width, 16, label, false, hover("more", over, ui));
				hits.add(new Hit(buttonLeft, rowY + 3, width, 16, () -> everything = !everything));
			}
		}

		/** How many recipes are listed, and what is still loading. */
		private void status(GuiGraphicsExtractor graphics, Font font, Theme.Palette palette, List<ForgeProfit.Result> list, int left, int y) {
			int loading = 0;
			for (ForgeProfit.Result result : list) {
				if (result.state() == ForgeProfit.State.LOADING || unsure(result)) {
					loading++;
				}
			}
			boolean offline = !RngConfig.get().internetAccess && testMarket == null;
			String text = offline ? tr("rngdropfx.forge.offline") : loading > 0 ? tr("rngdropfx.forge.loading", list.size() - loading, list.size())
					: list.size() == 1 ? tr("rngdropfx.forge.count_one") : tr("rngdropfx.forge.count", list.size());
			UiDraw.circle(graphics, left + 2.5F, y + 3.5F, 2.5F, Theme.argb(1.0F, offline || loading > 0 ? Theme.WARNING : palette.accent()));
			UiDraw.text(graphics, font, text, left + 9, y, Theme.argb(1.0F, Theme.TEXT_SUB));
		}

		private void drawChip(GuiGraphicsExtractor graphics, Font font, RngMenuScreen ui, Chip chip, boolean hovered, int mouseX, int mouseY) {
			boolean over = hovered && inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT);
			float hover = hover(chip.key(), over, ui);
			int fill = Theme.mix(Theme.TILE, chip.color(), chip.on() ? 0.38F + 0.1F * hover : 0.08F + 0.12F * hover);
			int border = chip.on() ? chip.color() : Theme.mix(Theme.LINE_STRONG, chip.color(), 0.3F + 0.4F * hover);
			UiDraw.panel(graphics, chip.x(), chip.y(), chip.x() + chip.width(), chip.y() + CHIP_HEIGHT, 7, Theme.argb(1.0F, fill), Theme.argb(1.0F, border));
			UiDraw.text(graphics, font, chip.label(), chip.x() + 6, chip.y() + 4,
					Theme.argb(1.0F, chip.on() ? 0xFFFFFF : Theme.mix(Theme.TEXT_SUB, chip.color(), 0.45F)));
			if (over && !chip.tip().isEmpty()) {
				List<Component> lines = new ArrayList<>();
				for (String line : Rows.wrap(font, chip.tip(), 220, 6)) {
					lines.add(Component.literal(line).withColor(Theme.TEXT_SUB));
				}
				ui.tooltipLines(lines, mouseX, mouseY);
			}
		}

		private void drawEntry(GuiGraphicsExtractor graphics, Font font, RngMenuScreen ui, ForgeProfit.Result result, int rank, int left, int top, int right,
				int height, boolean hovered, int mouseX, int mouseY) {
			ForgeRecipes.Recipe recipe = result.recipe();
			boolean isOpen = recipe.id().equals(open);
			float hover = hover("entry:" + recipe.id(), hovered && inside(mouseX, mouseY, left, top, right - left, ENTRY), ui);
			int color = ForgeReminder.COLOR;
			UiDraw.panel(graphics, left, top, right, top + height, 5, Theme.argb(1.0F, Theme.mix(Theme.TILE, color, isOpen ? 0.09F : 0.02F + 0.06F * hover)),
					Theme.argb(1.0F, Theme.mix(Theme.LINE, color, isOpen ? 0.6F : 0.12F + 0.35F * hover)));
			boolean known = result.state() == ForgeProfit.State.KNOWN;
			String number = known && !unsure(result) ? rank + "." : "–";
			UiDraw.text(graphics, font, number, left + 18 - font.width(number), top + 9, Theme.argb(1.0F, rank <= 3 && known ? GOLD : Theme.TEXT_FAINT));
			ItemImages.draw(graphics, recipe.name(), ForgeReminder.fallback(), left + 31.0F, top + 13.0F, 16.0F);
			int textLeft = left + 43;
			int textRight = right - 7;
			String main;
			String side;
			int mainColor = Theme.TEXT_MUTED;
			if (known) {
				ForgeProfit.Sort sort = ForgeProfit.Sort.of(RngConfig.get().forgeSort);
				String hour = tr("rngdropfx.forge.per_hour", signed(result.perHour()));
				main = sort == ForgeProfit.Sort.HOUR ? hour : sort == ForgeProfit.Sort.PROFIT ? signed(result.profit())
						: String.format(locale(), "%+.0f %%", result.ratio() * 100.0);
				side = sort == ForgeProfit.Sort.HOUR ? tr("rngdropfx.forge.profit_short", signed(result.profit())) : hour;
				mainColor = profitColor(result.profit());
			} else {
				main = tr(result.state() == ForgeProfit.State.LOADING ? "rngdropfx.forge.state.loading"
						: result.state() == ForgeProfit.State.UNSELLABLE ? "rngdropfx.forge.state.unsellable" : "rngdropfx.forge.state.no_price");
				side = "";
			}
			UiDraw.text(graphics, font, main, textRight - font.width(main), top + (side.isEmpty() ? 9 : 4), Theme.argb(1.0F, mainColor));
			UiDraw.text(graphics, font, side, textRight - font.width(side), top + 14, Theme.argb(1.0F, Theme.TEXT_MUTED));
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, recipe.name(), textRight - textLeft - font.width(main) - 8), textLeft, top + 4,
					Theme.argb(1.0F, Theme.TEXT));
			List<String> facts = facts(result);
			int room = textRight - textLeft - font.width(side) - 8;
			int fits = 0;
			while (fits < facts.size() - 1 && font.width(facts.get(fits)) > room) {
				fits++;
			}
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, facts.get(fits), room), textLeft, top + 14, Theme.argb(1.0F, Theme.TEXT_MUTED));
			if (fits > 0 && hovered && inside(mouseX, mouseY, left, top, right - left, ENTRY)) {
				ui.tooltipLines(List.of(Component.literal(recipe.name()).withColor(Theme.TEXT), Component.literal(facts.getFirst()).withColor(Theme.TEXT_SUB)),
						mouseX, mouseY);
			}
			if (isOpen) {
				drawSum(graphics, font, ui, result, textLeft, top + ENTRY + 2, textRight, hovered, mouseX, mouseY);
			}
		}

		/** Time, tier and sales of a recipe, from the longest way to say it to the shortest: no number is ever cut in half. */
		private static List<String> facts(ForgeProfit.Result result) {
			String time = ForgeReminder.length(result.millis());
			String base = time + " · " + tr("rngdropfx.forge.hotm", result.recipe().hotm());
			if (result.perDay() >= 0.0) {
				String sales = amount(result.perDay());
				return List.of(base + " · " + tr("rngdropfx.forge.per_day", sales), base + " · " + tr("rngdropfx.forge.per_day_short", sales), base, time);
			}
			return unsure(result) ? List.of(base + " · " + tr("rngdropfx.forge.sales_unknown"), base, time) : List.of(base, time);
		}

		/** The materials with their prices, then the sale, the fee and what is left. */
		private void drawSum(GuiGraphicsExtractor graphics, Font font, RngMenuScreen ui, ForgeProfit.Result result, int left, int top, int right,
				boolean hovered, int mouseX, int mouseY) {
			Paint.fill(graphics, left, top - 1, right, top, Theme.argb(1.0F, Theme.LINE_STRONG));
			int y = top + 3;
			for (ForgeProfit.Line line : result.lines()) {
				boolean coins = line.need().id().equals(ForgeRecipes.COINS);
				String name = coins ? tr("rngdropfx.forge.coins") : line.need().count() + "× " + line.need().name();
				String price = line.own() ? tr("rngdropfx.forge.own") : line.loading() ? "…" : line.each() <= 0.0 ? tr("rngdropfx.forge.state.no_price")
						: "-" + coins(line.total());
				boolean over = !coins && !line.own() && hovered && inside(mouseX, mouseY, left, y - 1, right - left, LINE);
				boolean whole = row(graphics, font, name, price, left, right, y, over ? Theme.TEXT : Theme.TEXT_SUB, line.own() ? Theme.INFO : Theme.TEXT_SUB);
				if (over && !whole) {
					ui.tooltip(Component.literal(name), mouseX, mouseY);
				}
				if (!coins && !line.own()) {
					hits.add(new Hit(left, y - 1, right - left, LINE, () -> lookUp(line.need().id(), line.need().name())));
				}
				y += LINE;
			}
			y += 2;
			boolean known = result.state() == ForgeProfit.State.KNOWN;
			String market = tr(result.bazaar() ? RngConfig.get().forgeInstaSell ? "rngdropfx.forge.sale.now" : "rngdropfx.forge.sale.order" : "rngdropfx.forge.sale.bin");
			boolean over = result.sale() > 0.0 && hovered && inside(mouseX, mouseY, left, y - 1, right - left, LINE);
			boolean whole = row(graphics, font, market, result.sale() > 0.0 ? "+" + coins(result.sale()) : "–", left, right, y,
					over ? Theme.TEXT : Theme.TEXT_SUB, Theme.TEXT_SUB);
			if (over && !whole) {
				ui.tooltip(Component.literal(market), mouseX, mouseY);
			}
			if (result.sale() > 0.0) {
				hits.add(new Hit(left, y - 1, right - left, LINE, () -> lookUp(result.recipe().id(), result.recipe().name())));
			}
			y += LINE;
			row(graphics, font, tr("rngdropfx.forge.fee"), result.fee() > 0.0 ? "-" + coins(result.fee()) : "–", left, right, y, Theme.TEXT_SUB, Theme.TEXT_SUB);
			y += LINE;
			row(graphics, font, tr("rngdropfx.forge.profit"), known ? signed(result.profit()) : "–", left, right, y, Theme.TEXT,
					known ? profitColor(result.profit()) : Theme.TEXT_MUTED);
			y += LINE;
			List<String> notes = notes(result);
			for (int i = 0; i < notes.size(); i++) {
				int color = Theme.argb(1.0F, i < notes.size() - 1 ? Theme.INFO : Theme.TEXT_FAINT);
				for (String line : Rows.wrap(font, notes.get(i), right - left, 4)) {
					UiDraw.text(graphics, font, line, left, y, color);
					y += LINE;
				}
			}
			String label = tr("rngdropfx.forge.plan_it");
			int width = Rows.buttonWidth(font, label);
			boolean on = hovered && inside(mouseX, mouseY, left, y + 3, width, 16);
			Rows.drawButton(graphics, font, ui.palette(), left, y + 3, width, 16, label, true, hover("plan", on, ui));
			hits.add(new Hit(left, y + 3, width, 16, () -> {
				dev.rngdropfx.forge.ForgePlans.open(result.recipe());
				ui.changed();
				ui.openTab("forge_plan");
			}));
		}

		/** One line of the sum; returns whether its name is shown whole. */
		private static boolean row(GuiGraphicsExtractor graphics, Font font, String name, String value, int left, int right, int y, int nameColor,
				int valueColor) {
			int room = right - left - font.width(value) - 8;
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, room), left, y, Theme.argb(1.0F, nameColor));
			UiDraw.text(graphics, font, value, right - font.width(value), y, Theme.argb(1.0F, valueColor));
			return font.width(name) <= room;
		}

		private static String amount(double perDay) {
			return perDay >= 1000.0 ? coins(perDay) : perDay >= 10.0 ? String.valueOf(Math.round(perDay)) : String.format(locale(), "%.1f", perDay);
		}

		/** Opens an item on its market: one command per click, as if typed. */
		static void lookUp(String id, String name) {
			boolean bazaar = dev.rngdropfx.items.ItemPrices.bazaarQuote(id).known();
			CommandKeys.send(Minecraft.getInstance(), (bazaar ? "bz " : "ahs ") + name);
		}

		private float hover(String key, boolean over, RngMenuScreen ui) {
			float value = UiDraw.approach(hovers.getOrDefault(key, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
			hovers.put(key, value);
			return value;
		}

		private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
			return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return search.contains(mouseX, mouseY) || chips.stream().anyMatch(chip -> inside(mouseX, mouseY, chip.x(), chip.y(), chip.width(), CHIP_HEIGHT))
					|| hits.stream().anyMatch(hit -> inside(mouseX, mouseY, hit.x(), hit.y(), hit.width(), hit.height()));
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
					ui.changed();
					ui.clickSound(chip.on() ? 0.9F : 1.2F);
					return true;
				}
			}
			for (Hit hit : List.copyOf(hits)) {
				if (inside(mouseX, mouseY, hit.x(), hit.y(), hit.width(), hit.height())) {
					hit.action().run();
					ui.clickSound(1.1F);
					return true;
				}
			}
			return false;
		}
	}
}
