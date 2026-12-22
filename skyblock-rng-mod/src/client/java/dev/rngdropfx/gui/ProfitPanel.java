package dev.rngdropfx.gui;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.profit.ProfitArea;
import dev.rngdropfx.profit.ProfitSession;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.profit.ProfitValues;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The rows of the profit pages: the controls of your own tracker (start, pause, finish, save under a name),
 * the tracker that counts now as a table, every area's tracker with its sessions, and your saved trackers.
 */
final class ProfitPanel {
	private ProfitPanel() {
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM.yy HH:mm", Locale.ROOT);

	static String date(long time) {
		synchronized (DATE) {
			return DATE.format(new Date(time));
		}
	}

	/** A button drawn in a row: where it is and what it does. */
	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean contains(double mouseX, double mouseY) {
			return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		}
	}

	/** Buttons laid out from the right, with their hover animation. */
	private static final class ButtonBar {
		private final List<Hit> hits = new ArrayList<>();
		private final float[] hover = new float[8];

		void clear() {
			hits.clear();
		}

		/** Draws a button ending at {@code right}; returns its left edge. */
		int add(GuiGraphicsExtractor graphics, RngMenuScreen ui, int right, int top, String label, boolean primary, double mouseX, double mouseY,
				boolean hovered, Runnable action) {
			Font font = ui.font();
			int width = Rows.buttonWidth(font, label);
			int left = right - width;
			Hit hit = new Hit(left, top, width, 16, action);
			int index = Math.min(hover.length - 1, hits.size());
			hover[index] = UiDraw.approach(hover[index], hovered && hit.contains(mouseX, mouseY) ? 1.0F : 0.0F, ui.dt(), 16.0F);
			Rows.drawButton(graphics, font, ui.palette(), left, top, width, 16, label, primary, hover[index]);
			hits.add(hit);
			return left;
		}

		boolean click(double mouseX, double mouseY, RngMenuScreen ui) {
			for (Hit hit : hits) {
				if (hit.contains(mouseX, mouseY)) {
					ui.clickSound(1.0F);
					hit.action().run();
					ui.changed();
					return true;
				}
			}
			return false;
		}

		boolean over(double mouseX, double mouseY) {
			for (Hit hit : hits) {
				if (hit.contains(mouseX, mouseY)) {
					return true;
				}
			}
			return false;
		}
	}

	// ----- Your own tracker -----

	/** Start, pause, go on, finish; once finished, a name and save or throw away. */
	static final class Controls extends Rows.Row {
		private final TextInput input = new TextInput(40, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
		});
		private final ButtonBar buttons = new ButtonBar();
		private int textLeft;
		private ProfitSession prefilledFor;
		private String done;

		Controls(String title) {
			super(title, tr("rngdropfx.menu.profit.controls.tip"));
			input.onSubmit = this::submit;
		}

		@Override
		TextInput input() {
			return input;
		}

		private void submit() {
			if (ProfitTrackers.pending() != null) {
				save();
			} else if (ProfitTrackers.custom() == null) {
				ProfitTrackers.start(input.value());
			}
		}

