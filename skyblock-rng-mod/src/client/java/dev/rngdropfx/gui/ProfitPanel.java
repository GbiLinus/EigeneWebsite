package dev.rngdropfx.gui;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.profit.ProfitSession;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.profit.ProfitValues;
import dev.rngdropfx.profit.TrackerId;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The rows of the profit pages: the controls of your own tracker (start, pause, finish, save under a name),
 * the tracker that counts now as a table, every tracker with its sessions, and your saved trackers.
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
	static final class ButtonBar {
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

	/** What an empty list says instead. */
	private static final class Empty {
		private final Rows.Paragraph text = new Rows.Paragraph();
		private final String key;

		Empty(String key) {
			this.key = key;
		}

		int height(RngMenuScreen ui, int width) {
			return 20 + text.set(ui.font(), tr(key), width - Rows.PAD_X * 2);
		}

		void draw(GuiGraphicsExtractor graphics, RngMenuScreen ui, Rows.Row row) {
			text.draw(graphics, ui.font(), row.x + Rows.PAD_X, row.y + 11, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}

		String problem(RngMenuScreen ui, int width) {
			height(ui, width);
			return text.problem();
		}
	}

	// ----- Your own tracker -----

	/** Start, pause, go on, finish; once finished, a name and save or throw away. */
	static final class Controls extends Rows.Row {
		private final TextInput input = new TextInput(40, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
		});
		private final ButtonBar buttons = new ButtonBar();
		private final Rows.Paragraph status = new Rows.Paragraph();
		private int statusColor;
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

		/** What the tracker does now. */
		private Rows.Status status() {
			ProfitSession custom = ProfitTrackers.custom();
			ProfitSession pending = ProfitTrackers.pending();
			if (pending != null) {
				ProfitValues.Valuation value = ProfitValues.of(pending, RngConfig.get().profitInstaSell);
				return new Rows.Status(Theme.WARNING,
						tr("rngdropfx.menu.profit.status.pending", ProfitTable.duration(pending.activeMs), ProfitTable.coins(value.total())));
			}
			if (custom != null) {
				boolean running = ProfitTrackers.customRunning();
				ProfitValues.Valuation value = ProfitValues.of(custom, RngConfig.get().profitInstaSell);
				return new Rows.Status(running ? Theme.SUCCESS : Theme.WARNING,
						tr(running ? "rngdropfx.menu.profit.status.running" : "rngdropfx.menu.profit.status.paused", ProfitTable.duration(custom.activeMs),
								ProfitTable.coins(value.total()), custom.itemCount()));
			}
			return done != null ? new Rows.Status(Theme.SUCCESS, done) : new Rows.Status(Theme.TEXT_MUTED, tr("rngdropfx.menu.profit.status.idle"));
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			Rows.Status now = status();
			statusColor = now.color();
			return 46 + status.set(ui.font(), now.text(), width - Rows.PAD_X * 2 - 12);
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			height(ui, width);
			return status.problem();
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

			int lineY = y + 32;
			UiDraw.circle(graphics, x + Rows.PAD_X + 3.0F, lineY + 4.0F, 2.5F, Theme.argb(1.0F, statusColor));
			status.draw(graphics, font, x + Rows.PAD_X + 10, lineY, Theme.argb(1.0F, Theme.TEXT_SUB));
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
		private final Empty none = new Empty("rngdropfx.menu.profit.live.none");

		Live(String title) {
			super(title, "");
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			return none.problem(ui, width);
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			ProfitTrackers.Shown shown = ProfitTrackers.shown();
			return shown == null ? none.height(ui, width) : ProfitTable.height(shown.session(), shown.tracker(), ROWS, !shown.extra().isEmpty()) + 8;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			ProfitTrackers.Shown shown = ProfitTrackers.shown();
			if (shown == null) {
				none.draw(graphics, ui, this);
				return;
			}
			ProfitTable.draw(graphics, ui.font(), shown.session(), shown.tracker(), shown.title(), shown.running(), x + 4, y + 4, w - 8, ROWS,
					RngConfig.get().profitInstaSell, shown.extra(), 1.0F);
		}
	}

	// ----- Every tracker -----

	/** Every tracker that counted something, the last used first; click one for its total, its sessions or runs, and buttons. */
	static final class Trackers extends Rows.Row {
		private static final int LINE = 22;
		private static final int SESSION_LINE = 13;
		private static final int SESSIONS = 10;
		private static final long KEEP_MS = 500L;
		private final Empty none = new Empty("rngdropfx.menu.profit.trackers.none");
		private final ButtonBar buttons = new ButtonBar();
		private final Map<TrackerId, Float> hover = new HashMap<>();
		/** What the list shows, worked out twice a second: totals and sessions are sums over many items. */
		private List<Map.Entry<TrackerId, ProfitSession>> list = List.of();
		private List<ProfitSession> sessions = List.of();
		private long listAt;
		private TrackerId selected;
		private ProfitSession opened;
		private boolean confirmReset;
		private boolean confirmDelete;
		private int sessionsTop;

		Trackers(String title) {
			super(title, "");
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			return none.problem(ui, width);
		}

		private void refresh() {
			long now = System.currentTimeMillis();
			if (now - listAt < KEEP_MS) {
				return;
			}
			listAt = now;
			Map<TrackerId, ProfitSession> totals = new LinkedHashMap<>(ProfitTrackers.totals());
			// A tracker that is off and empty must stay reachable, to switch it on again.
			for (String key : RngConfig.get().profitAreasOff) {
				TrackerId tracker = TrackerId.parse(key);
				if (tracker != null) {
					totals.putIfAbsent(tracker, new ProfitSession(tracker, null, 0L));
				}
			}
			list = List.copyOf(totals.entrySet());
			if (!list.isEmpty() && !totals.containsKey(selected)) {
				selected = list.get(0).getKey();
			}
			sessions = selected == null || list.isEmpty() ? List.of() : ProfitTrackers.sessions(selected);
			if (opened != null && !sessions.contains(opened)) {
				opened = null;
			}
		}

		private ProfitSession totalOf(TrackerId tracker) {
			for (Map.Entry<TrackerId, ProfitSession> entry : list) {
				if (entry.getKey().equals(tracker)) {
					return entry.getValue();
				}
			}
			return new ProfitSession();
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			refresh();
			if (list.isEmpty()) {
				return none.height(ui, width);
			}
			int height = 6 + list.size() * LINE + 26 + ProfitTable.height(totalOf(selected), selected, 10, false) + 18
					+ Math.max(1, Math.min(SESSIONS, sessions.size())) * SESSION_LINE + 6;
			return opened == null ? height : height + 22 + ProfitTable.height(opened, selected, 12, false) + 6;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			refresh();
			buttons.clear();
			Font font = ui.font();
			if (list.isEmpty()) {
				none.draw(graphics, ui, this);
				return;
			}
			boolean insta = RngConfig.get().profitInstaSell;
			int cursor = y + 4;
			int right = x + w - Rows.PAD_X;
			for (Map.Entry<TrackerId, ProfitSession> entry : list) {
				TrackerId tracker = entry.getKey();
				ProfitSession total = entry.getValue();
				boolean over = hovered && mouseY >= cursor && mouseY < cursor + LINE && mouseX >= x && mouseX < x + w;
				float glow = UiDraw.approach(hover.getOrDefault(tracker, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
				hover.put(tracker, glow);
				boolean chosen = tracker.equals(selected);
				if (chosen || glow > 0.01F) {
					UiDraw.roundRect(graphics, x + 4, cursor, x + w - 4, cursor + LINE - 2, 4,
							Theme.argb(chosen ? 0.9F : 0.6F * glow, chosen ? Theme.mix(Theme.HOVER, tracker.color(), 0.15F) : Theme.HOVER));
				}
				graphics.item(Stacks.of(tracker.icon()), x + Rows.PAD_X, cursor + 2);
				boolean enabled = ProfitTrackers.enabled(tracker);
				String name = tracker.title();
				UiDraw.text(graphics, font, name, x + Rows.PAD_X + 22, cursor + 6,
						Theme.argb(1.0F, enabled ? Theme.mix(Theme.TEXT, tracker.color(), 0.25F) : Theme.TEXT_FAINT));
				if (ProfitTrackers.isActive(tracker)) {
					int nameEnd = x + Rows.PAD_X + 22 + font.width(name) + 6;
					String tag = tr("rngdropfx.menu.profit.counting");
					UiDraw.roundRect(graphics, nameEnd, cursor + 4, nameEnd + font.width(tag) + 8, cursor + 15, 5, Theme.argb(0.25F, Theme.SUCCESS));
					UiDraw.text(graphics, font, tag, nameEnd + 4, cursor + 6, Theme.argb(1.0F, Theme.SUCCESS));
				}
				String value = !enabled ? tr("rngdropfx.menu.profit.off") : total.isEmpty() ? "–" : worth(ProfitValues.of(total, insta));
				if (enabled && tracker.countsRuns() && total.runs > 0) {
					value = runs(tracker, total.runs) + "  ·  " + value;
				}
				UiDraw.text(graphics, font, value, right - font.width(value), cursor + 6,
						Theme.argb(1.0F, total.isEmpty() || !enabled ? Theme.TEXT_FAINT : 0xFFD45A));
				cursor += LINE;
			}
			drawDetail(graphics, ui, cursor + 4, mouseX, mouseY, hovered, insta);
		}

		private void drawDetail(GuiGraphicsExtractor graphics, RngMenuScreen ui, int top, int mouseX, int mouseY, boolean hovered, boolean insta) {
			Font font = ui.font();
			int right = x + w - Rows.PAD_X;
			Paint.fill(graphics, x + Rows.PAD_X, top - 2, right, top - 1, Theme.argb(1.0F, Theme.LINE));
			TrackerId tracker = selected;
			boolean enabled = ProfitTrackers.enabled(tracker);
			int left = buttons.add(graphics, ui, right, top + 2, tr(confirmReset ? "rngdropfx.menu.profit.reset_sure" : "rngdropfx.menu.profit.reset"),
					false, mouseX, mouseY, hovered, () -> {
						if (confirmReset) {
							ProfitTrackers.reset(tracker);
						}
						confirmReset = !confirmReset;
						listAt = 0L;
					});
			if (!tracker.equals(TrackerId.NUCLEUS)) {
				left = buttons.add(graphics, ui, left - 4, top + 2, tr("rngdropfx.menu.profit.end_session"), false, mouseX, mouseY, hovered, () -> {
					ProfitTrackers.endSession(tracker);
					listAt = 0L;
				});
			}
			left = buttons.add(graphics, ui, left - 4, top + 2, tr(enabled ? "rngdropfx.menu.profit.switch_off" : "rngdropfx.menu.profit.switch_on"),
					!enabled, mouseX, mouseY, hovered, () -> ProfitTrackers.setEnabled(tracker, !enabled));
			UiDraw.label(graphics, font, UiDraw.ellipsize(font, tr("rngdropfx.menu.profit.total_of", tracker.title()), (left - x - Rows.PAD_X - 8) * 3 / 4),
					x + Rows.PAD_X, top + 6, Theme.argb(1.0F, Theme.mix(Theme.TEXT_FAINT, tracker.color(), 0.6F)));
			int cursor = top + 24;
			cursor += ProfitTable.draw(graphics, font, totalOf(tracker), tracker, "", false, x + 4, cursor, w - 8, 10, insta, "", 1.0F) + 2;
			boolean nucleus = tracker.equals(TrackerId.NUCLEUS);
			UiDraw.label(graphics, font, tr(nucleus ? "rngdropfx.menu.profit.run_list" : "rngdropfx.menu.profit.sessions"), x + Rows.PAD_X, cursor,
					Theme.argb(1.0F, Theme.TEXT_FAINT));
			if (nucleus && sessions.size() > 1) {
				drawBest(graphics, font, right, cursor, insta);
			}
			cursor += 12;
			sessionsTop = cursor;
			if (sessions.isEmpty()) {
				UiDraw.text(graphics, font, tr("rngdropfx.menu.profit.no_sessions"), x + Rows.PAD_X, cursor + 2, Theme.argb(1.0F, Theme.TEXT_FAINT));
				return;
			}
			int runs = totalOf(tracker).runs;
			for (int i = 0; i < Math.min(SESSIONS, sessions.size()); i++) {
				ProfitSession session = sessions.get(i);
				ProfitValues.Valuation valuation = ProfitValues.of(session, insta);
				boolean over = hovered && mouseY >= cursor && mouseY < cursor + SESSION_LINE;
				if (over || session == opened) {
					UiDraw.roundRect(graphics, x + 4, cursor, x + w - 4, cursor + SESSION_LINE - 1, 3, Theme.argb(session == opened ? 0.9F : 0.5F, Theme.HOVER));
				}
				String line = session.finished() ? date(session.startedAt) : tr("rngdropfx.menu.profit.now");
				if (nucleus) {
					line = "#" + (runs - i) + "  ·  " + line;
				}
				line += "  ·  " + ProfitTable.duration(session.activeMs);
				if (tracker.countsRuns() && !nucleus) {
					line += "  ·  " + runs(tracker, session.runs);
				} else if (tracker.gather() != null && session.place() != null) {
					line += "  ·  " + tr(session.place().translationKey());
				}
				if (valuation.costs() > 0) {
					line += "  ·  " + tr("rngdropfx.profit.costs_total", ProfitTable.coins(-valuation.costs()));
				}
				String value = worth(valuation);
				if (valuation.perHour() > 0 && !nucleus) {
					value += "  (" + tr("rngdropfx.profit.per_hour", ProfitTable.coins(valuation.perHour())) + ")";
				}
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, line, right - x - Rows.PAD_X - font.width(value) - 8), x + Rows.PAD_X, cursor + 2,
						Theme.argb(1.0F, session.finished() ? Theme.TEXT_SUB : Theme.SUCCESS));
				UiDraw.text(graphics, font, value, right - font.width(value), cursor + 2, Theme.argb(1.0F, valuation.total() < 0 ? Theme.DANGER : 0xFFD45A));
				cursor += SESSION_LINE;
			}
			if (opened == null) {
				return;
			}
			ProfitSession session = opened;
			cursor += 4;
			buttons.add(graphics, ui, right, cursor, tr(confirmDelete ? "rngdropfx.menu.profit.delete_sure" : "rngdropfx.menu.profit.delete"), false, mouseX,
					mouseY, hovered, () -> {
						if (confirmDelete) {
							ProfitTrackers.delete(session);
							opened = null;
							listAt = 0L;
						}
						confirmDelete = !confirmDelete;
					});
			UiDraw.label(graphics, font, tr("rngdropfx.menu.profit.delete_hint"), x + Rows.PAD_X, cursor + 4, Theme.argb(1.0F, Theme.TEXT_FAINT));
			ProfitTable.draw(graphics, font, session, tracker, date(session.startedAt), false, x + 4, cursor + 20, w - 8, 12, insta, "", 1.0F);
		}

		/** The best of the runs in the list and their mean time. */
		private void drawBest(GuiGraphicsExtractor graphics, Font font, int right, int top, boolean insta) {
			long best = Long.MIN_VALUE;
			for (ProfitSession run : sessions) {
				best = Math.max(best, ProfitValues.of(run, insta).total());
			}
			String text = tr("rngdropfx.menu.profit.best_run", ProfitTable.coins(best));
			UiDraw.text(graphics, font, text, right - font.width(text), top, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (buttons.click(mouseX, mouseY, ui)) {
				return true;
			}
			int index = (int) ((mouseY - y - 4) / LINE);
			if (mouseY >= y + 4 && index >= 0 && index < list.size()) {
				selected = list.get(index).getKey();
				opened = null;
				confirmReset = false;
				listAt = 0L;
				ui.clickSound(1.0F);
				return true;
			}
			int row = (int) ((mouseY - sessionsTop) / SESSION_LINE);
			if (mouseY >= sessionsTop && row >= 0 && row < Math.min(SESSIONS, sessions.size())) {
				opened = opened == sessions.get(row) ? null : sessions.get(row);
				confirmDelete = false;
				ui.clickSound(1.0F);
				return true;
			}
			return false;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return buttons.over(mouseX, mouseY) || mouseY >= y + 4 && mouseY < y + 4 + list.size() * LINE
					|| mouseY >= sessionsTop && mouseY < sessionsTop + Math.min(SESSIONS, sessions.size()) * SESSION_LINE;
		}
	}

	/** Coins, and Motes beside them in the Rift. */
	static String worth(ProfitValues.Valuation valuation) {
		if (valuation.motes() == 0L) {
			return ProfitTable.coins(valuation.total());
		}
		String motes = tr("rngdropfx.profit.motes", ProfitTable.coins(valuation.motes()));
		return valuation.total() == 0L ? motes : motes + "  ·  " + ProfitTable.coins(valuation.total());
	}

	/** "12 Runs", "12 Bosses" or "12 Chests". */
	static String runs(TrackerId tracker, int count) {
		return tr(switch (tracker.activity()) {
			case SLAYER -> "rngdropfx.menu.profit.bosses_short";
			case DUNGEON, KUUDRA -> "rngdropfx.menu.profit.chests_short";
			default -> "rngdropfx.menu.profit.runs_short";
		}, count);
	}

	// ----- Saved trackers -----

	/** Your saved trackers: name, date, time and profit; click one for its items, and to delete it. */
	static final class Saved extends Rows.Row {
		private static final int LINE = 22;
		private final Empty none = new Empty("rngdropfx.menu.profit.saved.none");
		private final ButtonBar buttons = new ButtonBar();
		private ProfitSession selected;
		private boolean confirmDelete;

		Saved(String title) {
			super(title, "");
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			return none.problem(ui, width);
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			List<ProfitSession> saved = ProfitTrackers.saved();
			if (saved.isEmpty()) {
				return none.height(ui, width);
			}
			int height = 6 + saved.size() * LINE;
			if (selected != null && saved.contains(selected)) {
				height += 26 + ProfitTable.height(selected, null, 12, false) + 6;
			}
			return height;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			buttons.clear();
			List<ProfitSession> saved = ProfitTrackers.saved();
			if (saved.isEmpty()) {
				none.draw(graphics, ui, this);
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
			ProfitTable.draw(graphics, font, session, null, session.name, false, x + 4, cursor + 22, w - 8, 12, insta, "", 1.0F);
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
