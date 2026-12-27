package dev.rngdropfx.gui;

import java.util.List;

import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.profit.ProfitArea;
import dev.rngdropfx.profit.ProfitStats;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.profit.TrackerId;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The rows of the statistics page: the period with its sums and where the coins came from, the profit day by day,
 * the ranking of places or activities, the items worth the most, and what was not counted. All of them show the
 * period chosen at the top.
 */
final class ProfitStatsPanel {
	/** Purse, Bazaar and auction: fixed colours, told apart with colour vision deficiencies on the card's dark blue too. */
	private static final int COINS = 0xC98500;
	private static final int BAZAAR = 0x3987E5;
	private static final int AUCTION = 0xD55181;
	private static final int GOLD = 0xFFD45A;
	private static ProfitStats.Period period = ProfitStats.Period.WEEK;
	private static boolean byActivity;

	private ProfitStatsPanel() {
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	private static ProfitStats.Result stats() {
		return ProfitTrackers.stats(period);
	}

	/** Hours and minutes: "12 h 5 min", "7 min". */
	private static String time(long ms) {
		long minutes = ms / 60_000L;
		return minutes >= 60 ? tr("rngdropfx.menu.profit.hours", minutes / 60, minutes % 60) : tr("rngdropfx.menu.profit.minutes", minutes);
	}

	private static String perHour(long coins) {
		return coins == 0L ? "–" : tr("rngdropfx.profit.per_hour", ProfitTable.coins(coins));
	}

	/** Draws a choice as chips from the left; the one under the mouse and the chosen one stand out. */
	private static final class Chips {
		private final int[] left = new int[8];
		private int count;
		private int top;

		int draw(GuiGraphicsExtractor graphics, RngMenuScreen ui, int x, int y, int room, List<String> labels, int chosen, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			count = labels.size();
			top = y;
			// In a narrow page the chips move together.
			int texts = labels.stream().mapToInt(font::width).sum();
			int pad = Math.clamp((room - texts - 4 * (count - 1)) / (2 * count), 3, 8);
			int cursor = x;
			for (int i = 0; i < count; i++) {
				left[i] = cursor;
				int width = font.width(labels.get(i)) + 2 * pad;
				boolean over = hovered && mouseX >= cursor && mouseX < cursor + width && mouseY >= y && mouseY < y + 16;
				int fill = i == chosen ? Theme.mix(ui.palette().strong(), ui.palette().accent(), 0.3F) : over ? Theme.LINE_STRONG : Theme.HOVER;
				UiDraw.roundRect(graphics, cursor, y, cursor + width, y + 16, 8, Theme.argb(1.0F, fill));
				UiDraw.text(graphics, font, labels.get(i), cursor + pad, y + 4, Theme.argb(1.0F, i == chosen ? 0xFFFFFF : Theme.TEXT_SUB));
				cursor += width + 4;
			}
			left[count] = cursor;
			return cursor;
		}

		/** The chip at this point, or -1. */
		int at(double mouseX, double mouseY) {
			if (mouseY < top || mouseY >= top + 16) {
				return -1;
			}
			for (int i = 0; i < count; i++) {
				if (mouseX >= left[i] && mouseX < left[i + 1] - 4) {
					return i;
				}
			}
			return -1;
		}
	}

	// ----- The sums -----

	/** The period to choose, four sums, and a bar that splits the income into purse, Bazaar and auction. */
	static final class Overview extends Rows.Row {
		private static final String[] SUMS = {"profit", "hour", "time", "sessions"};
		private static final String[] SOURCES = {"purse", "bazaar", "auction", "costs"};
		private final Chips chips = new Chips();

		Overview(String title) {
			super(title, tr("rngdropfx.menu.tab.profit_stats.desc"));
		}

		/** Four beside each other, or two and two where a name would be cut. */
		private static int columns(Font font, int width) {
			int room = (width - 2 * Rows.PAD_X - 12) / 4;
			for (int i = 0; i < 4; i++) {
				if (font.width(tr("rngdropfx.menu.profit.sum." + SUMS[i])) + 12 > room || font.width(tr("rngdropfx.menu.profit.from." + SOURCES[i])) + 14 > room) {
					return 2;
				}
			}
			return 4;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 110 + (columns(ui.font(), width) == 2 ? 40 + 24 : 0) + (stats().motes() != 0L ? 14 : 0);
		}

		@Override
		boolean highlights() {
			return false;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			ProfitStats.Result stats = stats();
			int left = x + Rows.PAD_X;
			int right = x + w - Rows.PAD_X;
			List<String> labels = java.util.Arrays.stream(ProfitStats.Period.values()).map(p -> tr(p.translationKey())).toList();
			chips.draw(graphics, ui, left, y + 6, right - left, labels, period.ordinal(), mouseX, mouseY, hovered);

			String[] values = {ProfitTable.coins(stats.total()), ProfitTable.coins(stats.perHour()), time(stats.activeMs()), String.valueOf(stats.sessions())};
			int top = y + 28;
			int columns = columns(font, w);
			int width = (right - left - 4 * (columns - 1)) / columns;
			for (int i = 0; i < 4; i++) {
				int from = left + i % columns * (width + 4);
				int tileTop = top + i / columns * 40;
				UiDraw.tile(graphics, from, tileTop, from + width, tileTop + 36, Theme.argb(1.0F, Theme.TILE), Theme.argb(1.0F, Theme.LINE));
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, tr("rngdropfx.menu.profit.sum." + SUMS[i]), width - 12), from + 6, tileTop + 6,
						Theme.argb(1.0F, Theme.TEXT_MUTED));
				Component bold = Component.literal(values[i]).withStyle(net.minecraft.ChatFormatting.BOLD);
				graphics.text(font, bold, from + 6, tileTop + 20, Theme.argb(1.0F, i == 0 ? stats.total() < 0 ? Theme.DANGER : GOLD : Theme.TEXT), false);
			}

			top += 42 + (columns == 2 ? 40 : 0);
			long income = Math.max(1L, stats.coins() + stats.bazaar() + stats.auction());
			long[] parts = {stats.coins(), stats.bazaar(), stats.auction()};
			int[] colors = {COINS, BAZAAR, AUCTION};
			UiDraw.roundRect(graphics, left, top, right, top + 8, 3, Theme.argb(1.0F, Theme.HOVER));
			float cursor = left;
			for (int i = 0; i < 3; i++) {
				float size = (right - left) * (float) ((double) parts[i] / income);
				if (size >= 3.0F) {
					// Two pixels between the parts.
					UiDraw.roundRect(graphics, Math.round(cursor), top, Math.round(cursor + size) - (cursor + size < right - 1 ? 2 : 0), top + 8, 3,
							Theme.argb(1.0F, colors[i]));
				}
				cursor += size;
			}
			top += 14;
			int column = (right - left) / columns;
			for (int i = 0; i < 4; i++) {
				if (i > 0 && i % columns == 0) {
					top += 24;
				}
				int from = left + i % columns * column;
				boolean cost = i == 3;
				if (!cost) {
					UiDraw.circle(graphics, from + 3.0F, top + 4.0F, 3.0F, Theme.argb(1.0F, colors[i]));
				}
				int textX = cost && columns == 4 ? from : from + 10;
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, tr("rngdropfx.menu.profit.from." + SOURCES[i]), column - 14), textX, top,
						Theme.argb(1.0F, Theme.TEXT_MUTED));
				String value = cost ? ProfitTable.coins(-stats.costs()) : ProfitTable.coins(parts[i]) + "  " + Math.round(100.0 * parts[i] / income) + "%";
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, value, column - 12), textX, top + 11,
						Theme.argb(1.0F, cost && stats.costs() > 0 ? Theme.DANGER : Theme.TEXT));
			}
			if (stats.motes() != 0L) {
				UiDraw.circle(graphics, left + 3.0F, top + 30.0F, 3.0F, Theme.argb(1.0F, ProfitTable.MOTES_COLOR));
				UiDraw.text(graphics, font, tr("rngdropfx.menu.profit.from.motes", ProfitTable.coins(stats.motes())), left + 10, top + 26,
						Theme.argb(1.0F, Theme.TEXT));
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int chip = chips.at(mouseX, mouseY);
			if (chip < 0) {
				return false;
			}
			period = ProfitStats.Period.values()[chip];
			ui.clickSound(1.0F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return chips.at(mouseX, mouseY) >= 0;
		}
	}

	// ----- Day by day -----

	/** The profit of every day (over all time: of every month) as bars from one zero line; the one under the mouse is named. */
	static final class Days extends Rows.Row {
		private static final int PLOT = 70;

		Days(String title) {
			super(title, "");
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 22 + PLOT + 18;
		}

		@Override
		boolean highlights() {
			return false;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			List<ProfitStats.Bar> bars = stats().bars();
			int right = x + w - Rows.PAD_X;
			long high = 0L;
			long low = 0L;
			int best = 0;
			for (int i = 0; i < bars.size(); i++) {
				high = Math.max(high, bars.get(i).total());
				low = Math.min(low, bars.get(i).total());
				if (bars.get(i).total() >= bars.get(best).total()) {
					best = i;
				}
			}
			long step = step(Math.max(high, -low));
			high = (high + step - 1) / step * step;
			low = -((-low + step - 1) / step * step);
			if (high == low) {
				high = step;
			}
			int axis = Math.max(font.width(ProfitTable.coins(high)), low < 0 ? font.width(ProfitTable.coins(low)) : 0) + 6;
			int left = x + Rows.PAD_X + axis;
			int top = y + 22;
			double scale = PLOT / (double) (high - low);
			int zero = top + (int) Math.round(high * scale);
			for (long at = low; at <= high; at += step) {
				int lineY = top + (int) Math.round((high - at) * scale);
				Paint.fill(graphics, left, lineY, right, lineY + 1, Theme.argb(1.0F, at == 0L ? Theme.LINE_STRONG : Theme.LINE));
				String label = at == 0L ? "0" : ProfitTable.coins(at);
				UiDraw.text(graphics, font, label, left - 5 - font.width(label), lineY - 4, Theme.argb(1.0F, Theme.TEXT_FAINT));
			}
			float slot = (right - left) / (float) bars.size();
			int thick = Math.max(3, Math.min(20, Math.round(slot) - 3));
			int over = hovered && mouseX >= left && mouseX < right && mouseY >= top - 4 && mouseY < top + PLOT + 14 ? Math.min(bars.size() - 1, (int) ((mouseX - left) / slot)) : -1;
			int every = Math.max(1, (int) Math.ceil((font.width("30.12.") + 6) / slot));
			for (int i = 0; i < bars.size(); i++) {
				ProfitStats.Bar bar = bars.get(i);
				int middle = Math.round(left + (i + 0.5F) * slot);
				int from = middle - thick / 2;
				int size = (int) Math.round(Math.abs(bar.total()) * scale);
				if (bar.total() != 0L) {
					size = Math.max(2, size);
					int color = bar.total() < 0 ? Theme.DANGER : ui.palette().accent();
					color = Theme.argb(1.0F, over < 0 || over == i ? color : Theme.mix(Theme.PANEL, color, 0.55F));
					int barTop = bar.total() > 0 ? zero - size : zero + 1;
					int radius = Math.min(3, Math.min(size, thick) / 2);
					UiDraw.roundRect(graphics, from, barTop, from + thick, barTop + size, radius, color);
					// Square where it stands on the zero line.
					if (size > radius) {
						Paint.fill(graphics, from, bar.total() > 0 ? zero - radius : zero + 1, from + thick, bar.total() > 0 ? zero : zero + 1 + radius, color);
					}
				}
				if ((bars.size() - 1 - i) % every == 0) {
					int labelX = Math.min(right - font.width(bar.label()), middle - font.width(bar.label()) / 2);
					UiDraw.text(graphics, font, bar.label(), labelX, top + PLOT + 6, Theme.argb(1.0F, over == i ? Theme.TEXT : Theme.TEXT_FAINT));
				}
			}
			// What is under the mouse, else the best day.
			ProfitStats.Bar named = bars.get(over >= 0 ? over : best);
			String text = named.total() == 0L && over < 0 ? tr("rngdropfx.menu.profit.days.none")
					: tr(over >= 0 ? "rngdropfx.menu.profit.days.one" : period == ProfitStats.Period.ALL ? "rngdropfx.menu.profit.days.best_month"
							: "rngdropfx.menu.profit.days.best", named.label(), ProfitTable.coins(named.total()));
			UiDraw.text(graphics, font, text, x + Rows.PAD_X, y + 6, Theme.argb(1.0F, Theme.TEXT_SUB));
		}

		/** A round step that puts two to four lines over this much. */
		static long step(long most) {
			long step = 1L;
			while (true) {
				for (long each : new long[] {step, step * 2, step * 5}) {
					if (most <= each * 3) {
						return each;
					}
				}
				step *= 10L;
			}
		}
	}

	// ----- Where and with what -----

	/** Places or activities, the most coins first: time, coins an hour, profit and share. */
	static final class Ranking extends Rows.Row {
		private static final int LINE = 24;
		private static final int MOST = 14;
		private final Chips chips = new Chips();

		Ranking(String title) {
			super(title, "");
		}

		private static List<ProfitStats.Part> parts() {
			List<ProfitStats.Part> parts = byActivity ? stats().byTracker() : stats().byPlace();
			return parts.size() > MOST ? parts.subList(0, MOST) : parts;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 42 + Math.max(1, parts().size()) * LINE + 2;
		}

		@Override
		boolean highlights() {
			return false;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			int left = x + Rows.PAD_X;
			int right = x + w - Rows.PAD_X;
			chips.draw(graphics, ui, left, y + 6, right - left, List.of(tr("rngdropfx.menu.profit.by_place"), tr("rngdropfx.menu.profit.by_activity")), byActivity ? 1 : 0, mouseX,
					mouseY, hovered);
			List<ProfitStats.Part> parts = parts();
			int cursor = y + 40;
			if (parts.isEmpty()) {
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, tr("rngdropfx.menu.profit.days.none"), right - left), left, cursor, Theme.argb(1.0F, Theme.TEXT_MUTED));
				return;
			}
			int totalRight = right - 34;
			int hourRight = totalRight - 62;
			int timeRight = hourRight - 62;
			int faint = Theme.argb(1.0F, Theme.TEXT_FAINT);
			rightText(graphics, font, tr("rngdropfx.menu.profit.sum.time"), timeRight, y + 29, faint);
			rightText(graphics, font, tr("rngdropfx.menu.profit.sum.hour"), hourRight, y + 29, faint);
			rightText(graphics, font, tr("rngdropfx.menu.profit.sum.profit"), totalRight, y + 29, faint);
			rightText(graphics, font, "%", right, y + 29, faint);
			long most = 1L;
			long all = 0L;
			for (ProfitStats.Part part : byActivity ? stats().byTracker() : stats().byPlace()) {
				most = Math.max(most, part.total());
				all += Math.max(0L, part.total());
			}
			for (ProfitStats.Part part : parts) {
				boolean over = hovered && mouseY >= cursor && mouseY < cursor + LINE;
				if (over) {
					UiDraw.roundRect(graphics, x + 4, cursor, x + w - 4, cursor + LINE - 1, 4, Theme.argb(0.5F, Theme.HOVER));
				}
				TrackerId tracker = byActivity ? TrackerId.parse(part.key()) : null;
				ProfitArea place = byActivity ? null : ProfitArea.parse(part.key());
				ItemStack icon = Stacks.of(tracker != null ? tracker.icon() : place != null ? place.icon() : Items.COMPASS);
				String name = tracker != null ? tracker.title() : place != null ? tr(place.translationKey()) : tr("rngdropfx.menu.profit.elsewhere");
				graphics.item(icon, left, cursor + 3);
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, timeRight - 62 - left - 22), left + 22, cursor + 4, Theme.argb(1.0F, Theme.TEXT));
				int barWidth = timeRight - 62 - left - 22;
				Paint.fill(graphics, left + 22, cursor + 16, left + 22 + barWidth, cursor + 18, Theme.argb(1.0F, Theme.LINE));
				if (part.total() > 0) {
					Paint.fill(graphics, left + 22, cursor + 16, left + 22 + Math.max(1, (int) (barWidth * (double) part.total() / most)), cursor + 18,
							Theme.argb(1.0F, ui.palette().accent()));
				}
				int text = Theme.argb(1.0F, Theme.TEXT_SUB);
				rightText(graphics, font, time(part.activeMs()), timeRight, cursor + 7, text);
				boolean motes = part.motes() != 0L;
				rightText(graphics, font, perHour(part.perHour()), hourRight, cursor + 7, text);
				rightText(graphics, font, ProfitTable.coins(part.total()), totalRight, cursor + (motes ? 2 : 7), Theme.argb(1.0F, part.total() < 0 ? Theme.DANGER : GOLD));
				if (motes) {
					rightText(graphics, font, tr("rngdropfx.profit.motes", ProfitTable.coins(part.motes())), totalRight, cursor + 12,
							Theme.argb(1.0F, ProfitTable.MOTES_COLOR));
				}
				rightText(graphics, font, all <= 0L || part.total() <= 0L ? "–" : Math.round(100.0 * part.total() / all) + "%", right, cursor + 7, text);
				cursor += LINE;
			}
		}

		private static void rightText(GuiGraphicsExtractor graphics, Font font, String text, int right, int y, int color) {
			UiDraw.text(graphics, font, text, right - font.width(text), y, color);
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int chip = chips.at(mouseX, mouseY);
			if (chip < 0) {
				return false;
			}
			byActivity = chip == 1;
			ui.clickSound(1.0F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return chips.at(mouseX, mouseY) >= 0;
		}
	}

	// ----- Items -----

	/** The items that were worth the most in the period. */
	static final class TopItems extends Rows.Row {
		private static final int LINE = 12;

		TopItems(String title) {
			super(title, "");
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 10 + Math.max(1, stats().items().size()) * LINE;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			int right = x + w - Rows.PAD_X;
			int cursor = y + 6;
			List<ProfitStats.Top> items = stats().items();
			if (items.isEmpty()) {
				UiDraw.text(graphics, font, tr("rngdropfx.profit.empty"), x + Rows.PAD_X, cursor, Theme.argb(1.0F, Theme.TEXT_MUTED));
				return;
			}
			for (ProfitStats.Top item : items) {
				String value = ProfitTable.coins(item.value());
				String count = (item.count() >= 10_000 ? ProfitTable.coins(item.count()) : String.valueOf(item.count())) + "×";
				UiDraw.text(graphics, font, count, x + Rows.PAD_X + 40 - font.width(count), cursor, Theme.argb(1.0F, Theme.TEXT_MUTED));
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, item.name(), right - x - Rows.PAD_X - 54 - font.width(value)), x + Rows.PAD_X + 46, cursor,
						Theme.argb(1.0F, Theme.TEXT_SUB));
				UiDraw.text(graphics, font, value, right - font.width(value), cursor, Theme.argb(1.0F, GOLD));
				cursor += LINE;
			}
		}
	}

	// ----- What was not counted -----

	/** What came in lately and was left out, so nothing is missing without a word. */
	static final class LeftOut extends Rows.Row {
		/** Between two entries. */
		private static final int BETWEEN = 2;
		private static final int MOST = 8;

		/** One text per entry, or one for the empty list. */
		private final List<Rows.Paragraph> texts = new java.util.ArrayList<>();

		LeftOut(String title) {
			super(title, "");
		}

		private static String text(ProfitTrackers.Left entry) {
			return ProfitPanel.date(entry.at()) + "  ·  " + (entry.amount() >= 10_000 ? ProfitTable.coins(entry.amount()) : entry.amount())
					+ (entry.why().equals("jump") ? " " : "× ") + entry.what() + "  ·  " + tr("rngdropfx.menu.profit.left." + entry.why());
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			List<ProfitTrackers.Left> left = ProfitTrackers.leftOut();
			int count = Math.max(1, Math.min(MOST, left.size()));
			while (texts.size() > count) {
				texts.remove(texts.size() - 1);
			}
			int height = 10;
			for (int i = 0; i < count; i++) {
				if (i == texts.size()) {
					texts.add(new Rows.Paragraph());
				}
				height += texts.get(i).set(ui.font(), left.isEmpty() ? tr("rngdropfx.menu.profit.left.none") : text(left.get(i)), width - 2 * Rows.PAD_X) + BETWEEN;
			}
			return height;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			height(ui, width);
			return texts.stream().map(Rows.Paragraph::problem).filter(java.util.Objects::nonNull).findFirst().orElse(null);
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int cursor = y + 6;
			int color = Theme.argb(1.0F, ProfitTrackers.leftOut().isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_SUB);
			for (Rows.Paragraph text : texts) {
				cursor = text.draw(graphics, ui.font(), x + Rows.PAD_X, cursor, color) + BETWEEN;
			}
		}
	}
}
