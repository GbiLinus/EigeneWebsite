package dev.rngdropfx.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import net.fabricmc.loader.api.FabricLoader;

/**
 * A copy of the settings outside the game folder, so a new mod version, a new launcher instance or an
 * updated modpack starts with the settings the player already has.
 *
 * <p>Every save writes the file into the instance's {@code config} folder and the same file into the
 * shared folder. At the start the copy with the later {@code savedAt} wins, so a file a modpack ships or
 * leaves behind never beats the player's own newer settings. When neither the instance nor the shared
 * folder has the file yet (the first start after updating from 3.7 or older), the newest copy in a
 * neighbouring launcher instance or in the default {@code .minecraft} folder is taken over. Only files of
 * the same owner count, and the settings that belong to this computer ({@link SettingsCode#LOCAL}: the
 * ffmpeg path, command keys, recording, internet access ...) are left out of such a copy, so a modpack
 * someone else put together can never bring them in.
 *
 * <p>Shared folder: {@code %APPDATA%\rngdropfx} on Windows, {@code ~/Library/Application Support/rngdropfx}
 * on macOS, {@code $XDG_CONFIG_HOME/rngdropfx} (else {@code ~/.config/rngdropfx}) on Linux. The Java
 * property {@code rngdropfx.shared} names another folder, a synced cloud folder for example. In the
 * development environment the folder lies in the game folder and no other instance is searched, so
 * tests never touch the player's real settings.
 */
public final class SharedStore {
	/** Java property naming another shared folder. */
	public static final String PROPERTY = "rngdropfx.shared";
	/** The JSON field every shared file carries: when it was saved, in milliseconds. */
	public static final String SAVED_AT = "savedAt";
	/** At most this many folders are looked at per launcher folder when searching other instances. */
	private static final int MAX_NEIGHBOURS = 300;

	static final long MISSING = -1L;
	static final long BROKEN = -2L;
	/** A savedAt further ahead than this is not believed: no file may win every start for good. */
	private static final long FUTURE_SLACK = 24L * 60L * 60L * 1000L;

	/** Where the settings came from at the last start. */
	public enum Origin {
		/** The instance's own file was the newest (or sharing is off). */
		INSTANCE,
		/** The shared folder had newer settings; they were taken over. */
		SHARED,
		/** Nothing was saved yet; the settings of another instance were taken over. */
		OTHER_INSTANCE,
		/** Nothing was found anywhere; the defaults are used. */
		NEW
	}

	/** What happened to one file at the start. */
	public record Restored(Origin origin, Path from) {
	}

	/** Tests point the shared folder and the game folder elsewhere. */
	static Path dirOverride;
	static Path gameDirOverride;
	static Boolean searchOthersOverride;

	private static volatile Restored lastRestore = new Restored(Origin.INSTANCE, null);
	private static volatile String lastError;

	private SharedStore() {
	}

	// ----- Where -----

