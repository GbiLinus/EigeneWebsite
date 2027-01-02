package dev.rngdropfx.perf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.fx.FilmWarmUp;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.items.IconTextures;
import dev.rngdropfx.ui.Atlas;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Does what would hold up the game when something of the mod is used for the first time beforehand: Java reads and
 * checks a class when it is first needed, and the graphics card translates its shaders then. The classes and the lists
 * are read on a thread of their own while the game starts; what only the game's thread may do is spread over the frames.
 */
public final class WarmUp {
	/** Mixins must not be loaded as classes, and the bridges to other mods only if those are there. */
	private static final List<String> LEFT_OUT = List.of("dev.rngdropfx.mixin.", "dev.rngdropfx.compat.");

	private static boolean menuReady;
	private static boolean worldReady;

	private WarmUp() {
	}

	/** Starts the thread for the classes and the lists; it steps back behind everything the game does itself. */
	public static void start() {
		Thread thread = new Thread(WarmUp::read, "RNG Drop FX warm-up");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
	}

	private static void read() {
		long start = System.nanoTime();
		// First what a drop needs, then the lists of the menu.
		for (String name : List.of("detect.ItemDatabase", "detect.DropDetector", "items.Shards", "items.HeadIcons", "items.Dyes", "tools.Enchants",
				"tools.Reforges", "forge.ForgeRecipes", "profit.Compactor", "profit.RiftItems")) {
			try {
				Class.forName("dev.rngdropfx." + name, true, WarmUp.class.getClassLoader());
			} catch (ClassNotFoundException | RuntimeException | LinkageError e) {
				RngDropFxClient.LOGGER.debug("Warm-up: {} skipped", name, e);
			}
		}
		try {
			dev.rngdropfx.items.Shards.all();
			dev.rngdropfx.items.HeadIcons.find("Grove Shard");
			dev.rngdropfx.items.Dyes.find("Jade Dye");
			dev.rngdropfx.forge.ForgeRecipes.all();
			dev.rngdropfx.items.ItemImages.warmUp();
			FilmWarmUp.prepare();
			// Looks up every find of the album once.
			dev.rngdropfx.stats.Album.build(dev.rngdropfx.stats.Trophies.all());
		} catch (RuntimeException | LinkageError e) {
			RngDropFxClient.LOGGER.debug("Warm-up: a list was skipped", e);
		}
		int classes = 0;
		for (String name : classes()) {
			try {
				// Loads and checks the class, but does not run anything of it: that stays where it belongs.
				Class.forName(name, false, WarmUp.class.getClassLoader()).getDeclaredMethods();
				classes++;
			} catch (ClassNotFoundException | RuntimeException | LinkageError e) {
				RngDropFxClient.LOGGER.debug("Warm-up: {} skipped", name, e);
			}
		}
		RngDropFxClient.LOGGER.debug("Warm-up: {} classes in {} ms", classes, (System.nanoTime() - start) / 1_000_000L);
	}

	/** The names of the mod's own classes, from its jar. */
	static List<String> classes() {
		List<String> names = new ArrayList<>();
		for (Path root : FabricLoader.getInstance().getModContainer(RngDropFxClient.MOD_ID).map(mod -> mod.getRootPaths()).orElse(List.of())) {
			Path code = root.resolve("dev").resolve("rngdropfx");
			if (!Files.isDirectory(code)) {
				continue;
			}
			try (Stream<Path> files = Files.walk(code)) {
				files.map(file -> root.relativize(file).toString()).filter(file -> file.endsWith(".class")).map(WarmUp::className)
						.filter(name -> LEFT_OUT.stream().noneMatch(name::startsWith)).forEach(names::add);
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.debug("Warm-up: the classes could not be listed", e);
			}
		}
		return names;
	}

	static String className(String file) {
		return file.substring(0, file.length() - ".class".length()).replace('\\', '/').replace('/', '.');
	}

	/** Whether everything is ready. Used by the automated client test. */
	public static boolean done() {
		return menuReady && FilmWarmUp.done() && !Atlas.busy();
	}

	/** The next bit of the work only the game's thread may do. Render thread, at the end of every frame. */
	public static void frame() {
		Atlas.frame();
		IconTextures.frame();
		FilmWarmUp.frame();
		Minecraft minecraft = Minecraft.getInstance();
		if (!worldReady && minecraft.level != null && minecraft.player != null) {
			// Still behind the loading screen of the first world.
			worldReady = true;
			firstWorld(minecraft);
		}
		if (!menuReady && FilmWarmUp.done()) {
			// Only before a world is entered: afterwards the menu makes its pages one by one when it is opened.
			menuReady = minecraft.level != null || RngMenuScreen.warmUp();
		}
	}

	/** What needs a world: an Enderman for the film, the item stack of a head, and the first page of the menu. */
	private static void firstWorld(Minecraft minecraft) {
		try {
			FilmWarmUp.firstWorld(minecraft);
			dev.rngdropfx.items.ItemImages.hasPackModel("Grove Shard");
			RngMenuScreen.rehearse(minecraft);
		} catch (RuntimeException | LinkageError e) {
			RngDropFxClient.LOGGER.debug("Warm-up: the first world was skipped", e);
		}
	}
}
