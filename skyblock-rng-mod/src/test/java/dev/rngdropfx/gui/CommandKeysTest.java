package dev.rngdropfx.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.RngConfig.CommandKey;
import dev.rngdropfx.config.SettingsCode;
import dev.rngdropfx.tools.CommandKeys;
import net.minecraft.client.input.KeyEvent;

class CommandKeysTest {
	@AfterEach
	void clear() {
		RngConfig.get().commandKeyList.clear();
	}

	@Test
	void theSlashIsOptional() {
		assertEquals("warp garden", CommandKeys.normalize("/warp garden"));
		assertEquals("p list", CommandKeys.normalize("  //p list "));
		assertEquals("pets", CommandKeys.normalize("pets"));
		assertEquals("", CommandKeys.normalize(" / "));
		assertEquals("", CommandKeys.normalize(null));
	}

	@Test
	void aKeyWithItsModifiers() {
		RngConfig.get().commandKeyList.add(new CommandKey("warp garden", -1, false, false, false));
		assertTrue(CommandKeyList.capture(0, new KeyEvent(GLFW.GLFW_KEY_F6, 0, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT)));
		CommandKey entry = RngConfig.get().commandKeyList.get(0);
		assertEquals(GLFW.GLFW_KEY_F6, entry.key);
		assertTrue(entry.ctrl);
		assertTrue(entry.shift);
		assertFalse(entry.alt);
	}

	@Test
	void escapeCancelsAModifierWaitsBackspaceClears() {
		RngConfig.get().commandKeyList.add(new CommandKey("pets", GLFW.GLFW_KEY_G, false, false, false));
		assertTrue(CommandKeyList.capture(0, new KeyEvent(GLFW.GLFW_KEY_ESCAPE, 0, 0)));
		assertEquals(GLFW.GLFW_KEY_G, RngConfig.get().commandKeyList.get(0).key);
		assertFalse(CommandKeyList.capture(0, new KeyEvent(GLFW.GLFW_KEY_LEFT_SHIFT, 0, GLFW.GLFW_MOD_SHIFT)));
		assertEquals(GLFW.GLFW_KEY_G, RngConfig.get().commandKeyList.get(0).key);
		assertTrue(CommandKeyList.capture(0, new KeyEvent(GLFW.GLFW_KEY_BACKSPACE, 0, 0)));
		assertEquals(-1, RngConfig.get().commandKeyList.get(0).key);
		assertTrue(CommandKeys.isModifier(GLFW.GLFW_KEY_RIGHT_ALT));
		assertFalse(CommandKeys.isModifier(GLFW.GLFW_KEY_F8));
	}

	@Test
	void commandKeysNeverTravelInACode() {
		RngConfig config = new RngConfig();
		config.commandKeyList.add(new CommandKey("lobby", GLFW.GLFW_KEY_W, false, false, false));
		config.commandKeys = false;
		String code = SettingsCode.export(config);
		RngConfig imported = SettingsCode.build(SettingsCode.decode(code).settings(), new RngConfig());
		assertTrue(imported.commandKeyList.isEmpty());
		assertTrue(imported.commandKeys);
	}

	@Test
	void fireOverlaySetting() {
		RngConfig config = new RngConfig();
		assertEquals(RngConfig.FireOverlay.OFF, config.fireOverlayValue());
		config.fireOverlay = "low";
		assertEquals(RngConfig.FireOverlay.LOW, config.fireOverlayValue());
		config.fireOverlay = "nonsense";
		assertEquals(RngConfig.FireOverlay.OFF, config.fireOverlayValue());
	}
}
