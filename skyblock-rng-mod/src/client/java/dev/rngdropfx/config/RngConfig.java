package dev.rngdropfx.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.ui.Theme;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Settings, stored as {@code config/rngdropfx.json}. Unknown or broken values fall back
 * to their defaults, so a typo in the file never crashes the game.
 */
public final class RngConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String FILE_NAME = "rngdropfx.json";

	private static RngConfig instance = new RngConfig();
	private static List<CompiledTrigger> compiledTriggers = List.of();

	// ----- Settings (field names are the JSON keys) -----

	/** Master switch. */
	public boolean enabled = true;
	/** Only react to chat on Hypixel. The test commands work everywhere. */
	public boolean onlyOnHypixel = true;
	/** Drops below this tier are ignored: RARE, VERY_RARE, CRAZY_RARE, PRAY_RNGESUS, RNGESUS_INCARNATE. */
	public String minTier = "RARE";
	/** From this tier on the totem-style item animation plays in the middle of the screen. */
	public String totemMinTier = "PRAY_RNGESUS";

	/** Size of the on-screen banner (0.5 to 2.0). */
	public float hudScale = 1.0F;
	/** Moves the banner up (negative) or down (positive), in GUI pixels. */
	public int hudYOffset = 0;
	/** Makes every animation shorter (below 1) or longer (above 1), 0.3 to 3.0. */
	public float durationMultiplier = 1.0F;

	public boolean sounds = true;
	/** 0.0 to 2.0, on top of the game's own volume settings. */
	public float soundVolume = 1.0F;
	public boolean worldParticles = true;
	public boolean confetti = true;
	public boolean screenFlash = true;
	public boolean lightRays = true;
	public boolean screenShake = true;
	public boolean totemAnimation = true;
	/** The banner with headline, item and category at the top of the screen. */
	public boolean banner = true;
	/** Coloured glow along the screen edges. */
	public boolean edgeGlow = true;

	/** Where item pictures come from: AUTO, RESOURCE_PACK, INTERNET or OFF. See README. */
	public String itemImageSource = "AUTO";
	/** Allows downloading the SkyBlock item list and item pictures. */
	public boolean internetAccess = true;

	/** Short cinematic for the biggest drops instead of the banner. */
	public boolean cutscenes = true;
	/** Cutscenes play from this tier on. */
	public String cutsceneMinTier = "PRAY_RNGESUS";
	/** Black bars at the top and bottom during a cutscene. */
	public boolean cutsceneLetterbox = true;
	/** Turns the camera to the front view during a cutscene. Off by default: risky in a fight. */
	public boolean cutsceneCamera = false;

	/** MovieMode: cutscenes play as a short film with titles, countdown, camera move and end credits. */
	public boolean movieMode = false;
	/** Opening titles and the 3-2-1 film leader before the drop is shown. */
	public boolean movieIntro = true;
	/** End credits after the drop. */
	public boolean movieCredits = true;
	/** The camera circles around you (third-person view) during the film. */
	public boolean movieCamera = true;
	/** Hides hotbar, hearts, scoreboard, chat and the rest of the game's HUD during the film. */
	public boolean movieHideHud = true;
	/** Film grain, vignette and a warm colour grade. */
	public boolean movieFilmLook = true;
	/** Taking damage ends the film at once. */
	public boolean movieSkipOnDamage = true;

	/** Plinko board for the loot of a Crystal Nucleus run. */
	public boolean plinko = true;
	/** A Divan's Alloy or Jade Dye in the middle slot also plays a drop animation afterwards. */
	public boolean plinkoJackpotDrop = true;
	/** Clicks of the balls on the pins. */
	public boolean plinkoSounds = true;

	/** Accent colour of the menu and the HUD panels, as "#RRGGBB". */
	public String themeAccent = "#6482D2";
	/** Lets the accent colour slowly cycle through all hues. */
	public boolean themeRainbow = false;
	/** Banner, Plinko board and cutscene bars use the dark menu style and the accent colour. */
	public boolean hudThemed = true;
	/** Blurs the game behind the menu (uses the game's own blur setting). */
	public boolean menuBlur = true;

	/** "GOOD CATCH!" treasure is frequent while fishing; it is ignored unless this is true. */
	public boolean showGoodCatch = false;
	/** Lowest Trophy Fish rank that is celebrated: BRONZE, SILVER, GOLD or DIAMOND. */
	public String trophyFishMinRank = "GOLD";
	/** Rare spawns: Minos Inquisitor, Vanquisher, special Zealot, legendary sea creatures, goblins. */
	public boolean spawnEvents = true;

	/** Per category on/off switch. Missing categories are added as enabled. */
	public Map<String, Boolean> categories = new LinkedHashMap<>();
	/** Items whose name contains one of these texts never trigger an animation. */
	public List<String> ignoredItems = new ArrayList<>();
	/** Your own chat patterns. See README. */
	public List<CustomTrigger> customTriggers = new ArrayList<>();

	/** A chat pattern written by the player. */
	public static final class CustomTrigger {
		/** Java regular expression, searched in the chat line without colour codes. A group named "item" becomes the item name. */
		public String regex = "";
		public String tier = "CRAZY_RARE";
		public String category = "GENERAL";
		/** Headline shown above the item, e.g. "RARE SPAWN!". Empty: the tier name. */
		public String headline = "";
		/** Item name shown. Empty: the "item" group, or the matched text. */
		public String label = "";
	}

	/** A custom trigger with its pattern compiled and its values checked. */
	public record CompiledTrigger(Pattern pattern, DropTier tier, DropCategory category, String headline, String label) {
	}

	// ----- Access -----

	public static RngConfig get() {
		return instance;
	}

	public static List<CompiledTrigger> customTriggers() {
		return compiledTriggers;
	}

	public DropTier minTierValue() {
		return DropTier.parse(minTier, DropTier.RARE);
	}

	public DropTier totemMinTierValue() {
		return DropTier.parse(totemMinTier, DropTier.PRAY_RNGESUS);
	}

	public DropTier cutsceneMinTierValue() {
		return DropTier.parse(cutsceneMinTier, DropTier.PRAY_RNGESUS);
	}

	/** 0 = BRONZE, 1 = SILVER, 2 = GOLD, 3 = DIAMOND. */
	public int trophyFishMinRankValue() {
		int rank = trophyRank(trophyFishMinRank);
		return rank < 0 ? 2 : rank;
	}

	/** 0 = BRONZE, 1 = SILVER, 2 = GOLD, 3 = DIAMOND, -1 = unknown. */
	public static int trophyRank(String name) {
		if (name == null) {
			return -1;
		}
		return switch (name.trim().toUpperCase(Locale.ROOT)) {
			case "BRONZE" -> 0;
			case "SILVER" -> 1;
			case "GOLD" -> 2;
			case "DIAMOND" -> 3;
			default -> -1;
		};
	}

	public boolean isCategoryEnabled(DropCategory category) {
		Boolean value = categories.get(category.id());
		return value == null || value;
	}

	public float hudScaleValue() {
		return clamp(hudScale, 0.5F, 2.0F, 1.0F);
	}

	public float durationMultiplierValue() {
		return clamp(durationMultiplier, 0.3F, 3.0F, 1.0F);
	}

	public float soundVolumeValue() {
		return clamp(soundVolume, 0.0F, 2.0F, 1.0F);
	}

	private static float clamp(float value, float min, float max, float fallback) {
		if (Float.isNaN(value) || Float.isInfinite(value)) {
			return fallback;
		}
		return Math.max(min, Math.min(max, value));
	}

	// ----- Loading and saving -----

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/**
	 * Loads the config file, or writes the defaults if there is none.
	 *
	 * @return problems found while loading; empty if everything was fine
	 */
	public static List<String> load() {
		List<String> problems = new ArrayList<>();
		Path path = path();
		RngConfig loaded = null;
		boolean writeBack = true;

		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				loaded = GSON.fromJson(reader, RngConfig.class);
			} catch (IOException | JsonParseException e) {
				problems.add("Config file could not be read: " + e.getMessage());
				RngDropFxClient.LOGGER.error("Could not read {}, using defaults", path, e);
				// Keep the broken file so the player can fix it; do not overwrite it.
				writeBack = false;
			}
		}

		RngConfig config = loaded == null ? new RngConfig() : loaded;
		config.repair();
		compiledTriggers = compile(config, problems);
		instance = config;

		if (writeBack) {
			save();
		}
		return problems;
	}

	public static void save() {
		Path path = path();
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(instance, writer);
			}
		} catch (IOException e) {
			RngDropFxClient.LOGGER.error("Could not save {}", path, e);
		}
	}

	/** Replaces nulls left by a hand-edited file and adds new categories. */
	private void repair() {
		if (minTier == null) {
			minTier = "RARE";
		}
		if (totemMinTier == null) {
			totemMinTier = "PRAY_RNGESUS";
		}
		if (trophyFishMinRank == null) {
			trophyFishMinRank = "GOLD";
		}
		if (itemImageSource == null) {
			itemImageSource = "AUTO";
		}
		if (cutsceneMinTier == null) {
			cutsceneMinTier = "PRAY_RNGESUS";
		}
		if (themeAccent == null || Theme.parseHex(themeAccent).isEmpty()) {
			themeAccent = Theme.toHex(Theme.DEFAULT_ACCENT);
		}
		Map<String, Boolean> repaired = new LinkedHashMap<>();
		for (DropCategory category : DropCategory.values()) {
			Boolean value = categories == null ? null : categories.get(category.id());
			repaired.put(category.id(), value == null || value);
		}
		categories = repaired;
		ignoredItems = ignoredItems == null ? new ArrayList<>() : new ArrayList<>(ignoredItems);
		ignoredItems.removeIf(item -> item == null || item.isBlank());
		customTriggers = customTriggers == null ? new ArrayList<>() : new ArrayList<>(customTriggers);
		customTriggers.removeIf(trigger -> trigger == null);
	}

	private static List<CompiledTrigger> compile(RngConfig config, List<String> problems) {
		List<CompiledTrigger> result = new ArrayList<>();
		for (int i = 0; i < config.customTriggers.size(); i++) {
			CustomTrigger trigger = config.customTriggers.get(i);
			if (trigger.regex == null || trigger.regex.isBlank()) {
				problems.add("customTriggers[" + i + "]: regex is empty");
				continue;
			}
			try {
				Pattern pattern = Pattern.compile(trigger.regex);
				DropTier tier = DropTier.parse(trigger.tier, DropTier.CRAZY_RARE);
				DropCategory category = DropCategory.parse(trigger.category, DropCategory.GENERAL);
				result.add(new CompiledTrigger(pattern, tier, category,
						trigger.headline == null ? "" : trigger.headline,
						trigger.label == null ? "" : trigger.label));
			} catch (PatternSyntaxException e) {
				problems.add("customTriggers[" + i + "]: invalid regex: " + e.getDescription());
				RngDropFxClient.LOGGER.warn("Invalid custom trigger regex {}", trigger.regex, e);
			}
		}
		return List.copyOf(result);
	}
}
