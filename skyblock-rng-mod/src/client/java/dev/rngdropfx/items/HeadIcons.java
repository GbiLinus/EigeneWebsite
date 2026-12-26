package dev.rngdropfx.items;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;

/**
 * The heads of SkyBlock pets, special dyes and attribute shards. Neither is in Hypixel's public item list, so without
 * this they would show the category icon. Pets and dyes are player heads with their own skin; the
 * skins are the textures NotEnoughUpdates' public repository lists (MIT License, Moulberry), bundled
 * as {@code assets/rngdropfx/heads.json}: for each pet and dye its SkyBlock ID and the hash of its
 * skin on Mojang's texture server.
 */
public final class HeadIcons {
	/** The hashes of the skins seen so far, by their texture data. */
	private static final Map<String, String> HASHES = new java.util.concurrent.ConcurrentHashMap<>();
	private static final int MOST_HASHES = 1000;
	/** "Lvl 100] ", "[Lvl 1] ": the level in front of a pet's name. */
	private static final Pattern LEVEL = Pattern.compile("^\\[?Lvl \\d+\\]\\s*", Pattern.CASE_INSENSITIVE);
	private static final Pattern RARITY = Pattern.compile("^(?:common|uncommon|rare|epic|legendary|mythic)\\s+", Pattern.CASE_INSENSITIVE);
	private static final Pattern PET_SUFFIX = Pattern.compile("\\s+pet$", Pattern.CASE_INSENSITIVE);

	private static Map<String, SkyblockItem> pets;
	private static Map<String, SkyblockItem> dyes;

	private HeadIcons() {
	}

	/**
	 * The head for a pet ("Scatha Pet", "[Lvl 1] Scatha", "Legendary Ender Dragon") or a dye ("Jade Dye"),
	 * or null.
	 */
	public static SkyblockItem find(String name) {
		load();
		String cleaned = ItemNames.clean(name);
		if (cleaned.isEmpty()) {
			return null;
		}
		SkyblockItem dye = dyes.get(ItemNames.key(cleaned));
		if (dye != null) {
			return dye;
		}
		String pet = LEVEL.matcher(cleaned).replaceFirst("");
		pet = RARITY.matcher(pet).replaceFirst("");
		pet = PET_SUFFIX.matcher(pet).replaceFirst("");
		SkyblockItem petHead = pets.get(ItemNames.key(pet));
		if (petHead != null) {
			return petHead;
		}
		// Attribute shards are heads too (see Shards).
		Shards.Shard shard = Shards.find(cleaned);
		if (shard != null && !shard.skin().isEmpty()) {
			return head(shard.id(), shard.name(), shard.skin());
		}
		return null;
	}

	/** How many pets and dyes are known; for the tests. */
	static int size() {
		load();
		return pets.size() + dyes.size();
	}

	private static synchronized void load() {
		if (pets != null) {
			return;
		}
		Map<String, SkyblockItem> petMap = new HashMap<>();
		Map<String, SkyblockItem> dyeMap = new HashMap<>();
		try (InputStream in = HeadIcons.class.getResourceAsStream("/assets/rngdropfx/heads.json")) {
			if (in != null) {
				try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
					JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
					read(root.getAsJsonObject("pets"), petMap, "PET_");
					read(root.getAsJsonObject("dyes"), dyeMap, "");
				}
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read the pet and dye heads", e);
		}
		dyes = dyeMap;
		pets = petMap;
	}

	private static void read(JsonObject section, Map<String, SkyblockItem> into, String idPrefix) {
		if (section == null) {
			return;
		}
		for (Map.Entry<String, JsonElement> entry : section.entrySet()) {
			String name = entry.getKey();
			String id = idPrefix + entry.getValue().getAsJsonArray().get(0).getAsString();
			String hash = entry.getValue().getAsJsonArray().get(1).getAsString();
			into.put(ItemNames.key(name), head(id, name, hash));
		}
	}

	static SkyblockItem head(String id, String name, String hash) {
		String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
		String skin = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
		return new SkyblockItem(id, name, "SKULL_ITEM", 3, "", skin, "", false, -1, "", "");
	}

	/** The hash of a head's skin on Mojang's texture server, from its base64 texture data; empty if there is none. */
	public static String skinHash(String skinBase64) {
		if (skinBase64 == null || skinBase64.isEmpty()) {
			return "";
		}
		// An animation asks in every frame for the head it shows.
		String known = HASHES.get(skinBase64);
		if (known == null) {
			known = readHash(skinBase64);
			if (HASHES.size() >= MOST_HASHES) {
				HASHES.clear();
			}
			HASHES.put(skinBase64, known);
		}
		return known;
	}

	private static String readHash(String skinBase64) {
		try {
			String json = new String(Base64.getDecoder().decode(skinBase64.trim()), StandardCharsets.UTF_8);
			JsonObject skin = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN");
			String url = skin.get("url").getAsString();
			String hash = url.substring(url.lastIndexOf('/') + 1);
			return hash.matches("[0-9a-f]{32,80}") ? hash : "";
		} catch (RuntimeException e) {
			return "";
		}
	}
}
