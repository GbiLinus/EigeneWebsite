package dev.rngdropfx.items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;

/** The perks of the mayor and the minister now in office, from Hypixel's public election page. Never waits. */
public final class Mayor {
	private static final String URL = "https://api.hypixel.net/v2/resources/skyblock/election";
	private static final long MAX_AGE_MS = 30L * 60L * 1000L;
	private static final long RETRY_MS = 5L * 60L * 1000L;
	private static volatile Set<String> perks = Set.of();
	private static volatile long at;
	private static volatile long failedAt;
	private static volatile boolean loading;

	private Mayor() {
	}

	/** Whether a perk, e.g. "Molten Forge", is active; false while it is not known. */
	public static boolean has(String perk) {
		long now = System.currentTimeMillis();
		if (!loading && RngConfig.get().internetAccess && now - at > MAX_AGE_MS && now - failedAt > RETRY_MS) {
			loading = true;
			Net.EXECUTOR.execute(() -> {
				try {
					perks = parse(new String(Net.get(URL), StandardCharsets.UTF_8));
					at = System.currentTimeMillis();
				} catch (IOException | RuntimeException e) {
					failedAt = System.currentTimeMillis();
					RngDropFxClient.LOGGER.debug("No mayor: {}", e.toString());
				} finally {
					loading = false;
				}
			});
		}
		return perks.contains(perk.toLowerCase(Locale.ROOT));
	}

	/** The names of all active perks in lower case. */
	static Set<String> parse(String json) {
		Set<String> found = new HashSet<>();
		JsonObject mayor = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("mayor");
		if (mayor == null) {
			return found;
		}
		if (mayor.has("perks")) {
			for (JsonElement perk : mayor.getAsJsonArray("perks")) {
				found.add(perk.getAsJsonObject().get("name").getAsString().toLowerCase(Locale.ROOT));
			}
		}
		if (mayor.has("minister") && mayor.get("minister").isJsonObject() && mayor.getAsJsonObject("minister").has("perk")) {
			found.add(mayor.getAsJsonObject("minister").getAsJsonObject("perk").get("name").getAsString().toLowerCase(Locale.ROOT));
		}
		return found;
	}
}
