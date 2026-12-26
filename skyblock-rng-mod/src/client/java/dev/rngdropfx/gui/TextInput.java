package dev.rngdropfx.gui;

import java.util.function.Consumer;
import java.util.function.IntPredicate;

import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/** A small, flat one-line text field used for the search and the colour code. */
final class TextInput {
	private final int maxLength;
	private final IntPredicate allowed;
	private final Consumer<String> onChange;
	private String value = "";
	private int cursor;
	private boolean focused;
	private long focusNanos;
	private float focusAnim;
	private float hoverAnim;

	int x;
	int y;
	int width;
	int height;

	/** Runs when Enter is pressed while typing, before the field loses focus; null for nothing. */
	Runnable onSubmit;

	TextInput(int maxLength, IntPredicate allowed, Consumer<String> onChange) {
		this.maxLength = maxLength;
		this.allowed = allowed;
		this.onChange = onChange;
	}

	String value() {
		return value;
	}

	/** Sets the text without calling the change listener. */
	void setValue(String text) {
		value = text.length() > maxLength ? text.substring(0, maxLength) : text;
		cursor = value.length();
	}

	boolean isFocused() {
		return focused;
	}

	void setFocused(boolean focused) {
		if (focused && !this.focused) {
			focusNanos = System.nanoTime();
			cursor = value.length();
		}
		this.focused = focused;
	}

	boolean contains(double mouseX, double mouseY) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	void click(Font font, double mouseX, int textLeft) {
		setFocused(true);
		String shown = visibleText(font, textLeft);
		int offset = value.length() - shown.length();
		int relative = (int) Math.round(mouseX) - textLeft;
		int index = shown.length();
		for (int i = 0; i <= shown.length(); i++) {
			if (font.width(shown.substring(0, i)) >= relative) {
				index = i;
				break;
			}
		}
		cursor = Math.max(0, Math.min(value.length(), offset + index));
		focusNanos = System.nanoTime();
	}

	private void changed() {
		focusNanos = System.nanoTime();
		onChange.accept(value);
	}

	private void insert(String text) {
		StringBuilder clean = new StringBuilder();
		for (int i = 0; i < text.length(); ) {
			int codePoint = text.codePointAt(i);
			i += Character.charCount(codePoint);
			if (allowed.test(codePoint)) {
				clean.appendCodePoint(codePoint);
			}
		}
		if (clean.isEmpty()) {
			return;
		}
		String next = value.substring(0, cursor) + clean + value.substring(cursor);
		if (next.length() > maxLength) {
			next = next.substring(0, maxLength);
		}
		int added = next.length() - value.length();
		value = next;
		cursor = Math.min(value.length(), cursor + Math.max(0, added));
		changed();
	}

	boolean charTyped(CharacterEvent event) {
		if (!focused) {
			return false;
		}
		insert(event.codepointAsString());
		return true;
	}

	/** Handles editing keys. Escape and Enter are left to the caller. */
	boolean keyPressed(KeyEvent event, Minecraft minecraft) {
		if (!focused) {
			return false;
		}
		int key = event.key();
		if (event.isPaste()) {
			insert(minecraft.keyboardHandler.getClipboard().replace("\n", " "));
			return true;
		}
		if (event.isSelectAll()) {
			cursor = value.length();
			return true;
		}
		switch (key) {
			case GLFW.GLFW_KEY_BACKSPACE -> {
				if (event.hasControlDown()) {
					if (!value.isEmpty()) {
						value = value.substring(cursor);
						cursor = 0;
						changed();
					}
				} else if (cursor > 0) {
					value = value.substring(0, cursor - 1) + value.substring(cursor);
					cursor--;
					changed();
				}
				return true;
			}
			case GLFW.GLFW_KEY_DELETE -> {
				if (cursor < value.length()) {
					value = value.substring(0, cursor) + value.substring(cursor + 1);
					changed();
				}
				return true;
			}
			case GLFW.GLFW_KEY_LEFT -> {
				cursor = Math.max(0, cursor - 1);
				focusNanos = System.nanoTime();
				return true;
			}
			case GLFW.GLFW_KEY_RIGHT -> {
				cursor = Math.min(value.length(), cursor + 1);
				focusNanos = System.nanoTime();
				return true;
			}
			case GLFW.GLFW_KEY_HOME -> {
				cursor = 0;
				return true;
			}
			case GLFW.GLFW_KEY_END -> {
				cursor = value.length();
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	/** The part of the text that fits; the end stays visible when the text is too long. */
	private String visibleText(Font font, int textLeft) {
		int available = x + width - 5 - textLeft;
		String shown = value;
		while (!shown.isEmpty() && font.width(shown) > available) {
			shown = shown.substring(1);
		}
		return shown;
	}

	/**
	 * Draws the field.
	 *
	 * @param prefix text drawn in front of the value, e.g. "#"; may be empty
	 * @param invalid draws the outline in the danger colour
	 * @return the x position where the value text starts, for clicks
	 */
	int render(GuiGraphicsExtractor graphics, Font font, Theme.Palette palette, float dt, boolean hovered, String placeholder,
			String prefix, boolean invalid, boolean searchIcon) {
		focusAnim = UiDraw.approach(focusAnim, focused ? 1.0F : 0.0F, dt, 16.0F);
		hoverAnim = UiDraw.approach(hoverAnim, hovered ? 1.0F : 0.0F, dt, 16.0F);
		int border = invalid ? Theme.DANGER
				: Theme.mix(Theme.mix(Theme.LINE, Theme.LINE_HOVER, hoverAnim), palette.accent(), focusAnim * 0.8F);
		if (focusAnim > 0.01F) {
			UiDraw.roundBorder(graphics, x - 1, y - 1, x + width + 1, y + height + 1, 5, Theme.argb(0.25F * focusAnim, palette.accent()));
		}
		UiDraw.panel(graphics, x, y, x + width, y + height, 4, Theme.argb(1.0F, Theme.BG), Theme.argb(1.0F, border));

		int textY = y + (height - 8) / 2;
		int left = x + 6;
		if (searchIcon) {
			UiDraw.searchIcon(graphics, left, textY, Theme.argb(1.0F, focused ? palette.text() : Theme.TEXT_FAINT));
			left += 12;
		}
		if (!prefix.isEmpty()) {
			UiDraw.text(graphics, font, prefix, left, textY, Theme.argb(1.0F, Theme.TEXT_FAINT));
			left += font.width(prefix) + 1;
		}
		if (value.isEmpty() && !focused) {
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, placeholder, x + width - 5 - left), left, textY,
					Theme.argb(1.0F, Theme.TEXT_FAINT));
		} else {
			String shown = visibleText(font, left);
			UiDraw.text(graphics, font, shown, left, textY, Theme.argb(1.0F, Theme.TEXT));
			if (focused && ((System.nanoTime() - focusNanos) / 530_000_000L) % 2 == 0) {
				int hidden = value.length() - shown.length();
				int caretIndex = Math.max(0, Math.min(shown.length(), cursor - hidden));
				int caretX = left + font.width(shown.substring(0, caretIndex));
				Paint.fill(graphics, caretX, textY - 1, caretX + 1, textY + 9, Theme.argb(1.0F, palette.text()));
			}
		}
		return left;
	}
}
