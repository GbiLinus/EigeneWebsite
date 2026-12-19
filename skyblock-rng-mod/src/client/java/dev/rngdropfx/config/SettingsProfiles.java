package dev.rngdropfx.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;
import net.fabricmc.loader.api.FabricLoader;

/** Saved settings profiles: a name and a code each, kept in {@code config/rngdropfx-profiles.json}. */
public final class SettingsProfiles {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	public static final int MAX = 20;

	/** One saved profile. */
	public static final class Profile {
		public String name;
		public String code;
		public long savedAt;
	}

	private static final class Data {
		List<Profile> profiles = new ArrayList<>();
	}

	private static Data data;
	/** Where the profiles are stored; tests point it elsewhere. */
	static Path file;

	private SettingsProfiles() {
	}

	private static Path path() {
		return file != null ? file : FabricLoader.getInstance().getConfigDir().resolve("rngdropfx-profiles.json");
	}

	private static void ensureLoaded() {
		if (data != null) {
			return;
		}
		data = new Data();
		Path path = path();
		if (!Files.exists(path)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			Data read = GSON.fromJson(reader, Data.class);
			if (read != null && read.profiles != null) {
				read.profiles.removeIf(profile -> profile == null || profile.name == null || profile.code == null);
				data = read;
			}
		} catch (IOException | JsonParseException e) {
			RngDropFxClient.LOGGER.error("Could not read {}", path, e);
		}
	}

	private static void save() {
		Path path = path();
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
				GSON.toJson(data, writer);
			}
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			RngDropFxClient.LOGGER.error("Could not save {}", path, e);
		}
	}

	public static synchronized List<Profile> all() {
		ensureLoaded();
		return new ArrayList<>(data.profiles);
	}

	/**
	 * Saves a code under a name; a profile of the same name is replaced.
	 *
	 * @return false if the name is blank or there are too many profiles
	 */
	public static synchronized boolean save(String name, String code) {
		ensureLoaded();
		String trimmed = name == null ? "" : name.trim();
		if (trimmed.isEmpty() || code == null) {
			return false;
		}
		if (trimmed.length() > 32) {
			trimmed = trimmed.substring(0, 32);
		}
		String key = trimmed;
		boolean replaced = data.profiles.removeIf(profile -> profile.name.equalsIgnoreCase(key));
		if (!replaced && data.profiles.size() >= MAX) {
			return false;
		}
		Profile profile = new Profile();
		profile.name = trimmed;
		profile.code = code;
		profile.savedAt = System.currentTimeMillis();
		data.profiles.add(0, profile);
		save();
		return true;
	}

	public static synchronized void delete(String name) {
		ensureLoaded();
		if (data.profiles.removeIf(profile -> profile.name.equals(name))) {
			save();
		}
	}

	/** For tests: read from this file. */
	static synchronized void useFile(Path path) {
		file = path;
		data = null;
	}
}
