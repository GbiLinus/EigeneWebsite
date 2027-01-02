package dev.rngdropfx.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;

/**
 * The mod's texts in the language the player chose for it, whatever language the game speaks. The game asks its
 * language for every text; {@code ClientLanguageMixin} asks here first for the keys of the mod.
 */
public final class ModTexts {
	private record Table(ModLanguage language, Map<String, String> texts) {
	}

	private static volatile Table table = new Table(ModLanguage.GAME, Map.of());

	private ModTexts() {
	}

	/** The text for a key of the mod, or null if the game's own language has the say. */
	public static String find(String key) {
		if (key == null || !(key.startsWith("rngdropfx.") || key.startsWith("key.rngdropfx.") || key.startsWith("key.category.rngdropfx."))) {
			return null;
		}
		ModLanguage wanted = ModLanguage.parse(RngConfig.get().language);
		if (wanted == ModLanguage.GAME) {
			return null;
		}
		Table now = table;
		if (now.language() != wanted) {
			now = new Table(wanted, read(wanted));
			table = now;
		}
		return now.texts().get(key);
	}

	/** The texts of a language as the mod brings them along. */
	static Map<String, String> read(ModLanguage language) {
		Map<String, String> texts = new HashMap<>();
		String file = "/assets/" + RngDropFxClient.MOD_ID + "/lang/" + language.file() + ".json";
		try (InputStream in = ModTexts.class.getResourceAsStream(file)) {
			if (in != null) {
				Language.loadFromJson(in, texts::put);
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not read {}", file, e);
		}
		return texts;
	}

	/** The language the mod speaks now, as the game writes it: "de_de", "en_us". */
	public static String code() {
		String own = ModLanguage.parse(RngConfig.get().language).file();
		if (own != null) {
			return own;
		}
		String game = Minecraft.getInstance().getLanguageManager().getSelected();
		return game == null ? "en_us" : game;
	}
}
