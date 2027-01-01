package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import dev.rngdropfx.chat.LookSettings;
import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.chat.TextLook;
import dev.rngdropfx.gui.Rows.Row;
import dev.rngdropfx.gui.Rows.SettingRow;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The rows that make a {@link TextLook}: its colours, its effect and motion as live tiles, its letters. */
final class LookRows {
	private static final int PAD_X = Rows.PAD_X;
	private static final int PAD_Y = Rows.PAD_Y;

	private LookRows() {
	}

	/** One choice of a {@link Chips} row. */
	record Chip(String label, BooleanSupplier on, Runnable click) {
	}

	/** Small buttons side by side that stay lit while their choice holds: one of several, or any of them. */
	static final class Chips extends SettingRow {
		private static final int HEIGHT = 17;
		private static final int BETWEEN = 4;
		private final List<Chip> chips;
		private final float[] hovers;
		private final float[] lit;
		private final int[] lefts;
		private final int[] tops;
		private final int[] widths;

		Chips(String title, String description, List<Chip> chips) {
			super(title, description);
			this.chips = chips;
			this.hovers = new float[chips.size()];
			this.lit = new float[chips.size()];
			this.lefts = new int[chips.size()];
			this.tops = new int[chips.size()];
			this.widths = new int[chips.size()];
			Arrays.fill(lit, -1.0F);
		}

		@Override
		String searchText() {
			StringBuilder text = new StringBuilder(super.searchText());
			chips.forEach(chip -> text.append(' ').append(chip.label().toLowerCase(Locale.ROOT)));
			return text.toString();
		}

		private static int width(Font font, Chip chip) {
			return Math.max(HEIGHT, font.width(chip.label()) + 12);
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			int width = -BETWEEN;
			for (Chip chip : chips) {
				width += width(ui.font(), chip) + BETWEEN;
			}
			return Math.max(0, width);
		}

		@Override
		int leastWidth(RngMenuScreen ui) {
			return chips.stream().mapToInt(chip -> width(ui.font(), chip)).max().orElse(0);
		}

		@Override
		int controlHeight(Font font, int room) {
			int left = 0;
			int top = 0;
			for (int i = 0; i < chips.size(); i++) {
				widths[i] = Math.min(room, width(font, chips.get(i)));
				if (left > 0 && left + widths[i] > room) {
					left = 0;
					top += HEIGHT + BETWEEN;
				}
				lefts[i] = left;
				tops[i] = top;
				left += widths[i] + BETWEEN;
			}
			return top + HEIGHT;
		}

		@Override
		boolean startsLeft() {
			return true;
		}