	/** The shared folder. */
	public static Path dir() {
		if (dirOverride != null) {
			return dirOverride;
		}
		String property = System.getProperty(PROPERTY);
		if (property != null && !property.isBlank()) {
			return Paths.get(property.trim());
		}
		if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
			return gameDir().resolve("rngdropfx-shared");
		}
		return osDir(System.getProperty("os.name", ""), System.getenv("APPDATA"), System.getenv("XDG_CONFIG_HOME"),
				System.getProperty("user.home", "."));
	}

	/** The shared folder for an operating system; kept apart from {@link #dir()} so tests can check every case. */
	static Path osDir(String osName, String appData, String xdgConfig, String home) {
		String os = osName.toLowerCase(Locale.ROOT);
		if (os.contains("win")) {
			Path base = appData != null && !appData.isBlank() ? Paths.get(appData) : Paths.get(home, "AppData", "Roaming");
			return base.resolve("rngdropfx");
		}
		if (os.contains("mac") || os.contains("darwin")) {
			return Paths.get(home, "Library", "Application Support", "rngdropfx");
		}
		Path base = xdgConfig != null && !xdgConfig.isBlank() ? Paths.get(xdgConfig) : Paths.get(home, ".config");
		return base.resolve("rngdropfx");
	}

	private static Path gameDir() {
		return gameDirOverride != null ? gameDirOverride : FabricLoader.getInstance().getGameDir();
	}

	private static boolean searchOthers() {
		if (searchOthersOverride != null) {
			return searchOthersOverride;
		}
		return System.getProperty(PROPERTY) != null || !FabricLoader.getInstance().isDevelopmentEnvironment();
	}

	// ----- Start -----

	/**
	 * Before {@code local} is read: puts the newest copy of the file in its place. Does nothing while
	 * sharing is off. A broken local file is kept next to it as {@code .broken} before it is replaced.
	 *
	 * @param primary   whether this is the main settings file; its result is shown in the menu
	 * @param untrusted fields left out when the file comes from another instance
	 */
	public static Restored restore(Path local, boolean enabled, boolean primary, java.util.Set<String> untrusted) {
		Restored result;
		try {
			result = restore(local, dir(), enabled, untrusted);
		} catch (RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not look for shared settings for {}", local, e);
			result = new Restored(Origin.INSTANCE, null);
		}
		if (primary) {
			lastRestore = result;
		}
		return result;
	}

	static Restored restore(Path local, Path sharedDir, boolean enabled, java.util.Set<String> untrusted) {
		if (!enabled) {
			return new Restored(Origin.INSTANCE, null);
		}
		String name = local.getFileName().toString();
		Path shared = sharedDir.resolve(name);
		long localAt = savedAt(local);
		long sharedAt = savedAt(shared);

		if (sharedAt >= 0 && sharedAt > localAt && !sameContent(shared, local)) {
			if (copyInto(shared, local)) {
				RngDropFxClient.LOGGER.info("Took over newer settings from {}", shared);
				return new Restored(Origin.SHARED, shared);
			}
			return new Restored(Origin.INSTANCE, null);
		}
		if (localAt != MISSING || sharedAt != MISSING) {
			return new Restored(Origin.INSTANCE, null);
		}
		if (!searchOthers()) {
			return new Restored(Origin.NEW, null);
		}
		Path other = newestElsewhere(name, local);
		if (other != null && copyWithout(other, local, untrusted)) {
			RngDropFxClient.LOGGER.info("Took over the settings of another instance from {}", other);
			return new Restored(Origin.OTHER_INSTANCE, other);
		}
		return new Restored(Origin.NEW, null);
	}

	/** Copies {@code from} over {@code local}; a broken local file is kept as {@code <name>.broken}. */
	private static boolean copyInto(Path from, Path local) {
		try {
			Files.createDirectories(local.toAbsolutePath().getParent());
			if (savedAt(local) == BROKEN) {
				Files.copy(local, local.resolveSibling(local.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			}
			Path temp = local.resolveSibling(local.getFileName() + ".tmp");
			Files.copy(from, temp, StandardCopyOption.REPLACE_EXISTING);
			Files.move(temp, local, StandardCopyOption.REPLACE_EXISTING);
			return true;
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not copy {} to {}", from, local, e);
			return false;
		}
	}

	/** Copies another instance's file without the given fields and without its save time. */
	private static boolean copyWithout(Path from, Path local, java.util.Set<String> untrusted) {
		try (Reader reader = Files.newBufferedReader(from, StandardCharsets.UTF_8)) {
			JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
			for (String field : untrusted) {
				json.remove(field);
			}
			json.remove(SAVED_AT);
			Files.createDirectories(local.toAbsolutePath().getParent());
			Path temp = local.resolveSibling(local.getFileName() + ".tmp");
			Files.writeString(temp, json.toString(), StandardCharsets.UTF_8);
			Files.move(temp, local, StandardCopyOption.REPLACE_EXISTING);
			return true;
		} catch (IOException | JsonParseException | IllegalStateException e) {
			RngDropFxClient.LOGGER.warn("Could not take over {}", from, e);
			return false;
		}
	}

	// ----- Save -----

	/** After {@code local} was written: writes the same file into the shared folder. */
	public static void mirror(Path local, boolean enabled) {
		if (!enabled) {
			return;
		}
		try {
			mirror(local, dir());
			lastError = null;
		} catch (IOException | RuntimeException e) {
			lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
			RngDropFxClient.LOGGER.warn("Could not write the shared copy of {}", local, e);
		}
	}

	/**
	 * Writes a file of the config folder and, if {@code share}, its shared copy. Both happen on the writer's thread: a
	 * settings menu that closes or a plan that follows the held item must not wait for the disk.
	 */
	public static void save(Path local, String text, boolean share) {
		BackgroundWriter.run(() -> {
			BackgroundWriter.writeNow(local, text);
			mirror(local, share);
		});
	}

	static void mirror(Path local, Path sharedDir) throws IOException {
		if (!Files.isRegularFile(local)) {
			return;
		}
		Files.createDirectories(sharedDir);
		Path shared = sharedDir.resolve(local.getFileName().toString());
		Path temp = sharedDir.resolve(local.getFileName() + ".tmp");
		Files.copy(local, temp, StandardCopyOption.REPLACE_EXISTING);
		Files.move(temp, shared, StandardCopyOption.REPLACE_EXISTING);
	}

	// ----- Other instances -----

	/**
	 * The newest copy of the file in another launcher instance: the neighbours of this instance (CurseForge,
	 * Modrinth, ATLauncher, GDLauncher keep {@code <instance>/config}; Prism and MultiMC
	 * {@code <instance>/.minecraft/config}, searched only if this instance has their {@code instance.cfg})
	 * and the default {@code .minecraft} folder. Nothing is searched when the game runs in the default
	 * folder itself, and only files of the game folder's owner count.
	 */
	static Path newestElsewhere(String name, Path local) {
		Path game = gameDir().toAbsolutePath().normalize();
		Path vanilla = gameDirOverride == null ? defaultMinecraftDir() : null;
		if (vanilla != null && vanilla.toAbsolutePath().normalize().equals(game)) {
			return null;
		}
		List<Path> launchers = new ArrayList<>();
		Path parent = game.getParent();
		if (parent != null) {
			launchers.add(parent);
			boolean multiMc = Files.isRegularFile(parent.resolve("instance.cfg")) || Files.isRegularFile(parent.resolve("mmc-pack.json"));
			if (multiMc && parent.getParent() != null) {
				launchers.add(parent.getParent());
			}
		}
		List<Path> candidates = new ArrayList<>();
		for (Path launcher : launchers) {
			if (!Files.isDirectory(launcher)) {
				continue;
			}
			int seen = 0;
			try (DirectoryStream<Path> children = Files.newDirectoryStream(launcher)) {
				for (Path child : children) {
					if (++seen > MAX_NEIGHBOURS) {
						break;
					}
					if (!Files.isDirectory(child)) {
						continue;
					}
					candidates.add(child.resolve("config").resolve(name));
					candidates.add(child.resolve(".minecraft").resolve("config").resolve(name));
					candidates.add(child.resolve("minecraft").resolve("config").resolve(name));
				}
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.debug("Could not look through {}", launcher, e);
			}
		}
		if (vanilla != null) {
			candidates.add(vanilla.resolve("config").resolve(name));
		}

		Object owner = owner(game);
		Path own = local.toAbsolutePath().normalize();
		Path best = null;
		long bestAt = MISSING;
		long bestTime = Long.MIN_VALUE;
		for (Path candidate : candidates) {
			Path path = candidate.toAbsolutePath().normalize();
			if (path.equals(own) || !Files.isRegularFile(path)) {
				continue;
			}
			if (owner != null && !owner.equals(owner(path))) {
				continue;
			}
			long at = savedAt(path);
			if (at < 0) {
				continue;
			}
			long time = modified(path);
			if (best == null || at > bestAt || (at == bestAt && time > bestTime)) {
				best = path;
				bestAt = at;
				bestTime = time;
			}
		}
		return best;
	}

	/** Who owns a file, or null where the system cannot tell. */
	private static Object owner(Path path) {
		try {
			return Files.getOwner(path);
		} catch (IOException | UnsupportedOperationException | SecurityException e) {
			return null;
		}
	}

	private static Path defaultMinecraftDir() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String home = System.getProperty("user.home", ".");
		if (os.contains("win")) {
			String appData = System.getenv("APPDATA");
			return appData == null ? null : Paths.get(appData, ".minecraft");
		}
		if (os.contains("mac") || os.contains("darwin")) {
			return Paths.get(home, "Library", "Application Support", "minecraft");
		}
		return Paths.get(home, ".minecraft");
	}

	// ----- Reading -----

	/** The file's {@code savedAt}: 0 if it has none, {@link #MISSING} or {@link #BROKEN}. */
	static long savedAt(Path file) {
		if (file == null || !Files.isRegularFile(file)) {
			return MISSING;
		}
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			JsonElement json = JsonParser.parseReader(reader);
			if (!json.isJsonObject()) {
				return BROKEN;
			}
			JsonObject object = json.getAsJsonObject();
			JsonElement at = object.get(SAVED_AT);
			if (at == null || !at.isJsonPrimitive() || !at.getAsJsonPrimitive().isNumber()) {
				return 0L;
			}
			long value = at.getAsLong();
			return value < 0L || value > System.currentTimeMillis() + FUTURE_SLACK ? 0L : value;
		} catch (IOException | JsonParseException | IllegalStateException | NumberFormatException e) {
			return BROKEN;
		}
	}

	/** Whether the main settings file asks for sharing; true when the file is missing or says nothing. */
	public static boolean enabledIn(Path file, String field) {
		if (file == null || !Files.isRegularFile(file)) {
			return true;
		}
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			JsonElement json = JsonParser.parseReader(reader);
			if (json.isJsonObject()) {
				JsonElement value = json.getAsJsonObject().get(field);
				if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
					return value.getAsBoolean();
				}
			}
		} catch (IOException | JsonParseException | IllegalStateException e) {
			// A broken file says nothing; sharing stays on so the shared copy can repair it.
		}
		return true;
	}

	private static boolean sameContent(Path a, Path b) {
		try {
			return Files.isRegularFile(b) && Files.mismatch(a, b) == -1L;
		} catch (IOException e) {
			return false;
		}
	}

	private static long modified(Path file) {
		try {
			FileTime time = Files.getLastModifiedTime(file);
			return time.toMillis();
		} catch (IOException e) {
			return Long.MIN_VALUE;
		}
	}

	// ----- For the menu -----

	public static Restored lastRestore() {
		return lastRestore;
	}

	/** Why the last shared copy could not be written, or null. */
	public static String lastError() {
		return lastError;
	}
}