		private void save() {
			ProfitSession saved = ProfitTrackers.savePending(input.value());
			if (saved != null) {
				done = tr("rngdropfx.menu.profit.saved_as", saved.name);
				input.setValue("");
			}
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 56;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			buttons.clear();
			ProfitSession custom = ProfitTrackers.custom();
			ProfitSession pending = ProfitTrackers.pending();
			int right = x + w - Rows.PAD_X;
			int top = y + 6;
			// The buttons for the tracker's state, from the right.
			int left;
			if (pending != null) {
				if (prefilledFor != pending) {
					prefilledFor = pending;
					input.setValue(pending.name);
				}
				left = buttons.add(graphics, ui, right, top, tr("rngdropfx.menu.profit.discard"), false, mouseX, mouseY, hovered,
						ProfitTrackers::discardPending);
				left = buttons.add(graphics, ui, left - 4, top, tr("rngdropfx.menu.profit.save"), true, mouseX, mouseY, hovered, this::save);
			} else if (custom == null) {
				left = buttons.add(graphics, ui, right, top, tr("rngdropfx.menu.profit.start"), true, mouseX, mouseY, hovered,
						() -> {
							done = null;
							ProfitTrackers.start(input.value());
							input.setValue("");
						});
			} else {
				left = buttons.add(graphics, ui, right, top, tr("rngdropfx.menu.profit.finish"), true, mouseX, mouseY, hovered, () -> {
					ProfitTrackers.finish();
					done = null;
				});
				if (ProfitTrackers.customRunning()) {
					left = buttons.add(graphics, ui, left - 4, top, tr("rngdropfx.menu.profit.pause"), false, mouseX, mouseY, hovered, ProfitTrackers::pause);
				} else {
					left = buttons.add(graphics, ui, left - 4, top, tr("rngdropfx.menu.profit.resume"), false, mouseX, mouseY, hovered,
							() -> ProfitTrackers.start(null));
					left = buttons.add(graphics, ui, left - 4, top, tr("rngdropfx.menu.profit.drop"), false, mouseX, mouseY, hovered,
							ProfitTrackers::resetCustom);
				}
			}
			input.x = x + Rows.PAD_X;
			input.y = top;
			input.width = left - 6 - input.x;
			input.height = 16;
			String placeholder = pending != null ? tr("rngdropfx.menu.profit.name_save") : custom != null ? custom.name.isBlank()
					? tr("rngdropfx.menu.profit.name_running") : custom.name : tr("rngdropfx.menu.profit.name");
			textLeft = input.render(graphics, font, ui.palette(), ui.dt(), hovered && input.contains(mouseX, mouseY), placeholder, "", false, false);

			// What the tracker does now.
			String status;
			int color;
			if (pending != null) {
				ProfitValues.Valuation value = ProfitValues.of(pending, RngConfig.get().profitInstaSell);
				status = tr("rngdropfx.menu.profit.status.pending", ProfitTable.duration(pending.activeMs), ProfitTable.coins(value.total()));
				color = Theme.WARNING;
			} else if (custom != null) {
				ProfitValues.Valuation value = ProfitValues.of(custom, RngConfig.get().profitInstaSell);
				status = tr(ProfitTrackers.customRunning() ? "rngdropfx.menu.profit.status.running" : "rngdropfx.menu.profit.status.paused",
						ProfitTable.duration(custom.activeMs), ProfitTable.coins(value.total()), custom.itemCount());
				color = ProfitTrackers.customRunning() ? Theme.SUCCESS : Theme.WARNING;
			} else if (done != null) {
				status = done;
				color = Theme.SUCCESS;
			} else {
				status = tr("rngdropfx.menu.profit.status.idle");
				color = Theme.TEXT_MUTED;
			}
			int lineY = y + 32;
			UiDraw.circle(graphics, x + Rows.PAD_X + 3.0F, lineY + 4.0F, 2.5F, Theme.argb(1.0F, color));
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, status, w - Rows.PAD_X * 2 - 12), x + Rows.PAD_X + 10, lineY, Theme.argb(1.0F, Theme.TEXT_SUB));
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (input.contains(mouseX, mouseY)) {
				input.click(ui.font(), mouseX, textLeft);
				ui.focus(input);
				return true;
			}
			return buttons.click(mouseX, mouseY, ui);
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return input.contains(mouseX, mouseY) || buttons.over(mouseX, mouseY);
		}
	}

	// ----- The tracker that counts now -----

	/** The tracker the HUD shows, as a big table; with nothing running, a hint. */
	static final class Live extends Rows.Row {
		private static final int ROWS = 14;

		Live(String title) {
			super(title, "");
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			ProfitTrackers.Shown shown = ProfitTrackers.shown();
			return shown == null ? 30 : ProfitTable.height(shown.session(), shown.area(), ROWS) + 8;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			ProfitTrackers.Shown shown = ProfitTrackers.shown();
			if (shown == null) {
				UiDraw.text(graphics, ui.font(), UiDraw.ellipsize(ui.font(), tr("rngdropfx.menu.profit.live.none"), w - Rows.PAD_X * 2), x + Rows.PAD_X,
						y + 11, Theme.argb(1.0F, Theme.TEXT_MUTED));
				return;
			}
			ProfitTable.draw(graphics, ui.font(), shown.session(), shown.area(), shown.title(), shown.running(), x + 4, y + 4, w - 8, ROWS,
					RngConfig.get().profitInstaSell, 1.0F);
		}
	}

	// ----- Every area -----

	/** Every area's tracker: what it made so far; click one for its total, its sessions and buttons. */
	static final class Areas extends Rows.Row {
		private static final int LINE = 22;
		private final ButtonBar buttons = new ButtonBar();
		private final float[] hover = new float[ProfitArea.values().length];
		private ProfitArea selected = ProfitArea.CRYSTAL_HOLLOWS;
		private boolean confirmReset;

		Areas(String title) {
			super(title, names());
		}

		private static String names() {
			StringBuilder text = new StringBuilder();
			for (ProfitArea area : ProfitArea.values()) {
				text.append(tr(area.translationKey())).append(' ');
			}
			return text.toString();
		}

		private int detailHeight() {
			ProfitSession total = ProfitTrackers.total(selected);
			ProfitTrackers.AreaRecord record = ProfitTrackers.record(selected);
			int history = record == null ? 0 : Math.min(6, record.history.size());
			return 26 + ProfitTable.height(total, selected, 10) + 14 + Math.max(1, history) * 11 + 8;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 6 + ProfitArea.values().length * LINE + detailHeight();
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			boolean insta = RngConfig.get().profitInstaSell;
			int cursor = y + 4;
			int right = x + w - Rows.PAD_X;
			for (ProfitArea area : ProfitArea.values()) {
				int index = area.ordinal();
				boolean over = hovered && mouseY >= cursor && mouseY < cursor + LINE && mouseX >= x && mouseX < x + w;
				hover[index] = UiDraw.approach(hover[index], over ? 1.0F : 0.0F, ui.dt(), 16.0F);
				boolean chosen = area == selected;
				if (chosen || hover[index] > 0.01F) {
					UiDraw.roundRect(graphics, x + 4, cursor, x + w - 4, cursor + LINE - 2, 4,
							Theme.argb(chosen ? 0.9F : 0.6F * hover[index], chosen ? Theme.mix(Theme.HOVER, area.color(), 0.15F) : Theme.HOVER));
				}
				graphics.item(new ItemStack(area.icon()), x + Rows.PAD_X, cursor + 2);
				boolean enabled = ProfitTrackers.areaEnabled(area);
				boolean here = area == ProfitTrackers.currentArea() || area == ProfitTrackers.currentSlayer();
				String name = tr(area.translationKey());
				UiDraw.text(graphics, font, name, x + Rows.PAD_X + 22, cursor + 6,
						Theme.argb(1.0F, enabled ? Theme.mix(Theme.TEXT, area.color(), 0.25F) : Theme.TEXT_FAINT));
				int nameEnd = x + Rows.PAD_X + 22 + font.width(name) + 6;
				if (here) {
					String tag = tr("rngdropfx.menu.profit.here");
					UiDraw.roundRect(graphics, nameEnd, cursor + 4, nameEnd + font.width(tag) + 8, cursor + 15, 5, Theme.argb(0.25F, Theme.SUCCESS));
					UiDraw.text(graphics, font, tag, nameEnd + 4, cursor + 6, Theme.argb(1.0F, Theme.SUCCESS));
				}
				// The total and, if one runs, the session.
				ProfitSession total = ProfitTrackers.total(area);
				String value;
				if (!enabled) {
					value = tr("rngdropfx.menu.profit.off");
				} else if (total.isEmpty()) {
					value = "–";
				} else {
					ProfitValues.Valuation valuation = ProfitValues.of(total, insta);
					value = ProfitTable.coins(valuation.total());
					if (area.countsRuns() && total.runs > 0) {
						value = tr("rngdropfx.menu.profit.runs_short", total.runs) + "  ·  " + value;
					}
				}
				UiDraw.text(graphics, font, value, right - font.width(value), cursor + 6, Theme.argb(1.0F, total.isEmpty() ? Theme.TEXT_FAINT : 0xFFD45A));
				cursor += LINE;
			}
			drawDetail(graphics, ui, cursor + 4, mouseX, mouseY, hovered, insta);
		}

		private void drawDetail(GuiGraphicsExtractor graphics, RngMenuScreen ui, int top, int mouseX, int mouseY, boolean hovered, boolean insta) {
			Font font = ui.font();
			buttons.clear();
			int right = x + w - Rows.PAD_X;
			Paint.fill(graphics, x + Rows.PAD_X, top - 2, right, top - 1, Theme.argb(1.0F, Theme.LINE));
			ProfitArea area = selected;
			boolean enabled = ProfitTrackers.areaEnabled(area);
			int left = buttons.add(graphics, ui, right, top + 2, tr(confirmReset ? "rngdropfx.menu.profit.reset_sure" : "rngdropfx.menu.profit.reset"),
					false, mouseX, mouseY, hovered, () -> {
						if (confirmReset) {
							ProfitTrackers.resetArea(area);
							confirmReset = false;
						} else {
							confirmReset = true;
						}
					});
			left = buttons.add(graphics, ui, left - 4, top + 2, tr("rngdropfx.menu.profit.end_session"), false, mouseX, mouseY, hovered,
					() -> ProfitTrackers.endSession(area));
			buttons.add(graphics, ui, left - 4, top + 2, tr(enabled ? "rngdropfx.menu.profit.switch_off" : "rngdropfx.menu.profit.switch_on"), !enabled,
					mouseX, mouseY, hovered, () -> {
						List<String> off = RngConfig.get().profitAreasOff;
						if (enabled) {
							off.add(area.id());
						} else {
							off.remove(area.id());
						}
					});
			UiDraw.label(graphics, font, tr("rngdropfx.menu.profit.total_of", tr(area.translationKey())), x + Rows.PAD_X, top + 6,
					Theme.argb(1.0F, Theme.mix(Theme.TEXT_FAINT, area.color(), 0.6F)));
			int tableTop = top + 24;
			ProfitSession total = ProfitTrackers.total(area);
			int height = ProfitTable.draw(graphics, font, total, area, "", false, x + 4, tableTop, w - 8, 10, insta, 1.0F);
			int cursor = tableTop + height + 2;
			UiDraw.label(graphics, font, tr("rngdropfx.menu.profit.sessions"), x + Rows.PAD_X, cursor, Theme.argb(1.0F, Theme.TEXT_FAINT));
			cursor += 12;
			ProfitTrackers.AreaRecord record = ProfitTrackers.record(area);
			List<ProfitSession> sessions = new ArrayList<>();
			if (record != null && record.session != null && !record.session.isEmpty()) {
				sessions.add(record.session);
			}
			if (record != null) {
				sessions.addAll(record.history);
			}
			if (sessions.isEmpty()) {
				UiDraw.text(graphics, font, tr("rngdropfx.menu.profit.no_sessions"), x + Rows.PAD_X, cursor, Theme.argb(1.0F, Theme.TEXT_FAINT));
				return;
			}
			for (int i = 0; i < Math.min(6, sessions.size()); i++) {
				ProfitSession session = sessions.get(i);
				ProfitValues.Valuation valuation = ProfitValues.of(session, insta);
				String when = session.finished() ? date(session.startedAt) : tr("rngdropfx.menu.profit.now");
				String runs = area.countsRuns() ? "  ·  " + tr("rngdropfx.menu.profit.runs_short", session.runs) : "";
				String line = when + "  ·  " + ProfitTable.duration(session.activeMs) + runs;
				UiDraw.text(graphics, font, line, x + Rows.PAD_X, cursor, Theme.argb(1.0F, session.finished() ? Theme.TEXT_SUB : Theme.SUCCESS));
				String value = ProfitTable.coins(valuation.total()) + (valuation.perHour() > 0 ? "  (" + tr("rngdropfx.profit.per_hour",
						ProfitTable.coins(valuation.perHour())) + ")" : "");
				UiDraw.text(graphics, font, value, right - font.width(value), cursor, Theme.argb(1.0F, 0xFFD45A));
				cursor += 11;
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (buttons.click(mouseX, mouseY, ui)) {
				return true;
			}
			int index = (int) ((mouseY - y - 4) / LINE);
			if (mouseY >= y + 4 && index >= 0 && index < ProfitArea.values().length) {
				selected = ProfitArea.values()[index];
				confirmReset = false;
				ui.clickSound(1.0F);
				return true;
			}
			return false;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return buttons.over(mouseX, mouseY) || (mouseY >= y + 4 && mouseY < y + 4 + ProfitArea.values().length * LINE);
		}
	}

	// ----- Saved trackers -----

	/** Your saved trackers: name, date, time and profit; click one for its items, and to delete it. */
	static final class Saved extends Rows.Row {
		private static final int LINE = 22;
		private final ButtonBar buttons = new ButtonBar();
		private ProfitSession selected;
		private boolean confirmDelete;

		Saved(String title) {
			super(title, "");
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			List<ProfitSession> saved = ProfitTrackers.saved();
			if (saved.isEmpty()) {
				return 30;
			}
			int height = 6 + saved.size() * LINE;
			if (selected != null && saved.contains(selected)) {
				height += 26 + ProfitTable.height(selected, null, 12) + 6;
			}
			return height;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			buttons.clear();
			List<ProfitSession> saved = ProfitTrackers.saved();
			if (saved.isEmpty()) {
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, tr("rngdropfx.menu.profit.saved.none"), w - Rows.PAD_X * 2), x + Rows.PAD_X, y + 11,
						Theme.argb(1.0F, Theme.TEXT_MUTED));
				return;
			}
			boolean insta = RngConfig.get().profitInstaSell;
			int cursor = y + 4;
			int right = x + w - Rows.PAD_X;
			for (ProfitSession session : saved) {
				boolean over = hovered && mouseY >= cursor && mouseY < cursor + LINE;
				boolean chosen = session == selected;
				if (chosen || over) {
					UiDraw.roundRect(graphics, x + 4, cursor, x + w - 4, cursor + LINE - 2, 4, Theme.argb(chosen ? 0.9F : 0.5F, Theme.HOVER));
				}
				ProfitValues.Valuation valuation = ProfitValues.of(session, insta);
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, session.name, w / 2 - 20), x + Rows.PAD_X, cursor + 6, Theme.argb(1.0F, Theme.TEXT));
				String info = date(session.startedAt) + "  ·  " + ProfitTable.duration(session.activeMs);
				UiDraw.text(graphics, font, info, x + w / 2 - 10, cursor + 6, Theme.argb(1.0F, Theme.TEXT_MUTED));
				String value = ProfitTable.coins(valuation.total());
				UiDraw.text(graphics, font, value, right - font.width(value), cursor + 6, Theme.argb(1.0F, 0xFFD45A));
				cursor += LINE;
			}
			if (selected == null || !saved.contains(selected)) {
				return;
			}
			ProfitSession session = selected;
			cursor += 4;
			buttons.add(graphics, ui, right, cursor, tr(confirmDelete ? "rngdropfx.menu.profit.delete_sure" : "rngdropfx.menu.profit.delete"), false,
					mouseX, mouseY, hovered, () -> {
						if (confirmDelete) {
							ProfitTrackers.deleteSaved(session);
							selected = null;
							confirmDelete = false;
						} else {
							confirmDelete = true;
						}
					});
			UiDraw.label(graphics, font, session.name, x + Rows.PAD_X, cursor + 4, Theme.argb(1.0F, Theme.TEXT_FAINT));
			ProfitTable.draw(graphics, font, session, null, session.name, false, x + 4, cursor + 22, w - 8, 12, insta, 1.0F);
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (buttons.click(mouseX, mouseY, ui)) {
				return true;
			}
			List<ProfitSession> saved = ProfitTrackers.saved();
			int index = (int) ((mouseY - y - 4) / LINE);
			if (mouseY >= y + 4 && index >= 0 && index < saved.size()) {
				ProfitSession clicked = saved.get(index);
				selected = clicked == selected ? null : clicked;
				confirmDelete = false;
				ui.clickSound(1.0F);
				return true;
			}
			return false;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return buttons.over(mouseX, mouseY) || (mouseY >= y + 4 && mouseY < y + 4 + ProfitTrackers.saved().size() * LINE);
		}
	}
}
