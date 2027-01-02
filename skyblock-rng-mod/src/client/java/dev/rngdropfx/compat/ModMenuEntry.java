package dev.rngdropfx.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.rngdropfx.gui.RngMenuScreen;

/**
 * The settings button in the list of the mod "Mod Menu". Only that mod loads this class, so nothing here may be used
 * from anywhere else.
 */
public final class ModMenuEntry implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return parent -> {
			RngMenuScreen menu = new RngMenuScreen(parent);
			menu.openTab("general");
			return menu;
		};
	}
}
