package dev.rngdropfx.config;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Settings as a short code to keep or send to friends: the settings that differ from the defaults, as
 * JSON, compressed and written in URL-safe Base64 behind {@value #PREFIX}. Importing a code starts from
 * the defaults and takes over what the code says. Settings that belong to this computer stay as they are
 * and are never in a code: screen and microphone recording, the chat log, internet access, the ffmpeg path,
 * the player's own chat patterns, command keys, how far their Forge is, what they plan to forge and whether settings are shared between instances. So a code
 * from someone else can never switch on recording or put a command on a key.
 */
public final class SettingsCode {
	public static final String PREFIX = "RNGFX1-";
	/** Settings that stay on this computer. */
	static final Set<String> LOCAL = Set.of("clips", "clipMic", "clipMicDevice", "ffmpegPath", "internetAccess", "chatLog", "customTriggers",
			"commandKeys", "commandKeyList", "sharedSettings", "savedAt", "forgeHotm", "forgeQuick", "forgePlan", "forgePlanStart", "forgePlanCount",
			"forgePlanHave", "shardsLookupOnly", "tikiFilm", "albumTestsCleaned", "filmFault");
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	private static final int MAX_JSON = 256 * 1024;
	private static final String BACKUP_FILE = "rngdropfx-before-import.json";

	/** A read code: its settings, or the language key of what is wrong with it. */
	public record Decoded(JsonObject settings, String error) {
		public boolean ok() {
			return settings != null;
		}
	}

	private SettingsCode() {
	}

	/** The defaults as a loaded config has them (lists of areas and animations filled in). */
	private static RngConfig defaults() {
		RngConfig defaults = new RngConfig();
		defaults.repairValues();
		return defaults;
	}

	/**
	 * A repaired copy, so settings that mean the same are written the same (an empty list of areas and
	 * one that names every area as "default", for example).
	 */
	private static RngConfig normalized(RngConfig config) {
		RngConfig copy = GSON.fromJson(GSON.toJson(config), RngConfig.class);
		copy.repairValues();
		// When the settings were saved says nothing about what they are.
		copy.savedAt = 0L;
		return copy;
	}

	/** The code of these settings. */
	public static String export(RngConfig config) {
		JsonObject current = GSON.toJsonTree(normalized(config)).getAsJsonObject();
		JsonObject defaults = GSON.toJsonTree(defaults()).getAsJsonObject();
		JsonObject changed = new JsonObject();
		for (Map.Entry<String, JsonElement> entry : current.entrySet()) {
			if (!LOCAL.contains(entry.getKey()) && !Objects.equals(entry.getValue(), defaults.get(entry.getKey()))) {
				changed.add(entry.getKey(), entry.getValue());
			}
		}
		byte[] json = changed.toString().getBytes(StandardCharsets.UTF_8);
		Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
		deflater.setInput(json);
		deflater.finish();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		while (!deflater.finished()) {
			out.write(buffer, 0, deflater.deflate(buffer));
		}
		deflater.end();
		return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
	}

	/** Reads a code; spaces and line breaks in it are ignored. */
	public static Decoded decode(String code) {
		if (code == null || code.isBlank()) {
			return new Decoded(null, "rngdropfx.profile.error.empty");
		}
		String text = code.replaceAll("\\s+", "");
		if (!text.startsWith(PREFIX)) {
			return new Decoded(null, "rngdropfx.profile.error.prefix");
		}
		try {
			byte[] packed = Base64.getUrlDecoder().decode(text.substring(PREFIX.length()));
			Inflater inflater = new Inflater();
			inflater.setInput(packed);
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[4096];
			while (!inflater.finished()) {
				int read = inflater.inflate(buffer);
				if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
					inflater.end();
					return new Decoded(null, "rngdropfx.profile.error.broken");
				}
				out.write(buffer, 0, read);
				if (out.size() > MAX_JSON) {
					inflater.end();
					return new Decoded(null, "rngdropfx.profile.error.broken");
				}
			}
			inflater.end();
			JsonElement json = JsonParser.parseString(out.toString(StandardCharsets.UTF_8));
			if (!json.isJsonObject()) {
				return new Decoded(null, "rngdropfx.profile.error.broken");
			}
			JsonObject settings = json.getAsJsonObject();
			if (build(settings, defaults()) == null) {
				return new Decoded(null, "rngdropfx.profile.error.broken");
			}
			return new Decoded(settings, null);
		} catch (IllegalArgumentException | DataFormatException | JsonParseException | IllegalStateException e) {
			return new Decoded(null, "rngdropfx.profile.error.broken");
		}
	}

	/**
	 * The settings a code stands for: the defaults, with what the code says, and this computer's own
	 * settings from {@code current}. Null if a value in the code has the wrong type.
	 */
	public static RngConfig build(JsonObject settings, RngConfig current) {
		JsonObject tree = GSON.toJsonTree(defaults()).getAsJsonObject();
		for (Map.Entry<String, JsonElement> entry : settings.entrySet()) {
			// Settings this version does not know are left out.
			if ((tree.has(entry.getKey()) || OldLooks.KEYS.contains(entry.getKey())) && !LOCAL.contains(entry.getKey())) {
				tree.add(entry.getKey(), entry.getValue());
			}
		}
		JsonObject own = GSON.toJsonTree(current).getAsJsonObject();
		for (String key : LOCAL) {
			if (own.has(key)) {
				tree.add(key, own.get(key));
			}
		}
		try {
			RngConfig result = GSON.fromJson(tree, RngConfig.class);
			if (result == null) {
				return null;
			}
			result.repairValues();
			return result;
		} catch (JsonParseException | IllegalStateException | NumberFormatException | UnsupportedOperationException e) {
			return null;
		}
	}

	/** How many settings differ between two configs, by what they mean. */
	public static int changes(RngConfig a, RngConfig b) {
		return differences(a, b).size();
	}

	/** The names of the settings that differ between two configs. */
	public static java.util.List<String> differences(RngConfig a, RngConfig b) {
		JsonObject left = GSON.toJsonTree(normalized(a)).getAsJsonObject();
		JsonObject right = GSON.toJsonTree(normalized(b)).getAsJsonObject();
		java.util.Set<String> keys = new java.util.TreeSet<>(left.keySet());
		keys.addAll(right.keySet());
		java.util.List<String> names = new java.util.ArrayList<>();
		for (String key : keys) {
			if (!Objects.equals(left.get(key), right.get(key))) {
				names.add(key);
			}
		}
		return names;
	}

	// ----- Applying, with a way back -----

	private static Path backupPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(BACKUP_FILE);
	}

	/** Uses these settings from now on; the ones before can be brought back with {@link #undo()}. */
	public static void apply(RngConfig settings) {
		RngConfig config = RngConfig.get();
		BackgroundWriter.write(backupPath(), GSON.toJson(config));
		undoable = true;
		config.copyFrom(settings);
		RngConfig.save();
	}

	/** Whether there is a file to go back to; null until the disk was asked once. The menu asks in every frame. */
	private static Boolean undoable;

	/** Whether there are settings from before an import to go back to. */
	public static boolean canUndo() {
		if (undoable == null) {
			undoable = Files.isRegularFile(backupPath());
		}
		return undoable;
	}

	/**
	 * Brings back the settings from before the last import.
	 *
	 * @return false if there are none
	 */
	public static boolean undo() {
		Path path = backupPath();
		// The import may have been a moment ago.
		BackgroundWriter.flush(2000L);
		if (!Files.isRegularFile(path)) {
			undoable = false;
			return false;
		}
		try {
			RngConfig before = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), RngConfig.class);
			if (before == null) {
				return false;
			}
			RngConfig.get().copyFrom(before);
			RngConfig.save();
			Files.deleteIfExists(path);
			undoable = false;
			return true;
		} catch (IOException | JsonParseException e) {
			RngDropFxClient.LOGGER.warn("Could not bring back the settings from before the import", e);
			return false;
		}
	}
}
