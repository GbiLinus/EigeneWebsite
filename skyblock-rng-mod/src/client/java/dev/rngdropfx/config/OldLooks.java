package dev.rngdropfx.config;

import java.util.List;
import java.util.Set;

import dev.rngdropfx.chat.LookSettings;
import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.chat.TextLook;
import dev.rngdropfx.ui.Theme;

/** The looks of texts in the settings: puts them right. And what older versions kept under other names: takes it over. */
final class OldLooks {
	/** The names of the old settings; they are gone from a file as soon as it was read once. */
	static final Set<String> KEYS = Set.of("nameStyle", "nameStylePreset", "nameStyleRank", "nameStyleBold", "nameStyleFrom", "nameStyleTo", "maxEnchants",
			"maxEnchantsColor", "maxEnchantsSpeed", "maxEnchantsBold", "infernoMinTier");

	private OldLooks() {
	}

	static void repair(RngConfig config) {
		RngConfig fresh = new RngConfig();
		if (config.nameStyle != null || config.nameStylePreset != null || config.nameStyleBold != null || config.nameStyleFrom != null || config.nameStyleTo != null) {
			config.nameLook = name(config);
		}
		if (config.nameStyleRank != null) {
			config.nameRank = config.nameStyleRank ? "NAME" : "PLAIN";
		}
		if (config.maxEnchants != null || config.maxEnchantsColor != null || config.maxEnchantsSpeed != null || config.maxEnchantsBold != null) {
			config.maxLook = max(config);
		}
		config.nameLook = config.nameLook == null ? fresh.nameLook : config.nameLook;
		config.rankLook = config.rankLook == null ? fresh.rankLook : config.rankLook;
		config.levelLook = config.levelLook == null ? fresh.levelLook : config.levelLook;
		config.maxLook = config.maxLook == null ? fresh.maxLook : config.maxLook;
		config.nearLook = config.nearLook == null ? fresh.nearLook : config.nearLook;
		for (LookSettings look : List.of(config.nameLook, config.rankLook, config.levelLook, config.maxLook, config.nearLook)) {
			look.repair();
		}
		config.nameRank = NameStyle.Part.parse(config.nameRank, NameStyle.Part.NAME).name();
		config.nameLevel = NameStyle.Part.parse(config.nameLevel, NameStyle.Part.PLAIN).name();
		config.nameSymbolBefore = symbol(config.nameSymbolBefore);
		config.nameSymbolAfter = symbol(config.nameSymbolAfter);
		config.nameStyle = null;
		config.nameStylePreset = null;
		config.nameStyleRank = null;
		config.nameStyleBold = null;
		config.nameStyleFrom = null;
		config.nameStyleTo = null;
		config.maxEnchants = null;
		config.maxEnchantsColor = null;
		config.maxEnchantsSpeed = null;
		config.maxEnchantsBold = null;
		// CRAZY RARE was what everybody had: now the film has numbers for the small drops too. Any other choice stays.
		if (config.infernoMinTier != null && !"CRAZY_RARE".equals(config.infernoMinTier)) {
			config.infernoFrom = config.infernoMinTier;
		}
		config.infernoMinTier = null;
	}

	private static String symbol(String symbol) {
		return NameStyle.SYMBOLS.contains(symbol) ? symbol : "";
	}

	private static LookSettings name(RngConfig old) {
		String colors = TextLook.write(NameStyle.Preset.ICE.stops());
		if ("CUSTOM".equalsIgnoreCase(old.nameStylePreset)) {
			colors = hex(old.nameStyleFrom, 0x2B5BD7) + " " + hex(old.nameStyleTo, 0xFFFFFF);
		}
		for (NameStyle.Preset preset : NameStyle.Preset.values()) {
			if (preset.name().equalsIgnoreCase(old.nameStylePreset)) {
				colors = TextLook.write(preset.stops());
			}
		}
		LookSettings look = new LookSettings(Boolean.TRUE.equals(old.nameStyle), colors, TextFx.Effect.NONE);
		look.bold = Boolean.TRUE.equals(old.nameStyleBold);
		return look;
	}

	/** The modes were OFF, RAINBOW (the default), COLOR and SHINE. */
	private static LookSettings max(RngConfig old) {
		String mode = old.maxEnchants == null ? "RAINBOW" : old.maxEnchants.trim().toUpperCase(java.util.Locale.ROOT);
		boolean plain = mode.equals("COLOR") || mode.equals("SHINE");
		LookSettings look = new LookSettings(!mode.equals("OFF"), hex(old.maxEnchantsColor, 0xFFC83D),
				!plain ? TextFx.Effect.CHROMA : mode.equals("SHINE") ? TextFx.Effect.SHINE : TextFx.Effect.NONE);
		look.speed = old.maxEnchantsSpeed == null ? 1.0F : old.maxEnchantsSpeed;
		look.bold = Boolean.TRUE.equals(old.maxEnchantsBold);
		return look;
	}

	private static String hex(String color, int fallback) {
		return Theme.toHex(Theme.parseHex(color == null ? "" : color).orElse(fallback));
	}
}
