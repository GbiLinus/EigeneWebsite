package dev.rngdropfx.tools;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.RngConfig.CommandKey;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Commands on keys: pressing a key (with exactly the Ctrl, Shift and Alt it was set with) sends its command
 * once, like typing it in the chat. Only while no screen is open, never by itself, and at most one command
 * every quarter second, so holding or bouncing a key does not spam the server: Hypixel allows a key that
 * sends a command per press, but nothing that acts on its own.
 */
public final class CommandKeys {
	/** How many commands can be on keys. */
	public static final int MAX = 30;
	private static final long MIN_GAP_MILLIS = 250L;

	private static boolean[] wasDown = new boolean[0];
	private static long lastSentAt;
	private static String lastSent = "";
	private static int sentCount;

	private CommandKeys() {
	}

	/** Each client tick: a key that went down since the last tick sends its command. */
	public static void tick(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		List<CommandKey> keys = config.commandKeyList;
		if (wasDown.length != keys.size()) {
			wasDown = new boolean[keys.size()];
		}
		Window window = minecraft.getWindow();
		boolean active = config.commandKeys && minecraft.player != null && minecraft.gui.screen() == null;
		boolean ctrl = down(window, GLFW.GLFW_KEY_LEFT_CONTROL) || down(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
		boolean shift = down(window, GLFW.GLFW_KEY_LEFT_SHIFT) || down(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
		boolean alt = down(window, GLFW.GLFW_KEY_LEFT_ALT) || down(window, GLFW.GLFW_KEY_RIGHT_ALT);
		for (int i = 0; i < keys.size(); i++) {
			CommandKey entry = keys.get(i);
			boolean isDown = entry.key >= 0 && down(window, entry.key);
			boolean pressed = isDown && !wasDown[i];
			// The state is kept while a screen is open too, so closing the chat with a held key sends nothing.
			wasDown[i] = isDown;
			if (pressed && active && entry.ctrl == ctrl && entry.shift == shift && entry.alt == alt) {
				send(minecraft, entry.command);
			}
		}
	}

	private static boolean down(Window window, int key) {
		return key >= 0 && InputConstants.isKeyDown(window, key);
	}

	/** Sends a command as if typed; a leading "/" is optional. Returns false if nothing was sent. */
	public static boolean send(Minecraft minecraft, String command) {
		String text = normalize(command);
		long now = System.currentTimeMillis();
		if (text.isEmpty() || minecraft.player == null || now - lastSentAt < MIN_GAP_MILLIS) {
			return false;
		}
		lastSentAt = now;
		lastSent = text;
		sentCount++;
		minecraft.player.connection.sendCommand(text);
		return true;
	}

	/** The command without its leading "/" and surrounding spaces; empty if there is none. */
	public static String normalize(String command) {
		if (command == null) {
			return "";
		}
		String text = command.strip();
		while (text.startsWith("/")) {
			text = text.substring(1).strip();
		}
		return text;
	}

	/** The key with its modifiers as the player reads it, e.g. "Ctrl + F6"; empty for no key. */
	public static String keyName(CommandKey entry) {
		if (entry.key < 0) {
			return "";
		}
		StringBuilder name = new StringBuilder();
		if (entry.ctrl) {
			name.append("Ctrl + ");
		}
		if (entry.shift) {
			name.append("Shift + ");
		}
		if (entry.alt) {
			name.append("Alt + ");
		}
		name.append(InputConstants.Type.KEYSYM.getOrCreate(entry.key).getDisplayName().getString());
		return name.toString();
	}

	/** The game's own controls that use the same key without modifiers, e.g. "Jump"; empty if none. */
	public static List<String> conflicts(Minecraft minecraft, CommandKey entry) {
		List<String> names = new ArrayList<>();
		if (entry.key < 0 || entry.ctrl || entry.alt || minecraft.options == null) {
			return names;
		}
		InputConstants.Key key = InputConstants.Type.KEYSYM.getOrCreate(entry.key);
		for (KeyMapping mapping : minecraft.options.keyMappings) {
			if (!mapping.isUnbound() && mapping.matches(key)) {
				names.add(net.minecraft.network.chat.Component.translatable(mapping.getName()).getString());
			}
		}
		return names;
	}

	/** True for keys that cannot carry a command: the modifiers themselves. */
	public static boolean isModifier(int key) {
		return key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL || key == GLFW.GLFW_KEY_LEFT_SHIFT
				|| key == GLFW.GLFW_KEY_RIGHT_SHIFT || key == GLFW.GLFW_KEY_LEFT_ALT || key == GLFW.GLFW_KEY_RIGHT_ALT
				|| key == GLFW.GLFW_KEY_LEFT_SUPER || key == GLFW.GLFW_KEY_RIGHT_SUPER;
	}

	/** The last command sent by a key, for the menu and the automated client test. */
	public static String lastSent() {
		return lastSent;
	}

	public static int sentCount() {
		return sentCount;
	}
}
