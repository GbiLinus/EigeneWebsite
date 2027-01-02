package dev.rngdropfx.waypoints;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.rngdropfx.config.Packed;

/**
 * Routes as text, to send to others. This mod's own code carries everything ({@value #PREFIX}...). Read are also lists of
 * points as other mods share them (JSON objects with x, y and z, their name in "name" or "options") and plain lines with
 * three coordinates and a name.
 */
public final class RouteCode {
	public static final String PREFIX = "RNGWP1-";
	private static final int MOST = 512 * 1024;
	private static final String NUMBER = "(-?\\d{1,8}(?:\\.\\d+)?)";
	/** "12 64 -30 Jade", "12, 64, -30", "x: 12, y: 64, z: -30 Jade". */
	private static final Pattern LINE = Pattern.compile(
			"(?i)^[^\\d-]*?(?:x\\s*[:=]?\\s*)?" + NUMBER + "[,;\\s]+(?:y\\s*[:=]?\\s*)?" + NUMBER + "[,;\\s]+(?:z\\s*[:=]?\\s*)?" + NUMBER + "(?:[,;\\s]+(.*))?$");

	private RouteCode() {
	}

	public static String export(Route route) {
		JsonObject out = new JsonObject();
		out.addProperty("n", route.name);
		out.addProperty("r", route.region);
		if (!route.zone.isEmpty()) {
			out.addProperty("z", route.zone);
		}
		out.addProperty("c", route.color);
		out.addProperty("o", route.numbered);
		out.addProperty("l", route.loop);
		JsonArray points = new JsonArray();
		for (Waypoint point : route.points) {
			JsonArray entry = new JsonArray();
			entry.add(point.x);
			entry.add(point.y);
			entry.add(point.z);
			if (!point.name.isEmpty()) {
				entry.add(point.name);
			}
			points.add(entry);
		}
		out.add("p", points);
		return PREFIX + Packed.pack(out.toString());
	}

	/**
	 * Reads a route.
	 *
	 * @param name   its name if the text has none
	 * @param region its region if the text has none
	 * @return the route, or null if there are no points in the text
	 */
	public static Route read(String text, String name, String region) {
		if (text == null || text.isBlank() || text.length() > MOST) {
			return null;
		}
		String trimmed = text.trim();
		Route route = new Route(name, region, Route.COLORS[0]);
		try {
			if (trimmed.startsWith(PREFIX)) {
				String json = Packed.unpack(trimmed.substring(PREFIX.length()).replaceAll("\\s+", ""), MOST);
				if (json == null) {
					return null;
				}
				own(JsonParser.parseString(json).getAsJsonObject(), route);
			} else if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
				collect(JsonParser.parseString(trimmed), route);
				byNumbers(route.points);
			} else {
				for (String line : trimmed.split("\\R")) {
					Matcher match = LINE.matcher(line.trim());
					if (match.matches()) {
						route.points.add(new Waypoint(block(match.group(1)), block(match.group(2)), block(match.group(3)), match.group(4)));
					}
				}
			}
		} catch (JsonParseException | IllegalStateException | NumberFormatException | UnsupportedOperationException | IndexOutOfBoundsException e) {
			return null;
		}
		return route.repair() && !route.points.isEmpty() ? route : null;
	}

	private static int block(String number) {
		return (int) Math.floor(Double.parseDouble(number));
	}

	private static void own(JsonObject in, Route route) {
		route.name = in.get("n").getAsString();
		route.region = in.get("r").getAsString();
		route.zone = in.has("z") ? in.get("z").getAsString() : "";
		route.color = in.get("c").getAsInt();
		route.numbered = in.get("o").getAsBoolean();
		route.loop = in.get("l").getAsBoolean();
		for (JsonElement element : in.getAsJsonArray("p")) {
			JsonArray entry = element.getAsJsonArray();
			route.points.add(new Waypoint(entry.get(0).getAsInt(), entry.get(1).getAsInt(), entry.get(2).getAsInt(), entry.size() > 3 ? entry.get(3).getAsString() : ""));
		}
	}

	/** Every object with x, y and z, however deep it lies. */
	private static void collect(JsonElement element, Route route) {
		if (element.isJsonArray()) {
			for (JsonElement child : element.getAsJsonArray()) {
				collect(child, route);
			}
			return;
		}
		if (!element.isJsonObject()) {
			return;
		}
		JsonObject object = element.getAsJsonObject();
		if (isNumber(object, "x") && isNumber(object, "y") && isNumber(object, "z")) {
			route.points.add(new Waypoint((int) Math.floor(object.get("x").getAsDouble()), (int) Math.floor(object.get("y").getAsDouble()),
					(int) Math.floor(object.get("z").getAsDouble()), name(object)));
			return;
		}
		if (route.points.isEmpty() && !name(object).isEmpty()) {
			route.name = name(object);
		}
		for (String key : object.keySet()) {
			collect(object.get(key), route);
		}
	}

	private static boolean isNumber(JsonObject object, String key) {
		return object.has(key) && object.get(key).isJsonPrimitive() && object.get(key).getAsJsonPrimitive().isNumber();
	}

	private static String name(JsonObject object) {
		JsonElement name = object.get("name");
		if (name == null && object.has("options") && object.get("options").isJsonObject()) {
			name = object.getAsJsonObject("options").get("name");
		}
		return name != null && name.isJsonPrimitive() ? name.getAsString().trim() : "";
	}

	/** Points that are all named by numbers stand in that order; the numbers themselves are made by the route. */
	private static void byNumbers(List<Waypoint> points) {
		for (Waypoint point : points) {
			if (!point.name.matches("\\d{1,6}")) {
				return;
			}
		}
		List<Waypoint> sorted = new ArrayList<>(points);
		sorted.sort(Comparator.comparingInt(point -> Integer.parseInt(point.name)));
		points.clear();
		points.addAll(sorted);
		points.forEach(point -> point.name = "");
	}
}
