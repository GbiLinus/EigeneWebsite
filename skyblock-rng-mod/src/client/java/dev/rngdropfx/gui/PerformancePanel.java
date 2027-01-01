package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.perf.ModProfiler;
import dev.rngdropfx.perf.ModProfiler.Part;
import dev.rngdropfx.perf.ModProfiler.PartReport;
import dev.rngdropfx.perf.ModProfiler.Report;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The rows of the Performance tab: how much of each frame the mod takes, a graph of the last frames, and
 * every measured part. The numbers are refreshed four times a second so they can be read; the graph moves
 * with every frame.
 */
final class PerformancePanel {
	private static final long REFRESH_NANOS = 250_000_000L;
	private static Report shown;
	private static long shownAt;

	private PerformancePanel() {
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	/** The report, read again at most four times a second. */
	static Report report() {
		long now = System.nanoTime();
		if (shown == null || now - shownAt > REFRESH_NANOS) {
			shown = ModProfiler.report();
			shownAt = now;
		}
		return shown;
	}

	static void reset() {
		ModProfiler.reset();
		shown = null;
	}

	/** Milliseconds as text: two decimals below 10, one above. */
	static String ms(double value) {
		return value < 10.0 ? String.format(Locale.ROOT, "%.2f", value) : String.format(Locale.ROOT, "%.1f", value);
	}

	/** The colour of a part in the table and the legend. */
	static int color(Part part) {
		return switch (part) {
			case ANIMATIONS -> 0xFF5C8A;
			case SIDEBAR -> 0xC77DFF;
			case HOTBAR -> 0x6C8CFF;
			case INVENTORY -> 0x79D65A;
			case STATS -> 0x2EE6CF;
			case PROFIT -> 0xF5C542;
			case PICKAXE -> 0x6FE3F2;
			case PLAN -> 0xFF6BB5;
			case DON -> 0xFF8A3D;
			case FORGE -> 0xFF7A2E;
			case WAYPOINTS -> 0x55C8FF;
			case MENU -> 0xFFC23D;
			case CLIPS -> 0xFF5555;
			case TICK -> 0x9AA3B8;
			case CHAT -> 0x55D7E8;
		};
	}

	/** How much the share of the frame time is felt: 0 hardly, 1 a little, 2 clearly. */
	static int verdict(double share) {
		if (share < 0.02) {
			return 0;
		}
		return share < 0.05 ? 1 : 2;
	}

	// ----- Overview: the big number, the verdict and the frame graph -----

	static final class Overview extends Rows.Row {
		private static final int GRAPH = 56;
		private final Rows.Paragraph game = new Rows.Paragraph();
		/** How far the lines for the game push the graph down. */
		private int more;

		Overview(String title) {
			super(title, "");
		}

		@Override
		boolean highlights() {
			return false;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			Report report = report();
			more = 0;
			if (report.fps() > 0.0) {
				String text = tr("rngdropfx.perf.game", ms(report.frameMs()), String.format(Locale.ROOT, "%.0f", report.fps()), ms(report.modPeakMs()));
				more = Math.max(0, game.set(ui.font(), text, width - 2 * Rows.PAD_X) - Rows.Paragraph.LINE) + (verdictBelow(ui.font(), report, width) ? 18 : 0);
			}
			return Rows.PAD_Y + 20 + 12 + 8 + more + GRAPH + 14 + Rows.PAD_Y;
		}

		private static String value(Report report) {
			return ms(report.modMsPerFrame()) + " ms";
		}

		private static String share(Report report) {
			return tr("rngdropfx.perf.share", String.format(Locale.ROOT, "%.1f %%", report.share() * 100.0));
		}

		private static String verdictText(Report report) {
			int verdict = verdict(report.share());
			return tr("rngdropfx.perf.verdict." + (verdict == 0 ? "low" : verdict == 1 ? "medium" : "high"));
		}

		/** Whether the verdict finds no room to the right of the big number and its share. */
		private static boolean verdictBelow(Font font, Report report, int width) {
			int numbers = Math.round(font.width(value(report)) * 1.75F) + 8 + Math.max(font.width(share(report)), font.width(tr("rngdropfx.perf.per_frame")));
			return numbers + 8 + font.width(verdictText(report)) + 14 > width - 2 * Rows.PAD_X;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			Report report = report();
			int left = x + Rows.PAD_X;
			int right = x + w - Rows.PAD_X;
			int top = y + Rows.PAD_Y;
			int accent = ui.palette().accent();

			if (report.fps() <= 0.0) {
				UiDraw.text(graphics, font, tr("rngdropfx.perf.waiting"), left, top + 6, Theme.argb(1.0F, Theme.TEXT_MUTED));
			} else {
				// The big number: the mod's time per frame.
				String value = value(report);
				graphics.pose().pushMatrix();
				graphics.pose().translate(left, top);
				graphics.pose().scale(1.75F, 1.75F);
				graphics.text(font, value, 0, 0, Theme.argb(1.0F, Theme.TEXT), false);
				graphics.pose().popMatrix();
				int afterValue = left + Math.round(font.width(value) * 1.75F) + 8;
				UiDraw.text(graphics, font, tr("rngdropfx.perf.per_frame"), afterValue, top + 1, Theme.argb(1.0F, Theme.TEXT_SUB));
				UiDraw.text(graphics, font, share(report), afterValue, top + 11, Theme.argb(1.0F, Theme.TEXT_MUTED));

				int verdict = verdict(report.share());
				int verdictColor = verdict == 0 ? Theme.SUCCESS : verdict == 1 ? Theme.WARNING : Theme.DANGER;
				String verdictText = verdictText(report);
				int chipWidth = font.width(verdictText) + 14;
				boolean below = verdictBelow(font, report, w);
				int chipLeft = below ? left : right - chipWidth;
				int chipTop = below ? top + 20 : top + 2;
				UiDraw.panel(graphics, chipLeft, chipTop, chipLeft + chipWidth, chipTop + 14, 7, Theme.argb(1.0F, Theme.mix(Theme.TILE, verdictColor, 0.25F)),
						Theme.argb(1.0F, verdictColor));
				UiDraw.text(graphics, font, verdictText, chipLeft + 7, chipTop + 3, Theme.argb(1.0F, Theme.mix(Theme.TEXT, verdictColor, 0.3F)));

				game.draw(graphics, font, left, below ? top + 40 : top + 22, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}

			// The graph of the last frames: the whole frame faint, the mod's part of it in the page colour.
			int gx1 = left;
			int gx2 = right;
			int gy1 = top + 20 + 12 + 8 + more;
			int gy2 = gy1 + GRAPH;
			UiDraw.panel(graphics, gx1, gy1, gx2, gy2, 4, Theme.argb(1.0F, Theme.BG), Theme.argb(1.0F, Theme.LINE));
			float[][] frames = ModProfiler.frames();
			float[] mod = frames[0];
			float[] frame = frames[1];
			float scale = 16.7F;
			for (float value : frame) {
				scale = Math.max(scale, value);
			}
			scale = Math.min(100.0F, scale * 1.1F);
			int inner = gx2 - gx1 - 4;
			int height = GRAPH - 4;
			int count = mod.length;
			if (count > 0) {
				float step = inner / (float) ModProfiler.ringSize();
				float start = gx2 - 2 - count * step;
				for (int k = 0; k < count; k++) {
					int bx1 = Math.round(start + k * step);
					int bx2 = Math.max(bx1 + 1, Math.round(start + (k + 1) * step));
					int frameHeight = Math.max(1, Math.round(Math.min(1.0F, frame[k] / scale) * height));
					Paint.fill(graphics, bx1, gy2 - 2 - frameHeight, bx2, gy2 - 2, Theme.argb(0.35F, Theme.TEXT_FAINT));
					if (mod[k] > 0.0F) {
						int modHeight = Math.max(1, Math.round(Math.min(1.0F, mod[k] / scale) * height));
						Paint.fill(graphics, bx1, gy2 - 2 - modHeight, bx2, gy2 - 2, Theme.argb(1.0F, accent));
					}
				}
			}
			// Guide lines at 60 and 30 frames per second; a label only where it has room.
			int lastLabel = Integer.MAX_VALUE;
			for (float guide : new float[] {16.7F, 33.3F}) {
				if (guide < scale) {
					int gy = gy2 - 2 - Math.round(guide / scale * height);
					for (int gx = gx1 + 3; gx < gx2 - 3; gx += 4) {
						Paint.fill(graphics, gx, gy, gx + 2, gy + 1, Theme.argb(0.5F, Theme.TEXT_MUTED));
					}
					if (lastLabel - gy >= 10 && gy - 9 > gy1) {
						String label = guide < 20.0F ? "60 FPS" : "30 FPS";
						UiDraw.text(graphics, font, label, gx1 + 4, gy - 9, Theme.argb(0.8F, Theme.TEXT_FAINT));
						lastLabel = gy;
					}
				}
			}
			// The legend.
			int ly = gy2 + 4;
			Paint.fill(graphics, left, ly + 2, left + 6, ly + 8, Theme.argb(1.0F, accent));
			String modLabel = tr("rngdropfx.perf.legend_mod");
			UiDraw.text(graphics, font, modLabel, left + 9, ly + 1, Theme.argb(1.0F, Theme.TEXT_SUB));
			int lx = left + 9 + font.width(modLabel) + 12;
			Paint.fill(graphics, lx, ly + 2, lx + 6, ly + 8, Theme.argb(0.6F, Theme.TEXT_FAINT));
			UiDraw.text(graphics, font, tr("rngdropfx.perf.legend_frame"), lx + 9, ly + 1, Theme.argb(1.0F, Theme.TEXT_SUB));
		}
	}

	// ----- Parts: every measured part, the costliest first -----

	static final class Parts extends Rows.Row {
		/** From the left edge to a part's name: its dot stands before it. */
		private static final int NAME = 9;

		/** Where the columns end and where the bar with a part's share stands, seen from the row's left edge. */
		private record Columns(boolean wide, int calls, int peak, int average, int barLeft, int barRight) {
			/** Narrow windows leave out the share bar and the runs per second, so the names stay readable. */
			static Columns of(int width) {
				boolean wide = width >= 420;
				int right = width - Rows.PAD_X;
				int peak = wide ? right - 50 : right;
				int average = peak - 56;
				int barRight = average - 66;
				int barLeft = wide ? Rows.PAD_X + Math.max(90, Math.min(160, (barRight - Rows.PAD_X) / 2)) : barRight;
				return new Columns(wide, right, peak, average, barLeft, barRight);
			}

			/** How much room a part's name has: up to its bar, its first number or the word that it is not active. */
			int nameRoom(Font font, boolean active, String number) {
				int end = !active ? peak - font.width(tr("rngdropfx.perf.idle")) : wide ? barLeft : average - font.width(number);
				return end - 6 - Rows.PAD_X - NAME;
			}
		}

		private static final int LINE = 13;

		Parts(String title) {
			super(title, "");
		}

		@Override
		boolean highlights() {
			return false;
		}

		@Override
		String searchText() {
			StringBuilder text = new StringBuilder(super.searchText()).append(" fps ms performance leistung");
			for (Part part : Part.values()) {
				text.append(' ').append(tr(part.translationKey()).toLowerCase(Locale.ROOT));
			}
			return text.toString();
		}

		private static List<Part> order(Report report) {
			List<Part> parts = new ArrayList<>(List.of(Part.values()));
			Map<Part, PartReport> numbers = report.parts();
			parts.sort((a, b) -> {
				boolean activeA = numbers.get(a).active();
				boolean activeB = numbers.get(b).active();
				if (activeA != activeB) {
					return activeA ? -1 : 1;
				}
				return Double.compare(numbers.get(b).msPerFrame(), numbers.get(a).msPerFrame());
			});
			return parts;
		}

		private List<String> tip(RngMenuScreen ui, Report report) {
			Part top = order(report).get(0);
			PartReport numbers = report.parts().get(top);
			if (!numbers.active() || report.modMsPerFrame() <= 0.0) {
				return List.of();
			}
			String text = tr("rngdropfx.perf.tip", tr(top.translationKey()), tr(top.hintKey()));
			return Rows.wrap(ui.font(), text, w - 2 * Rows.PAD_X, 8);
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			Columns at = Columns.of(width);
			int room = Math.min(at.nameRoom(ui.font(), true, "99.99 ms"), at.nameRoom(ui.font(), false, ""));
			for (Part part : Part.values()) {
				if (ui.font().width(tr(part.translationKey())) > room) {
					return "the part " + tr(part.translationKey()) + " is cut";
				}
			}
			return null;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			w = width;
			int tipLines = tip(ui, report()).size();
			return Rows.PAD_Y + 12 + Part.values().length * LINE + (tipLines > 0 ? 6 + tipLines * 10 : 0) + Rows.PAD_Y;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			Report report = report();
			Columns at = Columns.of(w);
			boolean wide = at.wide();
			int left = x + Rows.PAD_X;
			int top = y + Rows.PAD_Y;
			int columnCalls = x + at.calls();
			int columnPeak = x + at.peak();
			int columnAverage = x + at.average();
			int barLeft = x + at.barLeft();
			int barRight = x + at.barRight();

			int faint = Theme.argb(1.0F, Theme.TEXT_FAINT);
			UiDraw.text(graphics, font, tr("rngdropfx.perf.col.part"), left, top, faint);
			drawRight(graphics, font, tr("rngdropfx.perf.col.avg"), columnAverage, top, faint);
			drawRight(graphics, font, tr("rngdropfx.perf.col.peak"), columnPeak, top, faint);
			if (wide) {
				drawRight(graphics, font, tr("rngdropfx.perf.col.calls"), columnCalls, top, faint);
			}

			double total = Math.max(1.0E-9, report.modMsPerFrame());
			int rowY = top + 12;
			for (Part part : order(report)) {
				PartReport numbers = report.parts().get(part);
				boolean active = numbers.active();
				int color = color(part);
				UiDraw.circle(graphics, left + 2.5F, rowY + 4.5F, 2.5F, Theme.argb(active ? 1.0F : 0.35F, color));
				String name = tr(part.translationKey());
				int nameColor = active ? Theme.TEXT : Theme.TEXT_FAINT;
				String average = ms(numbers.msPerFrame()) + " ms";
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, at.nameRoom(font, active, average)), left + NAME, rowY + 1, Theme.argb(1.0F, nameColor));
				if (active) {
					if (wide) {
						// The part's share of the mod's time.
						UiDraw.roundRect(graphics, barLeft, rowY + 3, barRight, rowY + 7, 2, Theme.argb(1.0F, Theme.TILE));
						int filled = barLeft + (int) Math.round((barRight - barLeft) * Math.min(1.0, numbers.msPerFrame() / total));
						if (filled > barLeft) {
							UiDraw.roundRect(graphics, barLeft, rowY + 3, Math.max(barLeft + 2, filled), rowY + 7, 2, Theme.argb(1.0F, color));
						}
						drawRight(graphics, font, String.format(Locale.ROOT, "%.0f", numbers.callsPerSecond()), columnCalls, rowY + 1,
								Theme.argb(1.0F, Theme.TEXT_MUTED));
					}
					drawRight(graphics, font, average, columnAverage, rowY + 1, Theme.argb(1.0F, Theme.TEXT_SUB));
					drawRight(graphics, font, ms(numbers.peakMs()) + " ms", columnPeak, rowY + 1, Theme.argb(1.0F, Theme.TEXT_MUTED));
				} else {
					String idle = tr("rngdropfx.perf.idle");
					drawRight(graphics, font, idle, columnPeak, rowY + 1, faint);
				}
				rowY += LINE;
			}
			List<String> tip = tip(ui, report);
			if (!tip.isEmpty()) {
				rowY += 6;
				for (String line : tip) {
					UiDraw.text(graphics, font, line, left, rowY, Theme.argb(1.0F, Theme.mix(Theme.TEXT_SUB, ui.palette().accent(), 0.35F)));
					rowY += 10;
				}
			}
		}

		private static void drawRight(GuiGraphicsExtractor graphics, Font font, String text, int right, int y, int argb) {
			UiDraw.text(graphics, font, text, right - font.width(text), y, argb);
		}
	}
}
