package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.RngConfig.CommandKey;
import dev.rngdropfx.tools.CommandKeys;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * The player's commands on keys: a line per command with its key (a click, then the key to use; Esc
 * cancels, Backspace takes the key away), the command itself and a button to remove it. A line warns when
 * the game uses the same key for something else.
 */
final class CommandKeyList extends Rows.Row {
	private static final int TOP = 26;
	private static final int LINE = 22;
	private static final int KEY_WIDTH = 104;

	private final List<TextInput> inputs = new ArrayList<>();
	private final Map<String, Float> hovers = new HashMap<>();
	private int capturing = -1;
	private int[] addButton;
	private final List<int[]> keyButtons = new ArrayList<>();
	private final List<int[]> deleteButtons = new ArrayList<>();
	private final List<Integer> textLefts = new ArrayList<>();

	CommandKeyList(String title) {
		super(title, "");
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	String searchText() {
		return super.searchText() + " command befehl key taste keybind hotkey warp";
	}

	@Override
	boolean highlights() {
		return false;
	}

	private static List<CommandKey> entries() {
		return RngConfig.get().commandKeyList;
	}

	/** One text field per command, kept in step with the settings. */
	private void syncInputs(RngMenuScreen ui) {
		List<CommandKey> entries = entries();
		while (inputs.size() > entries.size()) {
			inputs.remove(inputs.size() - 1);
		}
		for (int i = 0; i < entries.size(); i++) {
			CommandKey entry = entries.get(i);
			if (i == inputs.size()) {
				TextInput input = new TextInput(256, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
					entry.command = text;
					ui.changed();
				});
				input.setValue(entry.command);
				inputs.add(input);
			} else if (!inputs.get(i).isFocused() && !inputs.get(i).value().equals(entry.command)) {
				inputs.get(i).setValue(entry.command);
			}
		}
	}

