package dev.rngdropfx.waypoints;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.BackgroundWriter;
import dev.rngdropfx.config.KeptFile;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SharedStore;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Every route of the player, kept in {@code config/rngdropfx-waypoints.json} and, while settings are shared, in the shared
 * folder too. Only used on the game's thread. Whoever changes a route calls {@link #changed()}.
 */
public final class Waypoints {
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	public static final int MAX_ROUTES = 100;
	public static final int MAX_POINTS = 500;
	/** The longest name of a route or a point. */
	public static final int NAME = 32;
	private static final int FAR = 30_000_000;

	private static final class Data {
		/** When the file was last saved; the newer of two copies wins at the start (see {@link SharedStore}). */
		long savedAt;
		List<Route> routes = new ArrayList<>();
	}

	private static Data data;
	/** Where the routes are stored; tests point it elsewhere. */
	private static Path file;

	private Waypoints() {
	}

	private static Path path() {
		return file != null ? file : FabricLoader.getInstance().getConfigDir().resolve("rngdropfx-waypoints.json");
	}

	private static Data data() {
		if (data == null) {
			data = new Data();
			Path path = path();
			if (file == null) {
				SharedStore.restore(path, RngConfig.get().sharedSettings, false, java.util.Set.of());
			}
			Data read = KeptFile.read(path, reader -> GSON.fromJson(reader, Data.class)).value();
			if (read != null && read.routes != null) {
				read.routes.removeIf(route -> route == null || !route.repair());
				data = read;
			}
		}
		return data;
	}

	/** Every route, in the player's order. The list itself is not to be changed. */
	public static List<Route> all() {
		return Collections.unmodifiableList(data().routes);
	}

	public static Route find(String id) {
		for (Route route : data().routes) {
			if (route.id.equals(id)) {
				return route;
			}
		}
		return null;
	}

	/** Saves; to be called after every change. */
	public static void changed() {
		Data data = data();
		data.savedAt = System.currentTimeMillis();
		if (file == null) {
			SharedStore.save(path(), GSON.toJson(data), RngConfig.get().sharedSettings);
			return;
		}
		try {
			BackgroundWriter.writeNow(file, GSON.toJson(data));
		} catch (IOException e) {
			RngDropFxClient.LOGGER.error("Could not save {}", file, e);
		}
	}

	/** A new, empty route for this region; null if there are too many. */
	public static Route create(String name, String region) {
		return add(new Route(shorten(name, NAME), region, Route.COLORS[data().routes.size() % Route.COLORS.length]));
	}

	/** Takes in a route, e.g. one from a code, as the first of the list; null if there are too many. */
	public static Route add(Route route) {
		if (data().routes.size() >= MAX_ROUTES || !route.repair()) {
			return null;
		}
		data().routes.addFirst(route);
		changed();
		return route;
	}

	public static void delete(Route route) {
		if (data().routes.remove(route)) {
			changed();
		}
	}

	/**
	 * Adds a point at the end.
	 *
	 * @return false if the route is full or has a point on this block already
	 */
	public static boolean addPoint(Route route, int x, int y, int z, String name) {
		if (route.points.size() >= MAX_POINTS || !inWorld(x, y, z)) {
			return false;
		}
		for (Waypoint point : route.points) {
			if (point.at(x, y, z)) {
				return false;
			}
		}
		route.points.add(new Waypoint(x, y, z, shorten(name, NAME)));
		changed();
		return true;
	}

	public static void removePoint(Route route, int index) {
		if (index >= 0 && index < route.points.size()) {
			route.points.remove(index);
			changed();
		}
	}

	/** Moves a point to another place of the order; the numbers of those between move along. */
	public static void movePoint(Route route, int from, int to) {
		if (from != to && from >= 0 && to >= 0 && from < route.points.size() && to < route.points.size()) {
			route.points.add(to, route.points.remove(from));
			changed();
		}
	}

	static boolean inWorld(int x, int y, int z) {
		return Math.abs(x) <= FAR && Math.abs(z) <= FAR && Math.abs(y) <= 4096;
	}

	/** A name without line breaks and not longer than this. */
	static String shorten(String text, int most) {
		if (text == null) {
			return "";
		}
		String clean = text.replaceAll("[\\p{Cntrl}§]+", " ").trim();
		return clean.length() <= most ? clean : clean.substring(0, most).trim();
	}

	/** For tests: forget what is loaded and keep it in this file from now on; null for the real one. */
	public static void useFile(Path path) {
		file = path;
		data = null;
	}
}
