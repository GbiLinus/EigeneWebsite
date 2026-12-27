package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationPreview;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.Lines;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The building blocks of the menu pages: setting rows with switches, sliders, choices and buttons. */
final class Rows {
	private Rows() {
	}

	static final int PAD_X = 10;
	static final int PAD_Y = 7;

	/** A titled group of rows, drawn as one card. */
	record Section(String label, List<Row> rows) {
	}

	/** A button inside a row. */
	record Button(String label, boolean primary, Runnable action) {
	}

	/** A coloured status line with a dot in front. */
	record Status(int color, String text) {
	}

	// ----- Shared drawing -----

	/** A text over as many lines as it needs; it is broken into lines only when it or its width changes. */
	static final class Paragraph {
		/** From one line to the next. */
		static final int LINE = 10;
		private static final int MOST = 8;
		private String text = "";
		private int width;
		private List<String> lines = List.of();

		/** Takes the text for this width; returns how high it is. */
		int set(Font font, String text, int width) {
			if (width != this.width || !text.equals(this.text)) {
				this.text = text;
				this.width = width;
				lines = wrap(font, text, width, MOST);
			}
			return lines.size() * LINE;
		}

		/** Draws it; returns the y below its last line. */
		int draw(GuiGraphicsExtractor graphics, Font font, int left, int top, int color) {
			for (String line : lines) {
				UiDraw.text(graphics, font, line, left, top, color);
				top += LINE;
			}
			return top;
		}

		/** What is missing, or null if the whole text is there. Used by the automated client test. */
		String problem() {
			return Lines.whole(text, lines) ? null : "a text is cut to " + lines;
		}
	}

	/** Word wrap for plain text; the last allowed line ends with "…" if text is left over. */
	static List<String> wrap(Font font, String text, int width, int maxLines) {
		return Lines.wrap(font::width, text, width, maxLines);
	}

	/**
	 * A pill switch. {@code t} is 0 for off and 1 for on; values in between animate the knob, which
	 * stretches while it travels, like a drop sliding over.
	 */
	static void drawSwitch(GuiGraphicsExtractor graphics, Theme.Palette palette, int x, int y, int w, int h, float t, float hover) {
		int track = Theme.mix(Theme.LINE_STRONG, palette.strong(), t);
		if (hover > 0.01F || t > 0.01F) {
			// A soft halo: the accent on hover, a faint glow of the active colour when on.
			float halo = Math.max(0.18F * hover, 0.1F * t);
			UiDraw.roundRect(graphics, x - 2, y - 2, x + w + 2, y + h + 2, h / 2 + 2, Theme.argb(halo, palette.accent()));
		}
		UiDraw.roundRect(graphics, x, y, x + w, y + h, h / 2, Theme.argb(1.0F, track));
		if (t > 0.01F) {
			// The active colour fills in behind the knob, with a light top edge.
			int fill = Math.round(x + h / 2.0F + t * (w - h));
			UiDraw.roundRect(graphics, x, y, Math.max(x + h, fill + h / 2), y + h, h / 2,
					Theme.argb(0.55F * t, Theme.mix(palette.strong(), palette.accent(), 0.5F)));
			Paint.fill(graphics, x + h / 2, y, x + w - h / 2, y + 1, Theme.argb(0.25F * t, 0xFFFFFF));
		}
		float radius = h / 2.0F - 1.5F;
		float knobX = x + h / 2.0F + t * (w - h);
		float stretch = 5.0F * 4.0F * t * (1.0F - t);
		int knobLeft = Math.round(knobX - radius - stretch / 2.0F);
		int knobRight = Math.round(knobX + radius + stretch / 2.0F);
		int knobTop = Math.round(y + h / 2.0F - radius);
		int knobBottom = Math.round(y + h / 2.0F + radius);
		int round = Math.round(radius);
		UiDraw.roundRect(graphics, knobLeft, knobTop + 1, knobRight, knobBottom + 1, round, Theme.argb(0.35F, 0x000000));
		UiDraw.roundRect(graphics, knobLeft, knobTop, knobRight, knobBottom, round, Theme.argb(1.0F, Theme.mix(Theme.TEXT_MUTED, 0xFFFFFF, t)));
	}

	static void drawButton(GuiGraphicsExtractor graphics, Font font, Theme.Palette palette, int x, int y, int w, int h, String label,
			boolean primary, float hover) {
		int fill;
		int border;
		int text;
		if (primary) {
			fill = Theme.mix(palette.strong(), palette.accent(), hover * 0.55F);
			border = Theme.mix(palette.strong(), palette.text(), 0.25F + hover * 0.25F);
			text = 0xFFFFFF;
		} else {
			fill = Theme.mix(Theme.HOVER, Theme.mix(Theme.HOVER, palette.accent(), 0.18F), hover);
			border = Theme.mix(Theme.LINE_STRONG, palette.accent(), hover * 0.65F);
			text = Theme.mix(Theme.TEXT_SUB, palette.text(), hover);
		}
		UiDraw.panel(graphics, x, y, x + w, y + h, 4, Theme.argb(1.0F, fill), Theme.argb(1.0F, border));
		if (primary) {
			Paint.fill(graphics, x + 3, y + 1, x + w - 3, y + 2, Theme.argb(0.22F, 0xFFFFFF));
		}
		String shown = UiDraw.ellipsize(font, label, w - 8);
		UiDraw.text(graphics, font, shown, x + (w - font.width(shown)) / 2, y + (h - 8) / 2, Theme.argb(1.0F, text));
	}

	static int buttonWidth(Font font, String label) {
		return font.width(label) + 18;
	}

	// ----- Rows -----

	abstract static class Row {
		final String title;
		final String description;
		int x;
		int y;
		int w;
		int h;
		float hover;

		Row(String title, String description) {
			this.title = title == null ? "" : title;
			this.description = description == null ? "" : description;
		}

		String searchText() {
			return (title + " " + description).toLowerCase(Locale.ROOT);
		}

		abstract int height(RngMenuScreen ui, int width);

