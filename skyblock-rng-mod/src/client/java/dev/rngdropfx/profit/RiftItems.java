package dev.rngdropfx.profit;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rngdropfx.RngDropFxClient;

/**
 * What items are worth in the Rift: how many Motes the Motes Grubber pays for one (without McGrubber's Burgers) and
 * whether it can leave the Rift, so it is worth coins outside. From Hypixel's public item list (its fields
 * {@code motes_sell_price} and {@code rift_transferrable}), as of December 2026.
 */
final class RiftItems {
	private record Entry(long motes, boolean leaves) {
	}

	private static final Map<String, Entry> ITEMS = load();

	private RiftItems() {
	}

	private static Map<String, Entry> load() {
		Map<String, Entry> items = new HashMap<>();
		try (InputStream in = RiftItems.class.getResourceAsStream("/assets/rngdropfx/rift_items.json")) {
			if (in == null) {
				throw new IOException("rift_items.json is missing");
			}
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
				items.put(entry.getKey(), new Entry(entry.getValue().getAsJsonArray().get(0).getAsLong(), entry.getValue().getAsJsonArray().get(1).getAsInt() == 1));
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read the Rift's item values", e);
		}
		return Map.copyOf(items);
	}

	/** What the Motes Grubber pays for one; 0 if it does not buy it. */
	static long motes(String id) {
		Entry entry = ITEMS.get(id);
		return entry == null ? 0L : entry.motes();
	}

	/** Whether the item can be taken out of the Rift. */
	static boolean leaves(String id) {
		Entry entry = ITEMS.get(id);
		return entry != null && entry.leaves();
	}
}
