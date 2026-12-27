package dev.rngdropfx.profit;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.DrawList;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A tracker drawn as a table, for the HUD panel and the menu: a header with its name, its clock and the time
 * of day; for a tracker that counts runs, bosses or chests how many and the average one; every item with its count, its worth and
 * where the price comes from (BIN: lowest Buy It Now, MOT: the Motes Grubber, SO: the Bazaar's sell order, IS: instant sell); then the
 * totals per market, the coins and the profit with the profit per hour; in the Rift the Motes.
 */
public final class ProfitTable {
	public static final int LINE = 10;
	private static final int HEADER = 16;
	/** The colour of the Rift's Motes. */
	public static final int MOTES_COLOR = 0xFF8AF0;
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

	private ProfitTable() {
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	/** How tall the table is with this many item lines at most. */
	public static int height(ProfitSession session, TrackerId tracker, int maxRows, boolean extra) {
		int rows = Math.min(maxRows, session.items.size());
		int height = 4 + HEADER + 2;
		if (tracker != null && tracker.countsRuns()) {
			height += LINE;
		}
		if (extra) {
			height += LINE;
		}
		if (rift(session)) {
			height += LINE;
		}
		height += Math.max(1, rows) * LINE;
		if (session.items.size() > maxRows) {
			height += LINE;
		}
		return height + 4 + LINE + 13 + 4;
	}

	/** Whether the table has a line for Motes. */
	private static boolean rift(ProfitSession session) {
		return session.inRift() || session.motes > 0;
	}

	/** Elapsed time as "1:02:03" or "4:05". */
	public static String duration(long ms) {
		long seconds = Math.max(0L, ms / 1000L);
		long hours = seconds / 3600L;
		long minutes = (seconds % 3600L) / 60L;
		long rest = seconds % 60L;
		return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
				: String.format(Locale.ROOT, "%d:%02d", minutes, rest);
	}

	/** How long a table laid out once is drawn again before it is made anew. */
	private static final long KEEP_NANOS = 200_000_000L;
	private static final Map<ProfitSession, View> VIEWS = new IdentityHashMap<>();

	/** A table as it was laid out, and what for. */
	private record View(DrawList list, int height, TrackerId tracker, String title, boolean running, int width, int maxRows, boolean instaSell, String extra, int items, long madeAt) {
		boolean fits(ProfitSession session, TrackerId tracker, String title, boolean running, int width, int maxRows, boolean instaSell, String extra, long now) {
			return now - madeAt < KEEP_NANOS && items == session.items.size() && java.util.Objects.equals(this.tracker, tracker) && this.title.equals(title) && this.running == running && this.width == width
					&& this.maxRows == maxRows && this.instaSell == instaSell && this.extra.equals(extra);
		}
	}

	/**
	 * Draws the table with its top left corner at ({@code x}, {@code y}), {@code width} wide. Prices, times and
	 * texts are worked out five times a second, not for every frame.
	 *
	 * @param title   the name to show; empty for the tracker's name
	 * @param running whether its clock runs now (a pause sign otherwise)
	 * @param extra   one more line, about the run you are on; empty for none
	 * @return the height drawn
	 */
	public static int draw(GuiGraphicsExtractor graphics, Font font, ProfitSession session, TrackerId tracker, String title, boolean running, int x,
			int y, int width, int maxRows, boolean instaSell, String extra, float alpha) {
		View view = VIEWS.get(session);
		if (view == null || !view.fits(session, tracker, title, running, width, maxRows, instaSell, extra, System.nanoTime())) {
			if (VIEWS.size() > 32) {
				VIEWS.clear();
			}
			view = layOut(font, session, tracker, title, running, width, maxRows, instaSell, extra);
			VIEWS.put(session, view);
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		view.list.draw(graphics, font, alpha);
		graphics.pose().popMatrix();
		return view.height;
	}

	private static View layOut(Font font, ProfitSession session, TrackerId tracker, String title, boolean running, int width, int maxRows,
			boolean instaSell, String extra) {
		DrawList list = new DrawList();
		ProfitValues.Valuation valuation = ProfitValues.of(session, instaSell);
		int accent = tracker != null ? tracker.color() : Theme.accent();
		int cursor = 4;
		// Header: icon, name, the tracker's clock and the time of day.
		ItemStack icon = Stacks.of(tracker != null ? tracker.icon() : Items.GOLD_INGOT);
		list.item(icon, 5.0F, cursor + 1.0F, 0.75F);
		String name = !title.isBlank() ? title : tracker != null ? tracker.title() : tr("rngdropfx.profit.custom");
		String clock = (running ? "▶ " : "❚❚ ") + duration(session.activeMs);
		String time = CLOCK.format(LocalTime.now());
		int right = width - 6;
		int timeWidth = font.width(time);
		int clockWidth = font.width(clock);
		list.text(time, right - timeWidth, cursor + 3, Theme.TEXT_MUTED);
		list.text(clock, right - timeWidth - 8 - clockWidth, cursor + 3,
				running ? Theme.SUCCESS : Theme.WARNING);
		// Bold is a pixel wider per letter than the plain text ellipsize measures.
		int room = width - 30 - timeWidth - clockWidth - 12;
		String shown = UiDraw.ellipsize(font, name, room);
		while (shown.length() > 1 && font.width(Component.literal(shown).withStyle(ChatFormatting.BOLD)) > room) {
			shown = UiDraw.ellipsize(font, name, room - (font.width(Component.literal(shown).withStyle(ChatFormatting.BOLD)) - room) - 2);
			room -= 2;
		}
		Component bold = Component.literal(shown).withStyle(ChatFormatting.BOLD);
		list.text(bold, 19, cursor + 3, Theme.mix(Theme.TEXT, accent, 0.3F), false);
		cursor += HEADER;
		list.bar(5, cursor, width - 5, cursor + 1, Theme.mix(Theme.LINE, accent, 0.4F), 0.6F);
		cursor += 2;

		if (tracker != null && tracker.countsRuns()) {
			String kind = switch (tracker.activity()) {
				case SLAYER -> "bosses";
				case DUNGEON, KUUDRA -> "chests";
				default -> "runs";
			};
			String runs = session.runs == 0 ? tr("rngdropfx.profit.no_" + kind)
					: tr("rngdropfx.profit." + kind, session.runs, duration(session.activeMs / Math.max(1, session.runs)),
							coins(valuation.total() / Math.max(1, session.runs)));
			list.text(UiDraw.ellipsize(font, runs, width - 12), 6, cursor + 1, Theme.TEXT_SUB);
			cursor += LINE;
		}
		if (!extra.isEmpty()) {
			list.text(UiDraw.ellipsize(font, extra, width - 12), 6, cursor + 1, Theme.mix(Theme.TEXT_SUB, accent, 0.5F));
			cursor += LINE;
		}

		// The items, the most worth first.
		if (valuation.rows().isEmpty()) {
			list.text(tr("rngdropfx.profit.empty"), 6, cursor + 1, Theme.TEXT_FAINT);
			cursor += LINE;
		}
		int countWidth = 0;
		for (int i = 0; i < Math.min(maxRows, valuation.rows().size()); i++) {
			countWidth = Math.max(countWidth, font.width(count(valuation.rows().get(i).count()) + "×"));
		}
		for (int i = 0; i < Math.min(maxRows, valuation.rows().size()); i++) {
			ProfitValues.Row row = valuation.rows().get(i);
			String amount = count(row.count()) + "×";
			list.text(amount, 6 + countWidth - font.width(amount), cursor + 1, Theme.TEXT_MUTED);
			String tag = tag(row, instaSell);
			String value = row.each() > 0 ? coins(row.value()) : row.loading() ? "…" : "–";
			int tagWidth = font.width(session.inRift() ? "MOT" : "BIN");
			int valueWidth = font.width(value);
			list.text(tag, right - font.width(tag), cursor + 1, tagColor(row));
			list.text(value, right - tagWidth - 4 - valueWidth, cursor + 1,
					row.each() > 0 ? Theme.TEXT : Theme.TEXT_FAINT);
			int nameRoom = width - 12 - countWidth - 4 - tagWidth - 4 - valueWidth - 6;
			list.text(UiDraw.ellipsize(font, row.name(), nameRoom), 6 + countWidth + 4, cursor + 1,
					Theme.TEXT_SUB);
			cursor += LINE;
		}
		if (valuation.rows().size() > maxRows) {
			list.text(tr("rngdropfx.profit.more", valuation.rows().size() - maxRows), 6, cursor + 1,
					Theme.TEXT_FAINT);
			cursor += LINE;
		}

		// Totals per market, then the profit.
		cursor += 2;
		list.bar(5, cursor, width - 5, cursor + 1, Theme.LINE, 0.6F);
		cursor += 2;
		List<String> markets = new ArrayList<>();
		if (valuation.binTotal() > 0) {
			markets.add(tr("rngdropfx.profit.bin_total", coins(valuation.binTotal())));
		}
		if (valuation.bazaarTotal() > 0 || valuation.binTotal() == 0 && valuation.coins() == 0 && valuation.costs() == 0 && !rift(session)) {
			markets.add(tr(instaSell ? "rngdropfx.profit.insta_total" : "rngdropfx.profit.order_total", coins(valuation.bazaarTotal())));
		}
		if (valuation.coins() > 0) {
			markets.add(tr("rngdropfx.profit.coins_total", coins(valuation.coins())));
		}
		if (valuation.costs() > 0) {
			markets.add(tr("rngdropfx.profit.costs_total", coins(-valuation.costs())));
		}
		// In the Rift there is often nothing but Motes, which have a line of their own.
		String marketLine = markets.isEmpty() ? tr("rngdropfx.profit.coins_total", coins(0L)) : String.join("  ·  ", markets);
		list.text(UiDraw.ellipsize(font, marketLine, width - 12), 6, cursor + 1, Theme.TEXT_MUTED);
		cursor += LINE;
		if (rift(session)) {
			// Motes are no coins: they stand on a line of their own.
			list.text(tr("rngdropfx.profit.motes", coins(valuation.motes())), 6, cursor + 1, MOTES_COLOR);
			String motesHour = valuation.motesPerHour() > 0 ? tr("rngdropfx.profit.per_hour", coins(valuation.motesPerHour())) : "";
			list.text(motesHour, right - font.width(motesHour), cursor + 1, MOTES_COLOR);
			cursor += LINE;
		}
		String total = tr("rngdropfx.profit.total", coins(valuation.total()));
		Component totalText = Component.literal(total).withStyle(ChatFormatting.BOLD);
		list.text(totalText, 6, cursor + 2, valuation.total() < 0 ? Theme.DANGER : 0xFFD45A, false);
		String hour = valuation.perHour() > 0 ? tr("rngdropfx.profit.per_hour", coins(valuation.perHour())) : "";
		list.text(hour, right - font.width(hour), cursor + 2, Theme.SUCCESS);
		cursor += 13;
		return new View(list, cursor + 4, tracker, title, running, width, maxRows, instaSell, extra, session.items.size(), System.nanoTime());
	}

	/** Coins as "12.5M". */
	public static String coins(long coins) {
		return dev.rngdropfx.fx.PriceTag.coins(coins);
	}

	/** An amount of items: 4800, 768k. */
	public static String count(long count) {
		return count >= 10_000 ? coins(count) : String.valueOf(count);
	}

	private static String tag(ProfitValues.Row row, boolean instaSell) {
		if (row.motes()) {
			return "MOT";
		}
		if (row.market() == ItemPrices.Market.AUCTION) {
			return "BIN";
		}
		if (row.market() == ItemPrices.Market.BAZAAR) {
			return instaSell ? "IS" : "SO";
		}
		return "";
	}

	private static int tagColor(ProfitValues.Row row) {
		return row.motes() ? MOTES_COLOR : row.market() == ItemPrices.Market.AUCTION ? 0xFFB86B : 0x7FE07F;
	}
}