		abstract void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered);

		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			return false;
		}

		void drag(RngMenuScreen ui, double mouseX, double mouseY) {
		}

		void release(RngMenuScreen ui) {
		}

		/** Whether a click at this point does something; used for the hand cursor. */
		boolean clickableAt(double mouseX, double mouseY) {
			return false;
		}

		TextInput input() {
			return null;
		}

		boolean contains(double mouseX, double mouseY) {
			return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		}

		/** Whether this row draws the hover highlight of the card. */
		boolean highlights() {
			return true;
		}

		/** What of this row does not fit if the row is so wide, or null. Used by the automated client test. */
		String problem(RngMenuScreen ui, int width) {
			return null;
		}
	}

	/** Title and description on the left, a control on the right; {@link SettingLayout} says what stands where. */
	abstract static class SettingRow extends Row {
		private SettingLayout layout;
		private int layoutWidth = -1;
		private int layoutControl = -1;
		private String layoutText = "";
		int cx;
		int cy;

		SettingRow(String title, String description) {
			super(title, description);
		}

		/** The description shown under the title; rows may change it with their value. */
		String descriptionText() {
			return description;
		}

		/** Everything {@link #descriptionText} can say. */
		List<String> descriptions() {
			return List.of(description);
		}

		abstract int controlWidth(RngMenuScreen ui);

		int controlHeight() {
			return 12;
		}

		/** How high the control is if it may be so wide at most. */
		int controlHeight(Font font, int room) {
			return controlHeight();
		}

		/** How much room the control needs at least. */
		int leastWidth(RngMenuScreen ui) {
			return controlWidth(ui);
		}

		/** Whether the control starts on the left where it stands under the texts. */
		boolean startsLeft() {
			return false;
		}

		abstract void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered);

		boolean controlContains(RngMenuScreen ui, double mouseX, double mouseY) {
			return mouseX >= cx - 2 && mouseX < cx + controlWidth(ui) + 2 && mouseY >= cy - 3 && mouseY < cy + controlHeight() + 3;
		}

		private SettingLayout layout(RngMenuScreen ui, int width) {
			int control = controlWidth(ui);
			String text = descriptionText();
			if (layout == null || width != layoutWidth || control != layoutControl || !text.equals(layoutText)) {
				layoutWidth = width;
				layoutControl = control;
				layoutText = text;
				Font font = ui.font();
				layout = SettingLayout.of(font::width, title, descriptions(), text, width, control, room -> controlHeight(font, room));
			}
			return layout;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			int room = SettingLayout.room(width);
			if (leastWidth(ui) > room) {
				return "its control is " + leastWidth(ui) + " wide, with room for " + room;
			}
			SettingLayout at = layout(ui, width);
			if (!Lines.whole(title, at.title())) {
				return "its title is cut to " + at.title();
			}
			return Lines.whole(descriptionText(), at.text()) ? null : "its description is cut to " + at.text();
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return layout(ui, width).height();
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			SettingLayout at = layout(ui, w);
			int titleColor = Theme.mix(Theme.TEXT_SUB, Theme.TEXT, 0.6F + 0.4F * hover);
			for (int i = 0; i < at.title().size(); i++) {
				UiDraw.text(graphics, font, at.title().get(i), x + PAD_X, y + at.titleTop() + i * SettingLayout.LINE, Theme.argb(1.0F, titleColor));
			}
			for (int i = 0; i < at.text().size(); i++) {
				UiDraw.text(graphics, font, at.text().get(i), x + PAD_X, y + at.textTop() + i * SettingLayout.LINE, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
			boolean left = at.place() == SettingLayout.Place.UNDER && startsLeft();
			cx = left ? x + PAD_X : x + w - PAD_X - controlWidth(ui);
			cy = y + at.controlTop();
			renderControl(graphics, ui, mouseX, mouseY, hovered);
		}
	}

	/** An on/off switch; the whole row is clickable. */
	static final class Toggle extends SettingRow {
		private final BooleanSupplier getter;
		private final Consumer<Boolean> setter;
		private float anim = -1.0F;

		Toggle(String title, String description, BooleanSupplier getter, Consumer<Boolean> setter) {
			super(title, description);
			this.getter = getter;
			this.setter = setter;
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			return 24;
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			float target = getter.getAsBoolean() ? 1.0F : 0.0F;
			anim = anim < 0.0F ? target : UiDraw.approach(anim, target, ui.dt(), 18.0F);
			drawSwitch(graphics, ui.palette(), cx, cy, 24, 12, anim, hover);
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			boolean next = !getter.getAsBoolean();
			setter.accept(next);
			ui.changed();
			ui.clickSound(next ? 1.15F : 0.9F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return true;
		}
	}

	/** Cycles through a list of values with arrows; left half goes back, right half forward. */
	static final class Choice<T> extends SettingRow {
		/** For the arrows left and right of the value's name. */
		private static final int BESIDE_NAME = 28;
		private static final int MOST_WIDE = 190;
		private final List<T> values;
		private final Supplier<T> getter;
		private final Consumer<T> setter;
		private final Function<T, String> names;
		private final ToIntFunction<T> colors;
		private Function<T, String> details;
		private float changeAnim = 1.0F;
		private int changeDirection;
		private String previousName = "";
		private int previousColor;
		private float leftHover;
		private float rightHover;
		private int wide;

		Choice(String title, String description, List<T> values, Supplier<T> getter, Consumer<T> setter, Function<T, String> names,
				ToIntFunction<T> colors) {
			super(title, description);
			this.values = values;
			this.getter = getter;
			this.setter = setter;
			this.names = names;
			this.colors = colors;
		}

		/** Shows an explanation of the selected value as the description. */
		Choice<T> withDetails(Function<T, String> details) {
			this.details = details;
			return this;
		}

		@Override
		String descriptionText() {
			return details == null ? description : details.apply(getter.get());
		}

		@Override
		List<String> descriptions() {
			return details == null ? super.descriptions() : values.stream().map(details).toList();
		}

		@Override
		String searchText() {
			StringBuilder text = new StringBuilder(super.searchText());
			for (T value : values) {
				text.append(' ').append(names.apply(value).toLowerCase(Locale.ROOT));
			}
			return text.toString();
		}

		/** All choices are equally wide, but for those with a value that needs more. */
		@Override
		int controlWidth(RngMenuScreen ui) {
			if (wide == 0) {
				int longest = 0;
				for (T value : values) {
					longest = Math.max(longest, ui.font().width(names.apply(value)));
				}
				wide = Math.max(124, Math.min(MOST_WIDE, longest + BESIDE_NAME));
			}
			return wide;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			for (T value : values) {
				if (ui.font().width(names.apply(value)) > controlWidth(ui) - BESIDE_NAME) {
					return "its value " + names.apply(value) + " is cut";
				}
			}
			return super.problem(ui, width);
		}

		@Override
		int controlHeight() {
			return 16;
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			int width = controlWidth(ui);
			boolean inside = controlContains(ui, mouseX, mouseY) && hovered;
			leftHover = UiDraw.approach(leftHover, inside && mouseX < cx + width / 2 ? 1.0F : 0.0F, ui.dt(), 16.0F);
			rightHover = UiDraw.approach(rightHover, inside && mouseX >= cx + width / 2 ? 1.0F : 0.0F, ui.dt(), 16.0F);
			changeAnim = Math.min(1.0F, changeAnim + ui.dt() / 0.28F);

			int border = Theme.mix(Theme.LINE, Theme.LINE_HOVER, Math.max(hover * 0.6F, Math.max(leftHover, rightHover)));
			UiDraw.panel(graphics, cx, cy, cx + width, cy + 16, 4, Theme.argb(1.0F, Theme.BG), Theme.argb(1.0F, border));
			int arrowY = cy + 4;
			UiDraw.text(graphics, font, "‹", cx + 6, arrowY, Theme.argb(1.0F, Theme.mix(Theme.TEXT_FAINT, ui.palette().text(), leftHover)));
			UiDraw.text(graphics, font, "›", cx + width - 6 - font.width("›"), arrowY,
					Theme.argb(1.0F, Theme.mix(Theme.TEXT_FAINT, ui.palette().text(), rightHover)));

			T value = getter.get();
			String name = UiDraw.ellipsize(font, names.apply(value), width - BESIDE_NAME);
			int color = colors.applyAsInt(value);
			// A swipe: the old value slides out to one side while the new one comes in from the other.
			float swipe = UiDraw.easeOut(changeAnim);
			float travel = width * 0.45F;
			graphics.enableScissor(cx + 12, cy, cx + width - 12, cy + 16);
			if (changeAnim < 1.0F && !previousName.isEmpty()) {
				int oldX = Math.round(cx + (width - font.width(previousName)) / 2.0F - changeDirection * travel * swipe);
				UiDraw.text(graphics, font, previousName, oldX, arrowY, Theme.argb(1.0F - swipe, previousColor));
			}
			int textX = Math.round(cx + (width - font.width(name)) / 2.0F + changeDirection * travel * (1.0F - swipe));
			UiDraw.text(graphics, font, name, textX, arrowY, Theme.argb(0.25F + 0.75F * swipe, color));
			graphics.disableScissor();
		}

		private void step(RngMenuScreen ui, int direction) {
			T current = getter.get();
			previousName = UiDraw.ellipsize(ui.font(), names.apply(current), controlWidth(ui) - BESIDE_NAME);
			previousColor = colors.applyAsInt(current);
			int index = values.indexOf(current);
			int next = Math.floorMod(index + direction, values.size());
			setter.accept(values.get(next));
			changeAnim = 0.0F;
			changeDirection = direction;
			ui.changed();
			ui.clickSound(direction > 0 ? 1.1F : 0.95F);
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			boolean back = button == 1 || (controlContains(ui, mouseX, mouseY) && mouseX < cx + controlWidth(ui) / 2.0);
			step(ui, back ? -1 : 1);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return true;
		}
	}

	/** A number slider with a value label. */
	static final class Slider extends SettingRow {
		private static final int TRACK = 100;
		private final double min;
		private final double max;
		private final double step;
		private final DoubleSupplier getter;
		private final DoubleConsumer setter;
		private final DoubleFunction<String> format;
		private boolean dragging;
		private float knobAnim;
		private float shown = Float.NaN;

		Slider(String title, String description, double min, double max, double step, DoubleSupplier getter, DoubleConsumer setter,
				DoubleFunction<String> format) {
			super(title, description);
			this.min = min;
			this.max = max;
			this.step = step;
			this.getter = getter;
			this.setter = setter;
			this.format = format;
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			return TRACK + 42;
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Theme.Palette palette = ui.palette();
			boolean overTrack = hovered && onTrack(mouseX, mouseY);
			knobAnim = UiDraw.approach(knobAnim, dragging || overTrack ? 1.0F : 0.0F, ui.dt(), 16.0F);
			double value = getter.getAsDouble();
			float fraction = (float) Math.max(0.0, Math.min(1.0, (value - min) / (max - min)));
			// The knob glides to a new value instead of jumping; while dragged it follows the mouse at once.
			shown = Float.isNaN(shown) || dragging ? fraction : UiDraw.approach(shown, fraction, ui.dt(), 16.0F);
			int trackY = cy + 4;
			UiDraw.roundRect(graphics, cx, trackY, cx + TRACK, trackY + 4, 2, Theme.argb(1.0F, Theme.LINE_STRONG));
			for (int i = 1; i < 4; i++) {
				// Faint marks at the quarters.
				Paint.fill(graphics, cx + TRACK * i / 4, trackY + 1, cx + TRACK * i / 4 + 1, trackY + 3, Theme.argb(0.35F, Theme.TEXT_FAINT));
			}
			int fill = Math.round(TRACK * shown);
			if (fill > 0) {
				UiDraw.roundRect(graphics, cx, trackY, cx + fill, trackY + 4, 2, Theme.argb(1.0F, palette.strong()));
				Paint.fillGradient(graphics, cx + 1, trackY, cx + fill, trackY + 2, Theme.argb(0.55F, palette.accent()), Theme.argb(0.0F, palette.accent()));
				if (knobAnim > 0.01F) {
					UiDraw.roundRect(graphics, cx - 1, trackY - 1, cx + fill + 1, trackY + 5, 3, Theme.argb(0.15F * knobAnim, palette.accent()));
				}
			}
			float knobX = cx + TRACK * shown;
			float radius = 4.5F + 1.2F * knobAnim + (dragging ? 0.4F : 0.0F);
			if (knobAnim > 0.01F) {
				UiDraw.circle(graphics, knobX, cy + 6.0F, radius + 3.0F, Theme.argb(0.22F * knobAnim, palette.accent()));
			}
			UiDraw.circle(graphics, knobX, cy + 6.6F, radius, Theme.argb(0.4F, 0x000000));
			UiDraw.circle(graphics, knobX, cy + 6.0F, radius, Theme.argb(1.0F, Theme.mix(Theme.TEXT, 0xFFFFFF, knobAnim)));
			UiDraw.circle(graphics, knobX, cy + 6.0F, Math.max(1.0F, radius - 2.8F), Theme.argb(0.9F * knobAnim, palette.accent()));
			String text = format.apply(value);
			Font font = ui.font();
			UiDraw.text(graphics, font, text, cx + controlWidth(ui) - font.width(text), cy + 2, Theme.argb(1.0F, palette.text()));
			if (knobAnim > 0.05F) {
				// The value in a bubble above the knob, growing in under the mouse.
				int bubbleWidth = font.width(text) + 8;
				float pop = UiDraw.easeOut(knobAnim);
				int bx = Math.round(knobX - bubbleWidth / 2.0F);
				int by = Math.round(cy - 13 + (1.0F - pop) * 4.0F);
				int bubble = Theme.argb(0.95F * pop, palette.strong());
				UiDraw.roundRect(graphics, bx, by, bx + bubbleWidth, by + 11, 3, bubble);
				Paint.fill(graphics, Math.round(knobX) - 1, by + 11, Math.round(knobX) + 1, by + 12, bubble);
				UiDraw.text(graphics, font, text, bx + 4, by + 2, Theme.argb(pop, 0xFFFFFF));
			}
		}

		private boolean onTrack(double mouseX, double mouseY) {
			return mouseX >= cx - 5 && mouseX <= cx + TRACK + 5 && mouseY >= cy - 4 && mouseY <= cy + 16;
		}

		private void apply(double mouseX) {
			double fraction = Math.max(0.0, Math.min(1.0, (mouseX - cx) / TRACK));
			double raw = min + fraction * (max - min);
			double rounded = Math.round(raw / step) * step;
			setter.accept(Math.max(min, Math.min(max, rounded)));
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (button != 0 || !onTrack(mouseX, mouseY)) {
				return false;
			}
			dragging = true;
			apply(mouseX);
			ui.changed();
			ui.startDrag(this);
			return true;
		}

		@Override
		void drag(RngMenuScreen ui, double mouseX, double mouseY) {
			if (dragging) {
				apply(mouseX);
				ui.changed();
			}
		}

		@Override
		void release(RngMenuScreen ui) {
			if (dragging) {
				dragging = false;
				ui.clickSound(1.0F);
			}
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return onTrack(mouseX, mouseY);
		}
	}

	/** One or more buttons: side by side on the right, or under the texts in as many lines as they need. */
	static final class Buttons extends SettingRow {
		private static final int HEIGHT = 16;
		private static final int BETWEEN = 4;
		private final List<Button> buttons;
		private final float[] hovers;
		/** Per button: menu time of the last click (negative: none) and where it landed. */
		private final float[] rippleTime;
		private final float[] rippleX;
		private final float[] rippleY;
		/** Per button: where it stands, seen from the control's corner, and how wide it is. */
		private final int[] lefts;
		private final int[] tops;
		private final int[] widths;

		Buttons(String title, String description, List<Button> buttons) {
			super(title, description);
			this.buttons = buttons;
			this.hovers = new float[buttons.size()];
			this.rippleTime = new float[buttons.size()];
			this.rippleX = new float[buttons.size()];
			this.rippleY = new float[buttons.size()];
			this.lefts = new int[buttons.size()];
			this.tops = new int[buttons.size()];
			this.widths = new int[buttons.size()];
			java.util.Arrays.fill(rippleTime, -1.0F);
		}

		@Override
		String searchText() {
			StringBuilder text = new StringBuilder(super.searchText());
			for (Button button : buttons) {
				text.append(' ').append(button.label().toLowerCase(Locale.ROOT));
			}
			return text.toString();
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			int width = 0;
			for (Button button : buttons) {
				width += buttonWidth(ui.font(), button.label()) + BETWEEN;
			}
			return Math.max(0, width - BETWEEN);
		}

		@Override
		int leastWidth(RngMenuScreen ui) {
			int width = 0;
			for (Button button : buttons) {
				width = Math.max(width, buttonWidth(ui.font(), button.label()));
			}
			return width;
		}

		/** Puts the buttons side by side, and the next one into another line where there is no more room. */
		@Override
		int controlHeight(Font font, int room) {
			int left = 0;
			int top = 0;
			for (int i = 0; i < buttons.size(); i++) {
				widths[i] = Math.min(room, buttonWidth(font, buttons.get(i).label()));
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

		private int buttonAt(double mouseX, double mouseY) {
			for (int i = 0; i < buttons.size(); i++) {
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
			int under = hovered ? buttonAt(mouseX, mouseY) : -1;
			for (int i = 0; i < buttons.size(); i++) {
				Button button = buttons.get(i);
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				int bx = cx + lefts[i];
				int by = cy + tops[i];
				drawButton(graphics, ui.font(), ui.palette(), bx, by, widths[i], HEIGHT, button.label(), button.primary(), hovers[i]);
				float since = rippleTime[i] < 0.0F ? -1.0F : ui.time() - rippleTime[i];
				if (since >= 0.0F && since < 0.5F) {
					float f = since / 0.5F;
					graphics.enableScissor(bx + 1, by + 1, bx + widths[i] - 1, by + HEIGHT - 1);
					UiDraw.circle(graphics, rippleX[i], rippleY[i], 4.0F + widths[i] * UiDraw.easeOut(f), Theme.argb(0.3F * (1.0F - f), 0xFFFFFF));
					graphics.disableScissor();
				}
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = buttonAt(mouseX, mouseY);
			if (index < 0 || button != 0) {
				return false;
			}
			ui.clickSound(1.0F);
			rippleTime[index] = ui.time();
			rippleX[index] = (float) mouseX;
			rippleY[index] = (float) mouseY;
			buttons.get(index).action().run();
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return buttonAt(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** A wrapped paragraph of muted text. */
	static final class Note extends Row {
		private List<String> lines = List.of();
		private int linesWidth = -1;

		Note(String text) {
			super("", text);
		}

		private List<String> lines(RngMenuScreen ui, int width) {
			if (width != linesWidth) {
				linesWidth = width;
				lines = wrap(ui.font(), description, width - PAD_X * 2, 20);
			}
			return lines;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			return Lines.whole(description, lines(ui, width)) ? null : "the note is cut to " + lines(ui, width);
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return lines(ui, width).size() * 10 - 1 + PAD_Y * 2;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			List<String> text = lines(ui, w);
			for (int i = 0; i < text.size(); i++) {
				UiDraw.text(graphics, ui.font(), text.get(i), x + PAD_X, y + PAD_Y + i * 10, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** A sign between two strips of hazard tape: this page is not finished yet. */
	static final class Planned extends Row {
		private static final int TAPE = 8;
		private static final int YELLOW = 0xFFC52E;
		private static final int BLACK = 0x17120A;
		private List<String> lines = List.of();
		private int linesWidth = -1;

		Planned(String title, String text) {
			super(title, text);
		}

		private List<String> lines(RngMenuScreen ui, int width) {
			if (width != linesWidth) {
				linesWidth = width;
				lines = wrap(ui.font(), description, width - PAD_X * 2 - 26, 8);
			}
			return lines;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			return Lines.whole(description, lines(ui, width)) ? null : "the sign's text is cut to " + lines(ui, width);
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 2 * TAPE + 2 * PAD_Y + 14 + lines(ui, width).size() * 10;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			tape(graphics, y + 1);
			tape(graphics, y + h - TAPE - 1);
			int top = y + TAPE + PAD_Y;
			// The sign: a triangle with an exclamation mark.
			float left = x + PAD_X;
			Paint.triangle(graphics, left + 9.0F, top - 1.0F, left - 1.0F, top + 18.0F, left + 19.0F, top + 18.0F, Theme.argb(1.0F, YELLOW));
			Paint.rect(graphics, left + 8.0F, top + 6.0F, left + 10.0F, top + 12.0F, Theme.argb(1.0F, BLACK));
			Paint.rect(graphics, left + 8.0F, top + 14.0F, left + 10.0F, top + 16.0F, Theme.argb(1.0F, BLACK));
			UiDraw.text(graphics, ui.font(), title, x + PAD_X + 26, top + 1, Theme.argb(1.0F, YELLOW));
			List<String> text = lines(ui, w);
			for (int i = 0; i < text.size(); i++) {
				UiDraw.text(graphics, ui.font(), text.get(i), x + PAD_X + 26, top + 14 + i * 10, Theme.argb(1.0F, Theme.TEXT_SUB));
			}
		}

		private void tape(GuiGraphicsExtractor graphics, int top) {
			int left = x + 2;
			int right = x + w - 2;
			Paint.fill(graphics, left, top, right, top + TAPE, Theme.argb(1.0F, BLACK));
			// Stripes in steps of two pixels, so they are as blocky as the rest.
			for (int row = 0; row < TAPE; row += 2) {
				for (int at = left - 24 + TAPE - row; at < right; at += 24) {
					int from = Math.max(left, at);
					int to = Math.min(right, at + 12);
					if (to > from) {
						Paint.fill(graphics, from, top + row, to, top + row + 2, Theme.argb(1.0F, YELLOW));
					}
				}
			}
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** Two labelled on/off switches in one row, e.g. fullscreen and hide chat for one animation. */
	static final class SwitchPair extends SettingRow {
		/** One switch of the pair. */
		record Switch(String label, BooleanSupplier getter, Consumer<Boolean> setter) {
		}

		private static final int GAP = 12;
		private final Switch[] switches;
		private final float[] anims = {-1.0F, -1.0F};
		private final float[] hovers = new float[2];
		/** Right edge of the control, from the last frame; for the hand cursor. */
		private int right = Integer.MIN_VALUE;

		SwitchPair(String title, String description, Switch first, Switch second) {
			super(title, description);
			this.switches = new Switch[] {first, second};
		}

		@Override
		String searchText() {
			return super.searchText() + " " + switches[0].label().toLowerCase(Locale.ROOT) + " " + switches[1].label().toLowerCase(Locale.ROOT);
		}

		private static int partWidth(Font font, Switch part) {
			return font.width(part.label()) + 5 + 24;
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			return partWidth(ui.font(), switches[0]) + GAP + partWidth(ui.font(), switches[1]);
		}

		private int partAt(RngMenuScreen ui, double mouseX, double mouseY) {
			if (mouseY < cy - 3 || mouseY >= cy + 15 || mouseX < cx - 2) {
				return -1;
			}
			int first = partWidth(ui.font(), switches[0]);
			if (mouseX < cx + first + GAP / 2) {
				return 0;
			}
			return mouseX < cx + controlWidth(ui) + 2 ? 1 : -1;
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			int under = hovered ? partAt(ui, mouseX, mouseY) : -1;
			int x = cx;
			for (int i = 0; i < 2; i++) {
				Switch part = switches[i];
				boolean on = part.getter().getAsBoolean();
				float target = on ? 1.0F : 0.0F;
				anims[i] = anims[i] < 0.0F ? target : UiDraw.approach(anims[i], target, ui.dt(), 18.0F);
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				int labelColor = Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, Math.max(anims[i] * 0.6F, hovers[i]));
				UiDraw.text(graphics, font, part.label(), x, cy + 2, Theme.argb(1.0F, labelColor));
				int switchX = x + font.width(part.label()) + 5;
				drawSwitch(graphics, ui.palette(), switchX, cy, 24, 12, anims[i], hovers[i]);
				x += partWidth(font, part) + GAP;
			}
			right = x - GAP;
		}

		/** Centre of one switch, from the last frame. */
		int[] switchCenter(RngMenuScreen ui, int index) {
			int x = cx + (index == 0 ? 0 : partWidth(ui.font(), switches[0]) + GAP);
			return new int[] {x + ui.font().width(switches[index].label()) + 5 + 12, cy + 6};
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = partAt(ui, mouseX, mouseY);
			if (index < 0 || button != 0) {
				return false;
			}
			Switch part = switches[index];
			boolean next = !part.getter().getAsBoolean();
			part.setter().accept(next);
			ui.changed();
			ui.clickSound(next ? 1.15F : 0.9F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return mouseY >= cy - 3 && mouseY < cy + 15 && mouseX >= cx - 2 && mouseX < right + 2;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/**
	 * A small screen that plays a cutscene, a film or a Dragon Crash right in the menu. It has the
	 * shape of the game window, so the animation looks as it will in the game.
	 */
	static final class PreviewStage extends Row {
		private static final int MAX_HEIGHT = 200;
		private final AnimationPreview preview;

		PreviewStage(String title, AnimationPreview preview) {
			super(title, "");
			this.preview = preview;
		}

		/** Width and height of the frame for a row of this width. */
		private static int[] frameSize(RngMenuScreen ui, int rowWidth) {
			float screenWidth = Math.max(1, ui.width);
			float screenHeight = Math.max(1, ui.height);
			int width = Math.max(40, rowWidth - PAD_X * 2);
			int height = Math.round(width * screenHeight / screenWidth);
			if (height > MAX_HEIGHT) {
				height = MAX_HEIGHT;
				width = Math.round(height * screenWidth / screenHeight);
			}
			return new int[] {width, height};
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return frameSize(ui, width)[1] + PAD_Y * 2;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			Theme.Palette palette = ui.palette();
			int[] size = frameSize(ui, w);
			int left = x + (w - size[0]) / 2;
			int top = y + PAD_Y;
			int right = left + size[0];
			int bottom = top + size[1];

			// A night sky with a horizon, so the animation has something to stand on.
			UiDraw.roundRect(graphics, left, top, right, bottom, 6, Theme.argb(1.0F, Theme.BG_DEEP));
			Paint.fillGradient(graphics, left + 1, top + 1, right - 1, bottom - 1, Theme.argb(1.0F, 0x182238), Theme.argb(1.0F, 0x06080F));
			int horizon = top + Math.round(size[1] * 0.72F);
			Paint.fillGradient(graphics, left + 1, horizon, right - 1, bottom - 1, Theme.argb(0.5F, 0x101A14), Theme.argb(0.8F, 0x05080A));
			Paint.fill(graphics, left + 1, horizon, right - 1, horizon + 1, Theme.argb(0.25F, palette.accent()));
			for (int i = 0; i < 24; i++) {
				int sx = left + 4 + (int) ((i * 73L + 17) % Math.max(1, size[0] - 8));
				int sy = top + 3 + (int) ((i * 41L + 11) % Math.max(1, horizon - top - 6));
				float twinkle = 0.25F + 0.25F * (float) Math.sin(ui.time() * 1.7F + i);
				Paint.fill(graphics, sx, sy, sx + 1, sy + 1, Theme.argb(twinkle, 0xFFFFFF));
			}

			preview.render(graphics, font, left, top, size[0], size[1]);

			if (preview.isPlaying()) {
				String chip = Component.translatable("rngdropfx.menu.preview.kind." + preview.kind().name().toLowerCase(Locale.ROOT)).getString();
				int chipWidth = UiDraw.labelWidth(font, chip) + 12;
				UiDraw.panel(graphics, left + 6, top + 6, left + 6 + chipWidth, top + 19, 6, Theme.argb(0.55F, Theme.BG_DEEP),
						Theme.argb(0.6F, palette.accent()));
				UiDraw.label(graphics, font, chip, left + 12, top + 9, Theme.argb(1.0F, palette.text()));
				float progress = Math.max(0.0F, preview.progress());
				Paint.fill(graphics, left + 1, bottom - 3, right - 1, bottom - 1, Theme.argb(0.5F, Theme.LINE));
				Paint.fill(graphics, left + 1, bottom - 3, left + 1 + Math.round((size[0] - 2) * progress), bottom - 1, Theme.argb(1.0F, palette.accent()));
			} else {
				String idle = Component.translatable("rngdropfx.menu.preview.idle").getString();
				int cx = (left + right) / 2;
				int cy = (top + bottom) / 2 - 8;
				float pulse = 0.6F + 0.4F * (float) Math.sin(ui.time() * 2.2F);
				UiDraw.circle(graphics, cx, cy, 11.0F, Theme.argb(0.18F + 0.1F * pulse, palette.accent()));
				for (int row = -5; row <= 5; row++) {
					int half = 5 - Math.abs(row);
					Paint.fill(graphics, cx - 3, cy + row, cx - 3 + half * 2 + 1, cy + row + 1, Theme.argb(0.9F, palette.text()));
				}
				UiDraw.text(graphics, font, idle, cx - font.width(idle) / 2, cy + 18, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
			UiDraw.roundBorder(graphics, left, top, right, bottom, 6,
					Theme.argb(1.0F, preview.isPlaying() ? Theme.mix(Theme.LINE_STRONG, palette.accent(), 0.5F) : Theme.LINE_STRONG));
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** Live status lines, each with a coloured dot. */
	static final class StatusList extends Row {
		/** From the last line of one status to the first of the next. */
		private static final int BETWEEN = 3;
		private final Supplier<List<Status>> statuses;
		/** What was last shown, broken into lines for this width. */
		private List<Status> list = List.of();
		private List<List<String>> lines = List.of();
		private int linesWidth = -1;

		StatusList(String title, Supplier<List<Status>> statuses) {
			super(title, "");
			this.statuses = statuses;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			read(ui.font(), width);
			for (int i = 0; i < list.size(); i++) {
				if (!Lines.whole(list.get(i).text(), lines.get(i))) {
					return "a status is cut to " + lines.get(i);
				}
			}
			return null;
		}

		private void read(Font font, int width) {
			List<Status> now = statuses.get();
			if (width != linesWidth || !now.equals(list)) {
				linesWidth = width;
				list = now;
				lines = now.stream().map(status -> wrap(font, status.text(), width - PAD_X * 2 - 12, 8)).toList();
			}
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			read(ui.font(), width);
			int height = PAD_Y * 2 - BETWEEN - 1;
			for (List<String> status : lines) {
				height += status.size() * 10 + BETWEEN;
			}
			return height;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int lineY = y + PAD_Y;
			for (int i = 0; i < list.size(); i++) {
				int color = list.get(i).color();
				UiDraw.circle(graphics, x + PAD_X + 3.0F, lineY + 4.0F, 3.5F, Theme.argb(0.25F, color));
				UiDraw.circle(graphics, x + PAD_X + 3.0F, lineY + 4.0F, 2.0F, Theme.argb(1.0F, color));
				for (String line : lines.get(i)) {
					UiDraw.text(graphics, ui.font(), line, x + PAD_X + 12, lineY, Theme.argb(1.0F, Theme.TEXT_SUB));
					lineY += 10;
				}
				lineY += BETWEEN;
			}
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** A row of item tiles, showing the pictures with the current settings. */
	static final class ItemPreview extends Row {
		private static final int TILE = 30;
		private static final int GAP = 8;
		private final List<String> items;
		private final float[] hovers;

		ItemPreview(String title, List<String> items) {
			super(title, String.join(" ", items));
			this.items = items;
			this.hovers = new float[items.size()];
		}

		private int columns() {
			return Math.max(1, (w - PAD_X * 2 + GAP) / (TILE + GAP));
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			int columns = Math.max(1, (width - PAD_X * 2 + GAP) / (TILE + GAP));
			int rows = (items.size() + columns - 1) / columns;
			return rows * (TILE + GAP) - GAP + PAD_Y * 2 + 2;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int columns = columns();
			for (int i = 0; i < items.size(); i++) {
				int tx = x + PAD_X + (i % columns) * (TILE + GAP);
				int ty = y + PAD_Y + 1 + (i / columns) * (TILE + GAP);
				boolean over = hovered && mouseX >= tx && mouseX < tx + TILE && mouseY >= ty && mouseY < ty + TILE;
				hovers[i] = UiDraw.approach(hovers[i], over ? 1.0F : 0.0F, ui.dt(), 14.0F);
				int lift = Math.round(hovers[i] * 2.0F);
				UiDraw.panel(graphics, tx, ty - lift, tx + TILE, ty + TILE - lift, 5, Theme.argb(1.0F, Theme.mix(Theme.BG, Theme.HOVER, hovers[i])),
						Theme.argb(1.0F, Theme.mix(Theme.LINE, ui.palette().accent(), hovers[i] * 0.7F)));
				ItemImages.draw(graphics, items.get(i), Stacks.of(Items.BARRIER), tx + TILE / 2.0F, ty - lift + TILE / 2.0F, 20.0F);
				if (over) {
					ui.tooltip(Component.literal(items.get(i)), mouseX, mouseY);
				}
			}
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** The accent presets as colour swatches. */
	static final class Swatches extends Row {
		private static final int SIZE = 20;
		private static final int GAP = 8;
		private final float[] hovers = new float[Theme.PRESETS.size()];
		private final float[] selected = new float[Theme.PRESETS.size()];

		Swatches(String title) {
			super(title, presetNames());
		}

		private static String presetNames() {
			StringBuilder names = new StringBuilder();
			for (Theme.Preset preset : Theme.PRESETS) {
				names.append(Component.translatable(preset.translationKey()).getString()).append(' ');
			}
			return names.toString();
		}

		private static int columns(int width) {
			return Math.max(1, (width - PAD_X * 2 + GAP) / (SIZE + GAP));
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			int rows = (Theme.PRESETS.size() + columns(width) - 1) / columns(width);
			return PAD_Y + 3 + rows * (SIZE + GAP) - GAP + 8 + 9 + PAD_Y;
		}

		private int swatchAt(double mouseX, double mouseY) {
			int columns = columns(w);
			for (int i = 0; i < Theme.PRESETS.size(); i++) {
				int sx = x + PAD_X + (i % columns) * (SIZE + GAP);
				int sy = y + PAD_Y + 3 + (i / columns) * (SIZE + GAP);
				if (mouseX >= sx - 2 && mouseX < sx + SIZE + 2 && mouseY >= sy - 2 && mouseY < sy + SIZE + 2) {
					return i;
				}
			}
			return -1;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int columns = columns(w);
			int current = ui.configuredAccent();
			int under = hovered ? swatchAt(mouseX, mouseY) : -1;
			for (int i = 0; i < Theme.PRESETS.size(); i++) {
				Theme.Preset preset = Theme.PRESETS.get(i);
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				selected[i] = UiDraw.approach(selected[i], preset.rgb() == current ? 1.0F : 0.0F, ui.dt(), 14.0F);
				int sx = x + PAD_X + (i % columns) * (SIZE + GAP);
				int sy = y + PAD_Y + 3 + (i / columns) * (SIZE + GAP) - Math.round(hovers[i] * 2.0F);
				if (selected[i] > 0.01F) {
					UiDraw.roundBorder(graphics, sx - 3, sy - 3, sx + SIZE + 3, sy + SIZE + 3, 8, Theme.argb(selected[i], Theme.TEXT));
				} else if (hovers[i] > 0.01F) {
					UiDraw.roundBorder(graphics, sx - 3, sy - 3, sx + SIZE + 3, sy + SIZE + 3, 8, Theme.argb(0.5F * hovers[i], preset.rgb()));
				}
				UiDraw.roundRect(graphics, sx, sy, sx + SIZE, sy + SIZE, 6, Theme.argb(1.0F, preset.rgb()));
				Paint.fillGradient(graphics, sx + 2, sy + 1, sx + SIZE - 2, sy + SIZE / 2, Theme.argb(0.28F, 0xFFFFFF), Theme.argb(0.0F, 0xFFFFFF));
				if (selected[i] > 0.01F) {
					UiDraw.circle(graphics, sx + SIZE / 2.0F, sy + SIZE / 2.0F, 2.5F * selected[i], Theme.argb(selected[i], 0xFFFFFF));
				}
			}
			int rows = (Theme.PRESETS.size() + columns - 1) / columns;
			int captionY = y + PAD_Y + 3 + rows * (SIZE + GAP) - GAP + 8;
			int shown = under >= 0 ? under : Theme.presetIndex(current);
			String name;
			int rgb;
			if (shown >= 0) {
				name = Component.translatable(Theme.PRESETS.get(shown).translationKey()).getString();
				rgb = Theme.PRESETS.get(shown).rgb();
			} else {
				name = Component.translatable("rngdropfx.theme.custom").getString();
				rgb = current;
			}
			Font font = ui.font();
			UiDraw.text(graphics, font, name, x + PAD_X, captionY, Theme.argb(1.0F, Theme.TEXT));
			UiDraw.text(graphics, font, Theme.toHex(rgb), x + PAD_X + font.width(name) + 6, captionY, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = swatchAt(mouseX, mouseY);
			if (index < 0) {
				return false;
			}
			ui.setAccent(Theme.PRESETS.get(index).rgb(), true);
			ui.clickSound(1.2F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return swatchAt(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** Hue, saturation or brightness of the accent, with a gradient track. */
	static final class HsvSlider extends SettingRow {
		private static final int TRACK = 100;
		private final int channel;
		private boolean dragging;
		private float knobAnim;

		HsvSlider(String title, String description, int channel) {
			super(title, description);
			this.channel = channel;
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			return TRACK + 36;
		}

		private int colorAt(float[] hsv, float t) {
			return switch (channel) {
				case 0 -> Theme.hsv(t, Math.max(0.55F, hsv[1]), Math.max(0.8F, hsv[2]));
				case 1 -> Theme.hsv(hsv[0], t, Math.max(0.35F, hsv[2]));
				default -> Theme.hsv(hsv[0], hsv[1], t);
			};
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			float[] hsv = ui.workingHsv();
			boolean over = hovered && onTrack(mouseX, mouseY);
			knobAnim = UiDraw.approach(knobAnim, dragging || over ? 1.0F : 0.0F, ui.dt(), 16.0F);
			int trackY = cy + 3;
			for (int i = 0; i < TRACK; i += 2) {
				int inset = i == 0 || i >= TRACK - 2 ? 1 : 0;
				int color = colorAt(hsv, (i + 1.0F) / TRACK);
				Paint.fill(graphics, cx + i, trackY + inset, cx + i + 2, trackY + 6 - inset, Theme.argb(1.0F, color));
			}
			float knobX = cx + TRACK * hsv[channel];
			if (knobAnim > 0.01F) {
				UiDraw.circle(graphics, knobX, cy + 6.0F, 7.5F, Theme.argb(0.25F * knobAnim, Theme.TEXT));
			}
			UiDraw.circle(graphics, knobX, cy + 6.5F, 5.0F, Theme.argb(0.45F, 0x000000));
			UiDraw.circle(graphics, knobX, cy + 6.0F, 5.0F, Theme.argb(1.0F, Theme.TEXT));
			UiDraw.circle(graphics, knobX, cy + 6.0F, 3.0F, Theme.argb(1.0F, Theme.hsv(hsv[0], hsv[1], hsv[2])));
			String text = channel == 0 ? Math.round(hsv[0] * 360.0F) % 360 + "°" : Math.round(hsv[channel] * 100.0F) + "%";
			Font font = ui.font();
			UiDraw.text(graphics, font, text, cx + controlWidth(ui) - font.width(text), cy + 2, Theme.argb(1.0F, ui.palette().text()));
		}

		private boolean onTrack(double mouseX, double mouseY) {
			return mouseX >= cx - 5 && mouseX <= cx + TRACK + 5 && mouseY >= cy - 4 && mouseY <= cy + 16;
		}

		private void apply(RngMenuScreen ui, double mouseX) {
			float t = (float) Math.max(0.0, Math.min(1.0, (mouseX - cx) / TRACK));
			if (channel == 0) {
				t = Math.min(t, 0.999F);
			}
			ui.setHsvChannel(channel, t);
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (button != 0 || !onTrack(mouseX, mouseY)) {
				return false;
			}
			dragging = true;
			apply(ui, mouseX);
			ui.startDrag(this);
			return true;
		}

		@Override
		void drag(RngMenuScreen ui, double mouseX, double mouseY) {
			if (dragging) {
				apply(ui, mouseX);
			}
		}

		@Override
		void release(RngMenuScreen ui) {
			dragging = false;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return onTrack(mouseX, mouseY);
		}
	}

	/** The accent as a hex code that can be typed or pasted. */
	static final class HexInput extends SettingRow {
		private final TextInput input;
		private int textLeft;

		HexInput(String title, String description, RngMenuScreen owner) {
			super(title, description);
			this.input = new TextInput(7, codePoint -> Character.digit(codePoint, 16) >= 0, text -> {
				if (text.length() == 6 || text.length() == 3) {
					Theme.parseHex(text).ifPresent(rgb -> owner.setAccent(rgb, true));
				}
			});
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			return 16 + 6 + 70;
		}

		@Override
		int controlHeight() {
			return 16;
		}

		@Override
		TextInput input() {
			return input;
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int accent = ui.configuredAccent();
			UiDraw.panel(graphics, cx, cy, cx + 16, cy + 16, 4, Theme.argb(1.0F, accent), Theme.argb(0.35F, 0xFFFFFF));
			if (!input.isFocused()) {
				input.setValue(Theme.toHex(accent).substring(1));
			}
			input.x = cx + 22;
			input.y = cy;
			input.width = 70;
			input.height = 16;
			String value = input.value();
			boolean invalid = input.isFocused() && !(value.length() == 6 || value.length() == 3);
			textLeft = input.render(graphics, ui.font(), ui.palette(), ui.dt(), hovered && input.contains(mouseX, mouseY), "", "#", invalid,
					false);
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (!input.contains(mouseX, mouseY)) {
				return false;
			}
			input.click(ui.font(), mouseX, textLeft);
			ui.focus(input);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return input.contains(mouseX, mouseY);
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** A colour as a swatch and a hex field, for any colour setting stored as "#RRGGBB". */
	static final class ColorInput extends SettingRow {
		private final TextInput input;
		private final java.util.function.Supplier<String> getter;
		private int textLeft;

		ColorInput(String title, String description, java.util.function.Supplier<String> getter, java.util.function.Consumer<String> setter,
				RngMenuScreen owner) {
			super(title, description);
			this.getter = getter;
			this.input = new TextInput(7, codePoint -> Character.digit(codePoint, 16) >= 0, text -> {
				if (text.length() == 6 || text.length() == 3) {
					Theme.parseHex(text).ifPresent(rgb -> {
						setter.accept(Theme.toHex(rgb));
						owner.changed();
					});
				}
			});
		}

		private int color() {
			return Theme.parseHex(getter.get() == null ? "" : getter.get()).orElse(0xFFFFFF);
		}

		@Override
		int controlWidth(RngMenuScreen ui) {
			return 16 + 6 + 70;
		}

		@Override
		int controlHeight() {
			return 16;
		}

		@Override
		TextInput input() {
			return input;
		}

		@Override
		void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			int color = color();
			UiDraw.panel(graphics, cx, cy, cx + 16, cy + 16, 4, Theme.argb(1.0F, color), Theme.argb(0.35F, 0xFFFFFF));
			if (!input.isFocused()) {
				input.setValue(Theme.toHex(color).substring(1));
			}
			input.x = cx + 22;
			input.y = cy;
			input.width = 70;
			input.height = 16;
			String value = input.value();
			boolean invalid = input.isFocused() && !(value.length() == 6 || value.length() == 3);
			textLeft = input.render(graphics, ui.font(), ui.palette(), ui.dt(), hovered && input.contains(mouseX, mouseY), "", "#", invalid, false);
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (!input.contains(mouseX, mouseY)) {
				return false;
			}
			input.click(ui.font(), mouseX, textLeft);
			ui.focus(input);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return input.contains(mouseX, mouseY);
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** How your name looks in the chat: as everyone sees it, and in your colours as only you see it. */
	static final class NamePreview extends Row {
		NamePreview(String title) {
			super(title, "");
		}

		@Override
		boolean highlights() {
			return false;
		}

		/** The line in chat; {@code above} puts the labels over the two lines, where there is no room beside them. */
		private record Shown(Component plain, Component own, String others, String yours, int labels, boolean above) {
			static Shown of(Font font, int room) {
				String name = dev.rngdropfx.chat.NameStyle.ownName();
				if (name.isEmpty()) {
					name = "Steve";
				}
				String others = Component.translatable("rngdropfx.name_style.others").getString();
				String yours = Component.translatable("rngdropfx.name_style.yours").getString();
				int labels = Math.max(font.width(others), font.width(yours)) + 8;
				Component plain = line(name, "rngdropfx.name_style.sample");
				boolean above = labels + font.width(plain) > room;
				if (above && font.width(plain) > room) {
					plain = line(name, "rngdropfx.name_style.sample_short");
				}
				return new Shown(plain, dev.rngdropfx.chat.NameStyle.preview(plain, name), others, yours, labels, above);
			}

			private static Component line(String name, String sample) {
				net.minecraft.network.chat.MutableComponent line = Component.empty();
				line.append(Component.literal("[96] ").withColor(0xFFFF55));
				line.append(Component.literal("[MVP").withColor(0x55FFFF));
				line.append(Component.literal("+").withColor(0xFF55FF));
				line.append(Component.literal("] " + name).withColor(0x55FFFF));
				line.append(Component.literal(": " + Component.translatable(sample).getString()).withColor(0xFFFFFF));
				return line;
			}

			int height() {
				return above ? 56 : 34;
			}
		}

		private static int room(int width) {
			return width - PAD_X * 2 - 10;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			Shown shown = Shown.of(ui.font(), room(width));
			int wide = ui.font().width(shown.plain()) + (shown.above() ? 0 : shown.labels());
			return wide > room(width) ? "the preview of the name is " + wide + " wide" : null;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return PAD_Y * 2 + Shown.of(ui.font(), room(width)).height();
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			Shown shown = Shown.of(font, room(w));
			int left = x + PAD_X + 5;
			int top = y + PAD_Y;
			UiDraw.roundRect(graphics, x + PAD_X, top, x + w - PAD_X, top + shown.height(), 4, 0x90000000);
			int faint = Theme.argb(1.0F, Theme.TEXT_FAINT);
			int second = top + (shown.above() ? 31 : 20);
			int beside = shown.above() ? 0 : shown.labels();
			int below = shown.above() ? 11 : 0;
			UiDraw.text(graphics, font, shown.others(), left, top + 5, faint);
			graphics.text(font, shown.plain(), left + beside, top + 5 + below, 0xFFFFFFFF, true);
			UiDraw.text(graphics, font, shown.yours(), left, second, faint);
			graphics.text(font, shown.own(), left + beside, second + below, 0xFFFFFFFF, true);
		}
	}

	/** An item's tooltip as Hypixel sends it, with the maxed enchantments in the chosen colours. */
	static final class EnchantPreview extends Row {
		private static final int BLUE = 0x5555FF;
		/** Name and level, line by line; the first line holds the ultimate enchantment. */
		private static final String[][] LINES = {{"Ultimate Wise V", "Cleave VI", "Critical VII"}, {"Cubism V", "Ender Slayer VII", "Giant Killer VII"},
				{"Life Steal V", "Looting IV", "Sharpness VII"}, {"Smite VI", "Thunderlord VII", "Vampirism VI"}};

		EnchantPreview(String title) {
			super(title, "");
		}

		@Override
		boolean highlights() {
			return false;
		}

		private static Component line(int index) {
			net.minecraft.network.chat.MutableComponent line = Component.empty();
			for (int i = 0; i < LINES[index].length; i++) {
				boolean ultimate = index == 0 && i == 0;
				net.minecraft.network.chat.MutableComponent part = Component.literal(LINES[index][i]).withColor(ultimate ? 0xFF55FF : BLUE);
				line.append(ultimate ? part.withStyle(net.minecraft.ChatFormatting.BOLD) : part);
				if (i < LINES[index].length - 1) {
					line.append(Component.literal(", ").withColor(BLUE));
				}
			}
			return line;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return PAD_Y * 2 + 76;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			dev.rngdropfx.config.RngConfig config = dev.rngdropfx.config.RngConfig.get();
			int width = 0;
			List<Component> lines = new ArrayList<>();
			for (int i = 0; i < LINES.length; i++) {
				Component line = line(i);
				if (dev.rngdropfx.tools.MaxEnchants.Mode.parse(config.maxEnchants) != dev.rngdropfx.tools.MaxEnchants.Mode.OFF) {
					line = dev.rngdropfx.tools.MaxEnchants.color(line, "SWORD", i + 3, dev.rngdropfx.tools.MaxEnchants.seconds(), config);
				}
				lines.add(line);
				width = Math.max(width, font.width(line));
			}
			width = Math.min(w - PAD_X * 2, width + 14);
			int left = x + (w - width) / 2;
			int top = y + PAD_Y;
			// The game's own tooltip: near black with a violet frame.
			UiDraw.roundRect(graphics, left, top, left + width, top + 76, 2, 0xF0100010);
			UiDraw.roundBorder(graphics, left + 1, top + 1, left + width - 1, top + 75, 2, 0x905000FF);
			graphics.enableScissor(left, top, left + width - 3, top + 76);
			graphics.text(font, Component.literal("Heroic Hyperion ").withColor(0xFF55FF).append(Component.literal("✪✪✪✪✪").withColor(0xFFAA00)), left + 7, top + 6,
					0xFFFFFFFF, true);
			graphics.text(font, Component.literal("Damage: ").withColor(0xAAAAAA).append(Component.literal("+345").withColor(0xFF5555)), left + 7, top + 17,
					0xFFFFFFFF, true);
			for (int i = 0; i < lines.size(); i++) {
				graphics.text(font, lines.get(i), left + 7, top + 31 + i * 10, 0xFFFFFFFF, true);
			}
			graphics.disableScissor();
		}
	}

	/** A small live mock-up of the banner and the controls in the current colours. */
	static final class ThemePreview extends Row {
		ThemePreview(String title) {
			super(title, "");
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return 74 + PAD_Y * 2;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			Theme.Palette palette = ui.palette();
			int bannerWidth = Math.min(196, w - PAD_X * 2);
			int left = x + PAD_X;
			int top = y + PAD_Y;
			int right = left + bannerWidth;
			int bottom = top + 74;

			// Banner mock-up.
			int tierColor = DropTier.CRAZY_RARE.color();
			UiDraw.roundRect(graphics, left, top, right, bottom, 6, Theme.argb(1.0F, Theme.BG));
			Paint.fillGradient(graphics, left + 1, top + 2, right - 1, top + 30, Theme.argb(0.16F, tierColor), Theme.argb(0.0F, tierColor));
			UiDraw.roundBorder(graphics, left, top, right, bottom, 6, Theme.argb(1.0F, Theme.LINE_STRONG));
			UiDraw.accentLine(graphics, left + 4, right - 4, top, 1.0F, palette.accent());
			String headline = Component.translatable("rngdropfx.theme.preview_headline").getString();
			UiDraw.text(graphics, font, headline, left + (bannerWidth - font.width(headline)) / 2, top + 8, Theme.argb(1.0F, tierColor));
			String item = "Judgement Core";
			int rowWidth = 18 + font.width(item);
			int rowX = left + (bannerWidth - rowWidth) / 2;
			ItemImages.draw(graphics, item, Stacks.of(Items.NETHER_STAR), rowX + 7.0F, top + 28.0F, 14.0F);
			UiDraw.text(graphics, font, item, rowX + 18, top + 24, Theme.argb(1.0F, 0xFFAA00));
			String sub = Component.translatable("rngdropfx.category.slayer_revenant").getString();
			UiDraw.text(graphics, font, sub, left + (bannerWidth - font.width(sub)) / 2, top + 40, Theme.argb(1.0F, Theme.TEXT_SUB));
			float progress = 0.5F + 0.5F * (float) Math.sin(ui.time() * 0.8F);
			Paint.fill(graphics, left + 10, bottom - 10, right - 10, bottom - 8, Theme.argb(1.0F, Theme.LINE));
			Paint.fill(graphics, left + 10, bottom - 10, left + 10 + Math.round((bannerWidth - 20) * progress), bottom - 8,
					Theme.argb(1.0F, palette.accent()));

			// Controls in the current colours.
			int controlsLeft = right + 14;
			if (controlsLeft + 110 > x + w - PAD_X) {
				return;
			}
			drawSwitch(graphics, palette, controlsLeft, top + 6, 24, 12, 1.0F, 0.0F);
			drawSwitch(graphics, palette, controlsLeft + 30, top + 6, 24, 12, 0.0F, 0.0F);
			String chip = Component.translatable("rngdropfx.theme.preview_chip").getString();
			int chipWidth = font.width(chip) + 12;
			UiDraw.panel(graphics, controlsLeft, top + 26, controlsLeft + chipWidth, top + 39, 6, Theme.argb(0.15F, palette.accent()),
					Theme.argb(0.4F, palette.accent()));
			UiDraw.text(graphics, font, chip, controlsLeft + 6, top + 29, Theme.argb(1.0F, palette.text()));
			String button = Component.translatable("rngdropfx.theme.preview_button").getString();
			drawButton(graphics, font, palette, controlsLeft, top + 46, buttonWidth(font, button), 16, button, true, 0.0F);
			int trackX = controlsLeft + buttonWidth(font, button) + 8;
			int trackEnd = Math.min(x + w - PAD_X, trackX + 60);
			if (trackEnd - trackX > 20) {
				UiDraw.roundRect(graphics, trackX, top + 52, trackEnd, top + 56, 2, Theme.argb(1.0F, Theme.LINE_STRONG));
				int knob = trackX + Math.round((trackEnd - trackX) * 0.6F);
				UiDraw.roundRect(graphics, trackX, top + 52, knob, top + 56, 2, Theme.argb(1.0F, palette.accent()));
				UiDraw.circle(graphics, knob, top + 54.0F, 4.5F, Theme.argb(1.0F, Theme.TEXT));
			}
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** All drop categories as a grid of small switches. */
	static final class CategoryGrid extends Row {
		private static final int CELL_HEIGHT = 26;
		private final List<Cell> cells;
		private final float[] hovers;
		private final float[] anims;

		/**
		 * One switch of the grid.
		 *
		 * @param image  the name of an item picture to show instead of {@code icon}, or null
		 * @param getter null for a cell without a switch: a click only calls {@code setter}
		 */
		record Cell(String name, ItemStack icon, String image, int color, BooleanSupplier getter, Consumer<Boolean> setter) {
			boolean on() {
				return getter == null || getter.getAsBoolean();
			}
		}

		CategoryGrid(String title, List<Cell> cells) {
			super(title, names(cells));
			this.cells = cells;
			this.hovers = new float[cells.size()];
			this.anims = new float[cells.size()];
			for (int i = 0; i < cells.size(); i++) {
				anims[i] = cells.get(i).on() ? 1.0F : 0.0F;
			}
		}

		private static String names(List<Cell> cells) {
			StringBuilder text = new StringBuilder();
			for (Cell cell : cells) {
				text.append(cell.name()).append(' ');
			}
			return text.toString();
		}

		private static int columns(int width) {
			return width >= 430 ? 3 : 2;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			int rows = (cells.size() + columns(width) - 1) / columns(width);
			return rows * CELL_HEIGHT + 8;
		}

		private int cellAt(double mouseX, double mouseY) {
			int columns = columns(w);
			int cellWidth = (w - 8) / columns;
			int column = (int) Math.floor((mouseX - x - 4) / cellWidth);
			int row = (int) Math.floor((mouseY - y - 4) / CELL_HEIGHT);
			if (column < 0 || column >= columns || row < 0) {
				return -1;
			}
			int index = row * columns + column;
			return index < cells.size() ? index : -1;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			int columns = columns(w);
			int cellWidth = (w - 8) / columns;
			int under = hovered ? cellAt(mouseX, mouseY) : -1;
			for (int i = 0; i < cells.size(); i++) {
				Cell cell = cells.get(i);
				int cellX = x + 4 + (i % columns) * cellWidth;
				int cellY = y + 4 + (i / columns) * CELL_HEIGHT;
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				anims[i] = UiDraw.approach(anims[i], cell.on() ? 1.0F : 0.0F, ui.dt(), 18.0F);
				if (hovers[i] > 0.01F) {
					UiDraw.roundRect(graphics, cellX + 1, cellY + 1, cellX + cellWidth - 1, cellY + CELL_HEIGHT - 1, 4,
							Theme.argb(0.7F * hovers[i], Theme.HOVER));
				}
				Paint.fill(graphics, cellX + 4, cellY + 8, cellX + 6, cellY + CELL_HEIGHT - 8, Theme.argb(0.4F + 0.6F * anims[i], cell.color()));
				if (cell.image() != null) {
					dev.rngdropfx.items.ItemImages.draw(graphics, cell.image(), cell.icon(), cellX + 17.0F, cellY + 13.0F, 16.0F);
				} else {
					graphics.item(cell.icon(), cellX + 9, cellY + 5);
				}
				int nameColor = Theme.mix(Theme.TEXT_FAINT, Theme.mix(Theme.TEXT_SUB, Theme.TEXT, hovers[i]), 0.35F + 0.65F * anims[i]);
				int nameWidth = cellWidth - 9 - 20 - (cell.getter() == null ? 6 : 30);
				String shownName = UiDraw.ellipsize(font, cell.name(), nameWidth);
				UiDraw.text(graphics, font, shownName, cellX + 30, cellY + 9, Theme.argb(1.0F, nameColor));
				if (under == i && !shownName.equals(cell.name())) {
					ui.tooltip(Component.literal(cell.name()), mouseX, mouseY);
				}
				if (cell.getter() != null) {
					drawSwitch(graphics, ui.palette(), cellX + cellWidth - 26, cellY + 8, 20, 10, anims[i], hovers[i] * 0.6F);
				}
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = cellAt(mouseX, mouseY);
			if (index < 0) {
				return false;
			}
			Cell cell = cells.get(index);
			if (cell.getter() == null) {
				ui.clickSound(1.0F);
				cell.setter().accept(true);
				return true;
			}
			boolean next = !cell.getter().getAsBoolean();
			cell.setter().accept(next);
			ui.changed();
			ui.clickSound(next ? 1.15F : 0.9F);
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return cellAt(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}
}