	/** What else the game does on this key, over as many lines as it needs; empty if nothing. */
	private static List<String> warning(Font font, Minecraft minecraft, CommandKey entry, int width) {
		List<String> conflicts = CommandKeys.conflicts(minecraft, entry);
		return conflicts.isEmpty() ? List.of() : Rows.wrap(font, tr("rngdropfx.command_keys.conflict", String.join(", ", conflicts)), width - 2 * Rows.PAD_X - 2, 6);
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		Minecraft minecraft = Minecraft.getInstance();
		int height = TOP;
		for (CommandKey entry : entries()) {
			height += LINE + 10 * warning(ui.font(), minecraft, entry, width).size();
		}
		if (entries().isEmpty()) {
			height += LINE;
		}
		return height + 4;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		syncInputs(ui);
		Font font = ui.font();
		Theme.Palette palette = ui.palette();
		Minecraft minecraft = Minecraft.getInstance();
		List<CommandKey> entries = entries();

		String add = tr("rngdropfx.command_keys.add");
		int addWidth = Rows.buttonWidth(font, add);
		addButton = new int[] {x + Rows.PAD_X, y + 5, addWidth};
		boolean full = entries.size() >= CommandKeys.MAX;
		float addHover = hover("add", hovered && !full && inside(mouseX, mouseY, addButton), ui);
		Rows.drawButton(graphics, font, palette, addButton[0], addButton[1], addWidth, 16, add, !full, addHover);
		String count = entries.size() + " / " + CommandKeys.MAX;
		UiDraw.text(graphics, font, count, x + w - Rows.PAD_X - font.width(count), y + 9, Theme.argb(1.0F, Theme.TEXT_FAINT));

		keyButtons.clear();
		deleteButtons.clear();
		textLefts.clear();
		int rowY = y + TOP;
		if (entries.isEmpty()) {
			UiDraw.text(graphics, font, tr("rngdropfx.command_keys.none"), x + Rows.PAD_X, rowY + 6, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}
		for (int i = 0; i < entries.size(); i++) {
			CommandKey entry = entries.get(i);
			if (i > 0) {
				Paint.fill(graphics, x + Rows.PAD_X, rowY, x + w - Rows.PAD_X, rowY + 1, Theme.argb(1.0F, Theme.LINE));
			}
			int[] keyButton = {x + Rows.PAD_X, rowY + 3, KEY_WIDTH};
			keyButtons.add(keyButton);
			boolean capturingThis = capturing == i;
			String keyLabel = capturingThis ? tr("rngdropfx.command_keys.press") : entry.key < 0 ? tr("rngdropfx.command_keys.choose")
					: CommandKeys.keyName(entry);
			float keyHover = hover("key" + i, hovered && inside(mouseX, mouseY, keyButton), ui);
			Rows.drawButton(graphics, font, palette, keyButton[0], keyButton[1], KEY_WIDTH, 16, keyLabel, capturingThis || entry.key < 0, keyHover);
			if (capturingThis) {
				ui.tooltip(Component.translatable("rngdropfx.command_keys.press.tip"), keyButton[0], keyButton[1] + 18);
			}

			int[] deleteButton = {x + w - Rows.PAD_X - 16, rowY + 3, 16};
			deleteButtons.add(deleteButton);
			float deleteHover = hover("del" + i, hovered && inside(mouseX, mouseY, deleteButton), ui);
			Rows.drawButton(graphics, font, palette, deleteButton[0], deleteButton[1], 16, 16, "✕", false, deleteHover);

			TextInput input = inputs.get(i);
			input.x = keyButton[0] + KEY_WIDTH + 6;
			input.y = rowY + 3;
			input.width = deleteButton[0] - 6 - input.x;
			input.height = 16;
			boolean invalid = CommandKeys.normalize(entry.command).isEmpty() && entry.key >= 0;
			textLefts.add(input.render(graphics, font, palette, ui.dt(), hovered && input.contains(mouseX, mouseY),
					tr("rngdropfx.command_keys.placeholder"), "", invalid, false));

			rowY += LINE;
			for (String line : warning(font, minecraft, entry, w)) {
				UiDraw.text(graphics, font, line, x + Rows.PAD_X + 2, rowY - 1, Theme.argb(1.0F, Theme.WARNING));
				rowY += 10;
			}
		}
	}

	private float hover(String key, boolean over, RngMenuScreen ui) {
		float value = UiDraw.approach(hovers.getOrDefault(key, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
		hovers.put(key, value);
		return value;
	}

	private static boolean inside(double mouseX, double mouseY, int[] box) {
		return box != null && mouseX >= box[0] && mouseX < box[0] + box[2] && mouseY >= box[1] && mouseY < box[1] + 16;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		if (inside(mouseX, mouseY, addButton)) {
			return true;
		}
		for (int[] box : keyButtons) {
			if (inside(mouseX, mouseY, box)) {
				return true;
			}
		}
		for (int[] box : deleteButtons) {
			if (inside(mouseX, mouseY, box)) {
				return true;
			}
		}
		return false;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		List<CommandKey> entries = entries();
		if (inside(mouseX, mouseY, addButton)) {
			if (entries.size() < CommandKeys.MAX) {
				add(ui);
			}
			return true;
		}
		for (int i = 0; i < keyButtons.size() && i < entries.size(); i++) {
			if (inside(mouseX, mouseY, keyButtons.get(i))) {
				startCapture(ui, i);
				return true;
			}
			if (inside(mouseX, mouseY, deleteButtons.get(i))) {
				ui.focus(null);
				entries.remove(i);
				inputs.remove(i);
				capturing = -1;
				ui.cancelKeyCapture();
				ui.clickSound(0.8F);
				ui.changed();
				return true;
			}
			TextInput input = inputs.get(i);
			if (input.contains(mouseX, mouseY)) {
				input.click(ui.font(), mouseX, textLefts.size() > i ? textLefts.get(i) : input.x + 4);
				ui.focus(input);
				return true;
			}
		}
		return false;
	}

	/** Adds an empty command and asks for its key at once. */
	void add(RngMenuScreen ui) {
		entries().add(new CommandKey());
		syncInputs(ui);
		ui.clickSound(1.2F);
		ui.changed();
		startCapture(ui, entries().size() - 1);
	}

	private void startCapture(RngMenuScreen ui, int index) {
		ui.focus(null);
		capturing = index;
		ui.clickSound(1.1F);
		ui.captureKey(event -> {
			if (!capture(index, event)) {
				return false;
			}
			capturing = -1;
			ui.changed();
			if (index < inputs.size() && CommandKeys.normalize(entries().get(index).command).isEmpty()) {
				// A new line: type the command next.
				ui.focus(inputs.get(index));
			}
			return true;
		}, () -> capturing = -1);
	}

	/**
	 * Takes a key press for the line at {@code index}. Esc cancels, Backspace or Delete takes the key away,
	 * a modifier alone waits for the key that goes with it.
	 *
	 * @return true when the capture is over
	 */
	static boolean capture(int index, KeyEvent event) {
		List<CommandKey> entries = RngConfig.get().commandKeyList;
		if (index < 0 || index >= entries.size()) {
			return true;
		}
		int key = event.key();
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			return true;
		}
		if (CommandKeys.isModifier(key)) {
			return false;
		}
		CommandKey entry = entries.get(index);
		if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
			entry.key = -1;
			entry.ctrl = false;
			entry.shift = false;
			entry.alt = false;
			return true;
		}
		int modifiers = event.modifiers();
		entry.key = key;
		entry.ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
		entry.shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
		entry.alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
		return true;
	}

	/** The line that waits for a key, or -1; for the automated client test. */
	int capturing() {
		return capturing;
	}
}