		private int at(double mouseX, double mouseY) {
			for (int i = 0; i < chips.size(); i++) {
				double inX = mouseX - cx - lefts[i];
				double inY = mouseY - cy - tops[i];
				if (inX >= 0.0 && inX < widths[i] && inY >= 0.0 && inY < HEIGHT) {
					return i;
				}
			}
			return -1;
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int under = hovered ? at(mouseX, mouseY) : -1;
			for (int i = 0; i < chips.size(); i++) {
				Chip chip = chips.get(i);
				float target = chip.on().getAsBoolean() ? 1.0F : 0.0F;
				lit[i] = lit[i] < 0.0F ? target : UiDraw.approach(lit[i], target, ui.dt(), 16.0F);
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				drawChip(graphics, ui, cx + lefts[i], cy + tops[i], widths[i], HEIGHT, chip.label(), lit[i], hovers[i]);
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = at(mouseX, mouseY);
			if (index < 0 || button != 0) {
				return false;
			}
			chips.get(index).click().run();
			ui.changed();
			ui.clickSound(chips.get(index).on().getAsBoolean() ? 1.15F : 0.9F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return at(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	private static void drawChip(GuiGraphicsExtractor graphics, RngMenuScreen ui, int x, int y, int w, int h, String label, float lit, float hover) {
		Theme.Palette palette = ui.palette();
		int fill = Theme.mix(Theme.mix(Theme.HOVER, palette.accent(), 0.10F * hover), palette.strong(), lit);
		int border = Theme.mix(Theme.mix(Theme.LINE_STRONG, palette.accent(), 0.55F * hover), Theme.mix(palette.strong(), palette.text(), 0.4F), lit);
		if (lit > 0.01F) {
			UiDraw.roundRect(graphics, x - 1, y - 1, x + w + 1, y + h + 1, 5, Theme.argb(0.16F * lit, palette.accent()));
		}
		UiDraw.panel(graphics, x, y, x + w, y + h, 4, Theme.argb(1.0F, fill), Theme.argb(1.0F, border));
		if (lit > 0.01F) {
			Paint.fill(graphics, x + 3, y + 1, x + w - 3, y + 2, Theme.argb(0.22F * lit, 0xFFFFFF));
		}
		Font font = ui.font();
		String shown = UiDraw.ellipsize(font, label, w - 6);
		UiDraw.text(graphics, font, shown, x + (w - font.width(shown) + 1) / 2, y + (h - 8) / 2, Theme.argb(1.0F, Theme.mix(Theme.mix(Theme.TEXT_SUB, Theme.TEXT, hover), 0xFFFFFF, lit)));
	}

	/** A wide switch between the things a page is about: the whole width, in equal parts. */
	static final class Parts extends Row {
		private final List<Chip> parts;
		private final float[] hovers;
		private float knob = Float.NaN;

		Parts(String title, List<Chip> parts) {
			super(title, "");
			this.parts = parts;
			this.hovers = new float[parts.size()];
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 20 + PAD_Y * 2;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			int room = (width - PAD_X * 2) / parts.size() - 6;
			for (Chip part : parts) {
				if (ui.font().width(part.label()) > room) {
					return part.label() + " is wider than " + room;
				}
			}
			return null;
		}

		private int at(double mouseX, double mouseY) {
			double in = mouseX - x - PAD_X;
			int width = w - PAD_X * 2;
			return in < 0.0 || in >= width || mouseY < y + PAD_Y || mouseY >= y + PAD_Y + 20 ? -1 : Math.min(parts.size() - 1, (int) (in * parts.size() / width));
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int left = x + PAD_X;
			int top = y + PAD_Y;
			int width = w - PAD_X * 2;
			UiDraw.panel(graphics, left, top, left + width, top + 20, 6, Theme.argb(1.0F, Theme.BG), Theme.argb(1.0F, Theme.LINE_STRONG));
			int chosen = 0;
			for (int i = 0; i < parts.size(); i++) {
				if (parts.get(i).on().getAsBoolean()) {
					chosen = i;
				}
			}
			float part = width / (float) parts.size();
			knob = Float.isNaN(knob) ? chosen : UiDraw.approach(knob, chosen, ui.dt(), 15.0F);
			int knobLeft = Math.round(left + part * knob) + 2;
			int knobRight = Math.round(left + part * (knob + 1.0F)) - 2;
			Theme.Palette palette = ui.palette();
			UiDraw.roundRect(graphics, knobLeft, top + 2, knobRight, top + 18, 5, Theme.argb(1.0F, palette.strong()));
			UiDraw.sheen(graphics, knobLeft, top + 2, knobRight, top + 10, 5, Theme.argb(0.28F, palette.text()), true);
			int under = hovered ? at(mouseX, mouseY) : -1;
			Font font = ui.font();
			for (int i = 0; i < parts.size(); i++) {
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				String label = parts.get(i).label();
				float lit = Math.max(0.0F, 1.0F - Math.abs(knob - i));
				UiDraw.text(graphics, font, label, Math.round(left + part * (i + 0.5F) - font.width(label) / 2.0F), top + 6,
						Theme.argb(1.0F, Theme.mix(Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hovers[i]), 0xFFFFFF, lit)));
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = at(mouseX, mouseY);
			if (index < 0 || button != 0) {
				return false;
			}
			ui.clickSound(1.1F);
			parts.get(index).click().run();
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return at(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** One tile of a {@link Tiles} row: what it is called and how the sample looks with it. */
	record Tile(String label, TextLook look, BooleanSupplier on, Runnable click) {
	}

	/** Choices as tiles that show what they do: a sample word, moving. */
	static final class Tiles extends Row {
		private static final int HEIGHT = 38;
		private static final int GAP = 6;
		private static final int LEAST = 74;
		private final String sample;
		private final Supplier<TextLook> look;
		private final java.util.function.Function<TextLook, List<Tile>> maker;
		private TextLook madeFor;
		private List<Tile> made;
		private final float[] hovers = new float[16];
		private final float[] lit = new float[16];
		private final Component[] samples = new Component[16];
		private final TextLook[] sampleLooks = new TextLook[16];

		/** @param maker the tiles for a look; asked again only when the look has changed */
		Tiles(String title, String description, String sample, Supplier<TextLook> look, java.util.function.Function<TextLook, List<Tile>> maker) {
			super(title, description);
			this.sample = sample;
			this.look = look;
			this.maker = maker;
			Arrays.fill(lit, -1.0F);
		}

		private List<Tile> tiles() {
			TextLook now = look.get();
			if (made == null || madeFor != now) {
				madeFor = now;
				made = maker.apply(now);
			}
			return made;
		}

		@Override
		String searchText() {
			StringBuilder text = new StringBuilder(super.searchText());
			tiles().forEach(tile -> text.append(' ').append(tile.label().toLowerCase(Locale.ROOT)));
			return text.toString();
		}

		private static int columns(int width) {
			return Math.max(1, (width - PAD_X * 2 + GAP) / (LEAST + GAP));
		}

		private int columnsFor(int width) {
			// As few rows as fit, and those evenly full.
			int count = tiles().size();
			int rows = (count + columns(width) - 1) / columns(width);
			return (count + rows - 1) / rows;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			int rows = (tiles().size() + columnsFor(width) - 1) / columnsFor(width);
			return PAD_Y + 13 + rows * (HEIGHT + GAP) - GAP + PAD_Y + 2;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			int room = (width - PAD_X * 2 + GAP) / columnsFor(width) - GAP - 4;
			for (Tile tile : tiles()) {
				if (ui.font().width(tile.label()) > room) {
					return tile.label() + " is wider than its tile";
				}
			}
			return null;
		}

		private int[] place(int index, int columns) {
			float width = (w - PAD_X * 2 + GAP) / (float) columns;
			int column = index % columns;
			int left = x + PAD_X + Math.round(column * width);
			return new int[] {left, y + PAD_Y + 13 + index / columns * (HEIGHT + GAP), x + PAD_X + Math.round((column + 1) * width) - GAP - left};
		}

		private int at(double mouseX, double mouseY) {
			int count = tiles().size();
			int columns = columnsFor(w);
			for (int i = 0; i < count; i++) {
				int[] place = place(i, columns);
				if (mouseX >= place[0] && mouseX < place[0] + place[2] && mouseY >= place[1] && mouseY < place[1] + HEIGHT) {
					return i;
				}
			}
			return -1;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			Font game = Minecraft.getInstance().font;
			Theme.Palette palette = ui.palette();
			UiDraw.text(graphics, font, title, x + PAD_X, y + PAD_Y, Theme.argb(1.0F, Theme.TEXT));
			if (!description.isEmpty()) {
				int from = x + PAD_X + font.width(title) + 8;
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, description, x + w - PAD_X - from), from, y + PAD_Y, Theme.argb(1.0F, Theme.TEXT_FAINT));
			}
			List<Tile> all = tiles();
			int under = hovered ? at(mouseX, mouseY) : -1;
			int columns = columnsFor(w);
			for (int i = 0; i < all.size(); i++) {
				Tile tile = all.get(i);
				float target = tile.on().getAsBoolean() ? 1.0F : 0.0F;
				lit[i] = lit[i] < 0.0F ? target : UiDraw.approach(lit[i], target, ui.dt(), 16.0F);
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				int[] place = place(i, columns);
				int left = place[0];
				int top = place[1];
				int right = left + place[2];
				if (lit[i] > 0.01F) {
					UiDraw.roundRect(graphics, left - 2, top - 2, right + 2, top + HEIGHT + 2, 7, Theme.argb(0.20F * lit[i], palette.accent()));
				}
				int border = Theme.mix(Theme.mix(Theme.LINE, palette.accent(), 0.6F * hovers[i]), palette.accent(), lit[i]);
				UiDraw.panel(graphics, left, top, right, top + HEIGHT, 5, Theme.argb(1.0F, Theme.mix(0x0B0F1B, Theme.mix(0x0B0F1B, palette.accent(), 0.16F), Math.max(lit[i], 0.5F * hovers[i]))),
						Theme.argb(1.0F, border));
				if (sampleLooks[i] == null || !sampleLooks[i].equals(tile.look())) {
					sampleLooks[i] = tile.look();
					samples[i] = TextFx.text(sample, tile.look(), 0);
				}
				graphics.enableScissor(left + 1, top + 1, right - 1, top + HEIGHT - 1);
				graphics.text(game, samples[i], left + (place[2] - game.width(samples[i])) / 2, top + 9, 0xFFFFFFFF, true);
				UiDraw.text(graphics, font, tile.label(), left + (place[2] - font.width(tile.label())) / 2, top + 25,
						Theme.argb(1.0F, Theme.mix(Theme.mix(Theme.TEXT_MUTED, Theme.TEXT_SUB, hovers[i]), palette.text(), lit[i])));
				graphics.disableScissor();
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = at(mouseX, mouseY);
			if (index < 0 || button != 0) {
				return false;
			}
			tiles().get(index).click().run();
			ui.changed();
			ui.clickSound(1.15F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return at(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/**
	 * The colours of a look: ready ones to start from, the gradient with a handle for every colour (one to five), and for the
	 * chosen handle a field of shades, a bar of hues and its code.
	 */
	static final class Colors extends Row {
		private static final int PILL_WIDTH = 30;
		private static final int PILL_HEIGHT = 13;
		private static final int PILL_GAP = 5;
		private static final int BAR = 16;
		private static final int FIELD_WIDTH = 132;
		private static final int FIELD_HEIGHT = 58;
		private static final int BUTTON = 16;
		private static final int[] HUES = {0xFF2626, 0xFFFF26, 0x26FF26, 0x26FFFF, 0x2626FF, 0xFF26FF, 0xFF2626};

		private enum Grab {
			NONE, FIELD, HUE
		}

		private final Supplier<LookSettings> settings;
		private final TextInput code;
		private final float[] pillHover = new float[NameStyle.Preset.values().length];
		private int codeLeft;
		private int chosen;
		/** Hue, saturation and brightness of the chosen colour; kept here, because a grey or a black would forget its hue. */
		private float[] hsv = {0.0F, 0.0F, 1.0F};
		private int hsvOf = -1;
		private Grab grab = Grab.NONE;
		private float addHover;
		private float removeHover;

		Colors(String title, Supplier<LookSettings> settings, RngMenuScreen owner) {
			super(title, "");
			this.settings = settings;
			this.code = new TextInput(7, codePoint -> Character.digit(codePoint, 16) >= 0, text -> {
				if (text.length() == 6 || text.length() == 3) {
					Theme.parseHex(text).ifPresent(rgb -> {
						set(rgb);
						hsvOf = -1;
						owner.changed();
					});
				}
			});
		}

		@Override
		String searchText() {
			StringBuilder text = new StringBuilder(super.searchText());
			for (NameStyle.Preset preset : NameStyle.Preset.values()) {
				text.append(' ').append(Component.translatable(preset.translationKey()).getString().toLowerCase(Locale.ROOT));
			}
			return text.toString();
		}

		@Override
		TextInput input() {
			return stops() == null ? null : code;
		}

		private int[] stops() {
			return settings.get().look().stops();
		}

		private void write(int[] stops) {
			settings.get().colors = TextLook.write(stops);
		}

		/** The chosen handle gets this colour. */
		private void set(int rgb) {
			int[] stops = stops();
			if (stops != null) {
				int[] next = stops.clone();
				next[Math.min(chosen, next.length - 1)] = rgb;
				write(next);
			}
		}

		// ----- Places -----

		private static int pillColumns(int width) {
			return Math.max(1, (width - PAD_X * 2 + PILL_GAP) / (PILL_WIDTH + PILL_GAP));
		}

		private static int pillRows(int width) {
			return (NameStyle.Preset.values().length + pillColumns(width) - 1) / pillColumns(width);
		}

		private static int barTop(int width) {
			return PAD_Y + 2 + pillRows(width) * (PILL_HEIGHT + PILL_GAP) + 5;
		}

		private int barLeft() {
			return x + PAD_X + 6;
		}

		private int barRight() {
			return x + w - PAD_X - 2 * (BUTTON + 4) - 8;
		}

		private int fieldTop() {
			return y + barTop(w) + BAR + 12;
		}

		private int hueLeft() {
			return x + PAD_X + FIELD_WIDTH + 12;
		}

		private int hueRight() {
			return x + w - PAD_X;
		}

		private float handleX(int index, int count) {
			int left = barLeft();
			int right = barRight();
			return count == 1 ? (left + right) / 2.0F : left + (right - left) * index / (float) (count - 1);
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return barTop(width) + BAR + 12 + (stops() == null ? 10 : FIELD_HEIGHT) + PAD_Y + 2;
		}

		// ----- Drawing -----

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int[] stops = stops();
			String written = settings.get().colors;
			Theme.Palette palette = ui.palette();
			NameStyle.Preset[] presets = NameStyle.Preset.values();
			int columns = pillColumns(w);
			for (int i = 0; i < presets.length; i++) {
				int left = x + PAD_X + i % columns * (PILL_WIDTH + PILL_GAP);
				int top = y + PAD_Y + 2 + i / columns * (PILL_HEIGHT + PILL_GAP);
				boolean over = hovered && mouseX >= left && mouseX < left + PILL_WIDTH && mouseY >= top && mouseY < top + PILL_HEIGHT;
				pillHover[i] = UiDraw.approach(pillHover[i], over ? 1.0F : 0.0F, ui.dt(), 16.0F);
				boolean on = TextLook.write(presets[i].stops()).equals(written);
				if (on) {
					UiDraw.roundBorder(graphics, left - 2, top - 2, left + PILL_WIDTH + 2, top + PILL_HEIGHT + 2, 6, Theme.argb(1.0F, Theme.TEXT));
				} else if (pillHover[i] > 0.01F) {
					UiDraw.roundBorder(graphics, left - 2, top - 2, left + PILL_WIDTH + 2, top + PILL_HEIGHT + 2, 6, Theme.argb(0.6F * pillHover[i], palette.accent()));
				}
				gradient(graphics, left, top, left + PILL_WIDTH, top + PILL_HEIGHT, presets[i].stops());
				if (over) {
					ui.tooltip(Component.translatable(presets[i].translationKey()), mouseX, mouseY);
				}
			}

			int barY = y + barTop(w);
			gradient(graphics, barLeft() - 6, barY, barRight() + 6, barY + BAR, stops);
			UiDraw.roundBorder(graphics, barLeft() - 6, barY, barRight() + 6, barY + BAR, 4, Theme.argb(0.25F, 0xFFFFFF));
			int count = stops == null ? 0 : stops.length;
			chosen = Math.max(0, Math.min(chosen, count - 1));
			boolean canAdd = count < TextLook.MOST_COLORS;
			boolean canRemove = count > 1;
			addHover = UiDraw.approach(addHover, hovered && canAdd && inButton(1, mouseX, mouseY) ? 1.0F : 0.0F, ui.dt(), 16.0F);
			removeHover = UiDraw.approach(removeHover, hovered && canRemove && inButton(0, mouseX, mouseY) ? 1.0F : 0.0F, ui.dt(), 16.0F);
			sign(graphics, ui, 0, canRemove, removeHover);
			sign(graphics, ui, 1, canAdd, addHover);
			if (hovered && inButton(1, mouseX, mouseY)) {
				ui.tooltip(Component.translatable("rngdropfx.look.add"), mouseX, mouseY);
			} else if (hovered && inButton(0, mouseX, mouseY)) {
				ui.tooltip(Component.translatable("rngdropfx.look.remove"), mouseX, mouseY);
			}
			if (stops == null) {
				UiDraw.text(graphics, ui.font(), Component.translatable("rngdropfx.look.rainbow").getString(), x + PAD_X, fieldTop() - 2, Theme.argb(1.0F, Theme.TEXT_MUTED));
				return;
			}
			for (int i = 0; i < count; i++) {
				float at = handleX(i, count);
				float middle = barY + BAR / 2.0F;
				if (i == chosen) {
					UiDraw.circle(graphics, at, middle, 8.0F, Theme.argb(0.35F, 0x000000));
					UiDraw.circle(graphics, at, middle, 7.0F, 0xFFFFFFFF);
				} else {
					UiDraw.circle(graphics, at, middle, 6.0F, Theme.argb(0.45F, 0x000000));
					UiDraw.circle(graphics, at, middle, 5.0F, Theme.argb(0.9F, 0xE6ECFA));
				}
				UiDraw.circle(graphics, at, middle, i == chosen ? 5.0F : 3.5F, Theme.argb(1.0F, stops[i]));
			}
			picker(graphics, ui, stops[chosen], mouseX, mouseY, hovered);
		}

		private boolean inButton(int index, double mouseX, double mouseY) {
			int left = x + w - PAD_X - (2 - index) * (BUTTON + 4) + 4;
			int top = y + barTop(w);
			return mouseX >= left && mouseX < left + BUTTON && mouseY >= top && mouseY < top + BUTTON;
		}

		/** The buttons minus and plus, drawn so they are the same in every font. */
		private void sign(GuiGraphicsExtractor graphics, RngMenuScreen ui, int index, boolean usable, float hover) {
			int left = x + w - PAD_X - (2 - index) * (BUTTON + 4) + 4;
			int top = y + barTop(w);
			Theme.Palette palette = ui.palette();
			UiDraw.panel(graphics, left, top, left + BUTTON, top + BUTTON, 4, Theme.argb(1.0F, Theme.mix(Theme.HOVER, palette.accent(), 0.2F * hover)),
					Theme.argb(1.0F, Theme.mix(Theme.LINE_STRONG, palette.accent(), 0.65F * hover)));
			int color = Theme.argb(usable ? 1.0F : 0.35F, Theme.mix(Theme.TEXT_SUB, palette.text(), hover));
			Paint.fill(graphics, left + 5, top + 7, left + 11, top + 9, color);
			if (index == 1) {
				Paint.fill(graphics, left + 7, top + 5, left + 9, top + 7, color);
				Paint.fill(graphics, left + 7, top + 9, left + 9, top + 11, color);
			}
		}

		private void picker(GuiGraphicsExtractor graphics, RngMenuScreen ui, int rgb, int mouseX, int mouseY, boolean hovered) {
			if (hsvOf != rgb && grab == Grab.NONE) {
				float[] now = Theme.toHsv(rgb);
				hsv = new float[] {now[1] < 0.01F || now[2] < 0.01F ? hsv[0] : now[0], now[1], now[2]};
				hsvOf = rgb;
			}
			int left = x + PAD_X;
			int top = fieldTop();
			Paint.fillAcross(graphics, left, top, left + FIELD_WIDTH, top + FIELD_HEIGHT, 0xFFFFFFFF, Theme.argb(1.0F, Theme.hsv(hsv[0], 1.0F, 1.0F)));
			Paint.fillGradient(graphics, left, top, left + FIELD_WIDTH, top + FIELD_HEIGHT, 0x00000000, 0xFF000000);
			UiDraw.roundBorder(graphics, left - 1, top - 1, left + FIELD_WIDTH + 1, top + FIELD_HEIGHT + 1, 3, Theme.argb(1.0F, Theme.LINE_STRONG));
			float dotX = left + hsv[1] * FIELD_WIDTH;
			float dotY = top + (1.0F - hsv[2]) * FIELD_HEIGHT;
			UiDraw.circle(graphics, dotX, dotY, 5.0F, Theme.argb(0.5F, 0x000000));
			UiDraw.circle(graphics, dotX, dotY, 4.0F, 0xFFFFFFFF);
			UiDraw.circle(graphics, dotX, dotY, 2.5F, Theme.argb(1.0F, rgb));

			int from = hueLeft();
			int width = hueRight() - from;
			UiDraw.gradientBar(graphics, from, top + 2, from + width, top + 11, 4, HUES);
			float knob = from + hsv[0] * width;
			UiDraw.circle(graphics, knob, top + 6.5F, 7.0F, Theme.argb(0.45F, 0x000000));
			UiDraw.circle(graphics, knob, top + 6.5F, 6.0F, 0xFFFFFFFF);
			UiDraw.circle(graphics, knob, top + 6.5F, 4.0F, Theme.argb(1.0F, Theme.hsv(hsv[0], 0.85F, 1.0F)));

			UiDraw.panel(graphics, from, top + 24, from + 16, top + 40, 4, Theme.argb(1.0F, rgb), Theme.argb(0.35F, 0xFFFFFF));
			if (!code.isFocused()) {
				code.setValue(Theme.toHex(rgb).substring(1));
			}
			code.x = from + 22;
			code.y = top + 24;
			code.width = Math.min(70, width - 22);
			code.height = 16;
			String value = code.value();
			codeLeft = code.render(graphics, ui.font(), ui.palette(), ui.dt(), hovered && code.contains(mouseX, mouseY), "", "#",
					code.isFocused() && value.length() != 6 && value.length() != 3, false);
			String hint = Component.translatable("rngdropfx.look.which", chosen + 1, stops().length).getString();
			UiDraw.text(graphics, ui.font(), UiDraw.ellipsize(ui.font(), hint, width), from, top + 48, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}

		/** A bar with round corners, running through the colours; null is the rainbow. */
		static void gradient(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int[] stops) {
			int[] shown = stops == null ? new int[13] : stops;
			for (int i = 0; stops == null && i < shown.length; i++) {
				shown[i] = TextLook.colorAt(null, i / (shown.length - 1.0F));
			}
			UiDraw.gradientBar(graphics, left, top, right, bottom, 4, shown);
			UiDraw.sheen(graphics, left, top, right, (top + bottom) / 2, 4, Theme.argb(0.22F, 0xFFFFFF), true);
		}

		// ----- Mouse -----

		private int handleAt(double mouseX, double mouseY) {
			int[] stops = stops();
			int barY = y + barTop(w);
			if (stops == null || mouseY < barY - 2 || mouseY >= barY + BAR + 2) {
				return -1;
			}
			for (int i = 0; i < stops.length; i++) {
				if (Math.abs(mouseX - handleX(i, stops.length)) <= 8.0) {
					return i;
				}
			}
			return -1;
		}

		private int pillAt(double mouseX, double mouseY) {
			int columns = pillColumns(w);
			for (int i = 0; i < pillHover.length; i++) {
				int left = x + PAD_X + i % columns * (PILL_WIDTH + PILL_GAP);
				int top = y + PAD_Y + 2 + i / columns * (PILL_HEIGHT + PILL_GAP);
				if (mouseX >= left && mouseX < left + PILL_WIDTH && mouseY >= top && mouseY < top + PILL_HEIGHT) {
					return i;
				}
			}
			return -1;
		}

		private Grab grabAt(double mouseX, double mouseY) {
			int top = fieldTop();
			if (stops() == null) {
				return Grab.NONE;
			}
			if (mouseX >= x + PAD_X - 2 && mouseX < x + PAD_X + FIELD_WIDTH + 2 && mouseY >= top - 2 && mouseY < top + FIELD_HEIGHT + 2) {
				return Grab.FIELD;
			}
			return mouseX >= hueLeft() - 5 && mouseX < hueRight() + 5 && mouseY >= top - 2 && mouseY < top + 15 ? Grab.HUE : Grab.NONE;
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (button != 0) {
				return false;
			}
			int[] stops = stops();
			int pill = pillAt(mouseX, mouseY);
			if (pill >= 0) {
				write(NameStyle.Preset.values()[pill].stops());
				chosen = 0;
				ui.changed();
				ui.clickSound(1.2F);
				return true;
			}
			if (inButton(1, mouseX, mouseY)) {
				add(stops);
				ui.changed();
				ui.clickSound(1.15F);
				return true;
			}
			if (inButton(0, mouseX, mouseY) && stops != null && stops.length > 1) {
				int[] next = new int[stops.length - 1];
				for (int i = 0, to = 0; i < stops.length; i++) {
					if (i != chosen) {
						next[to++] = stops[i];
					}
				}
				write(next);
				ui.changed();
				ui.clickSound(0.9F);
				return true;
			}
			int handle = handleAt(mouseX, mouseY);
			if (handle >= 0) {
				chosen = handle;
				ui.clickSound(1.0F);
				return true;
			}
			grab = grabAt(mouseX, mouseY);
			if (grab != Grab.NONE) {
				ui.startDrag(this);
				drag(ui, mouseX, mouseY);
				return true;
			}
			if (stops != null && code.contains(mouseX, mouseY)) {
				code.click(ui.font(), mouseX, codeLeft);
				ui.focus(code);
				return true;
			}
			return false;
		}

		/** One more colour, behind the chosen one: halfway to the next, so the gradient keeps its look at first. */
		private void add(int[] stops) {
			if (stops == null) {
				write(NameStyle.Preset.ICE.stops());
				chosen = 0;
				return;
			}
			if (stops.length >= TextLook.MOST_COLORS) {
				return;
			}
			List<Integer> next = new ArrayList<>(Arrays.stream(stops).boxed().toList());
			int after = chosen + 1;
			next.add(after, after < stops.length ? Theme.mix(stops[chosen], stops[after], 0.5F) : Theme.mix(stops[chosen], 0xFFFFFF, 0.5F));
			write(next.stream().mapToInt(Integer::intValue).toArray());
			chosen = after;
		}

		@Override
		void drag(RngMenuScreen ui, double mouseX, double mouseY) {
			if (grab == Grab.FIELD) {
				hsv[1] = Theme.clamp01((float) ((mouseX - x - PAD_X) / FIELD_WIDTH));
				hsv[2] = Theme.clamp01((float) (1.0 - (mouseY - fieldTop()) / FIELD_HEIGHT));
			} else if (grab == Grab.HUE) {
				hsv[0] = Math.min(0.999F, Theme.clamp01((float) ((mouseX - hueLeft()) / (hueRight() - hueLeft()))));
				if (hsv[1] < 0.05F) {
					// A white has no hue to show: it takes some colour along.
					hsv[1] = 0.6F;
				}
			} else {
				return;
			}
			hsvOf = Theme.hsv(hsv[0], hsv[1], hsv[2]);
			set(hsvOf);
			ui.changed();
		}

		@Override
		void release(RngMenuScreen ui) {
			grab = Grab.NONE;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return pillAt(mouseX, mouseY) >= 0 || handleAt(mouseX, mouseY) >= 0 || inButton(0, mouseX, mouseY) || inButton(1, mouseX, mouseY)
					|| grabAt(mouseX, mouseY) != Grab.NONE || stops() != null && code.contains(mouseX, mouseY);
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	// ----- The rows of one look -----

	/** The effects as tiles, each in the look's own colours. */
	static Tiles effects(String title, String description, String sample, Supplier<LookSettings> settings) {
		return new Tiles(title, description, sample, () -> settings.get().look(), look -> {
			List<Tile> tiles = new ArrayList<>();
			for (TextFx.Effect effect : TextFx.Effect.values()) {
				tiles.add(new Tile(Component.translatable(effect.translationKey()).getString(),
						new TextLook(look.stops(), effect, TextFx.Motion.NONE, Math.max(0.5F, look.speed()), look.bold(), look.italic(), look.underline()),
						() -> settings.get().look().effect() == effect, () -> settings.get().effect = effect.name()));
			}
			return tiles;
		});
	}

	/** The motions as tiles. */
	static Tiles motions(String title, String description, String sample, Supplier<LookSettings> settings) {
		return new Tiles(title, description, sample, () -> settings.get().look(), look -> {
			List<Tile> tiles = new ArrayList<>();
			for (TextFx.Motion motion : TextFx.Motion.values()) {
				tiles.add(new Tile(Component.translatable(motion.translationKey()).getString(),
						new TextLook(look.stops(), TextFx.Effect.NONE, motion, Math.max(0.5F, look.speed()), look.bold(), look.italic(), look.underline()),
						() -> settings.get().look().motion() == motion, () -> settings.get().motion = motion.name()));
			}
			return tiles;
		});
	}

	/** Bold, italic, underlined. */
	static Chips letters(String title, String description, Supplier<LookSettings> settings) {
		return new Chips(title, description, List.of(
				new Chip(Component.translatable("rngdropfx.look.bold").getString(), () -> settings.get().bold, () -> settings.get().bold ^= true),
				new Chip(Component.translatable("rngdropfx.look.italic").getString(), () -> settings.get().italic, () -> settings.get().italic ^= true),
				new Chip(Component.translatable("rngdropfx.look.underline").getString(), () -> settings.get().underline, () -> settings.get().underline ^= true)));
	}

	/** One of several values as chips. */
	static <T> Chips oneOf(String title, String description, List<T> values, java.util.function.Function<T, String> label, Supplier<T> getter, Consumer<T> setter) {
		return new Chips(title, description, values.stream().map(value -> new Chip(label.apply(value), () -> value.equals(getter.get()), () -> setter.accept(value))).toList());
	}
}
