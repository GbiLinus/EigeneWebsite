package dev.rngdropfx.users;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.config.KeptFile;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SharedStore;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * The players who use this mod too: those of the list (see {@link UserSync}) and friends whose code you took in. Behind
 * their names stands the sign of the mod, and their names have the looks they gave them, in the chat, the tab list and over
 * their heads. Names are found in the lines as the server sends them, so nothing is asked about the players you meet.
 */
public final class ModUsers {
	public static final int MAX_FRIENDS = 200;
	private static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "tag"));
	/** The sign of the mod in that font. */
	static final String SIGN = "\uE000";
	/** Before this, a chat line names who speaks. */
	private static final String SPEAKS = ": ";
	/** So many lines are remembered in their looks: the tab list asks for every one of its names in every frame. */
	private static final int REMEMBERED = 256;

	private static Map<String, UserCard> listed = Map.of();
	private static List<UserCard> friends;
	/** Both by name; a friend's code counts only if the list does not know the player. */
	private static Map<String, UserCard> known = Map.of();
	private static boolean stale = true;
	/** Where the friends are stored; tests point it elsewhere. */
	private static Path file;

	private record Done(Component line, Component styled) {
	}

	private static final Map<String, Done> DONE = new LinkedHashMap<>(REMEMBERED, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Done> eldest) {
			return size() > REMEMBERED;
		}
	};
	private static int doneFor;

	private ModUsers() {
	}

	// ----- Who -----

	/** The list as it was downloaded. Only on the game's thread. */
	public static void setListed(Collection<UserCard> cards) {
		Map<String, UserCard> byName = new HashMap<>();
		for (UserCard card : cards) {
			// Two accounts cannot have a name at once; the later card knows better.
			byName.merge(card.name(), card, (a, b) -> a.time() >= b.time() ? a : b);
		}
		listed = byName;
		stale = true;
	}

	private static Map<String, UserCard> known() {
		if (stale) {
			stale = false;
			Map<String, UserCard> all = new HashMap<>();
			for (UserCard friend : friends()) {
				all.put(friend.name(), friend);
			}
			all.putAll(listed);
			all.remove(NameStyle.ownName());
			known = all;
			DONE.clear();
		}
		return known;
	}

	/** The card of this player; null for one who does not use the mod as far as is known. */
	public static UserCard find(String name) {
		return known().get(name);
	}

	/** Whether the list has a card of this account. */
	static boolean isListed(String id) {
		for (UserCard card : listed.values()) {
			if (card.id().equals(id)) {
				return true;
			}
		}
		return false;
	}

	/** How many players with the mod the list names. */
	public static int listed() {
		return listed.size();
	}

	// ----- Friends -----

	private static Path path() {
		return file != null ? file : FabricLoader.getInstance().getConfigDir().resolve("rngdropfx-friends.json");
	}

	/** For tests: forget everything and keep the friends in this file from now on; null for the real one. */
	public static void useFile(Path path) {
		file = path;
		friends = null;
		listed = Map.of();
		stale = true;
	}

	public static List<UserCard> friends() {
		if (friends == null) {
			friends = new ArrayList<>();
			if (file == null) {
				SharedStore.restore(path(), RngConfig.get().sharedSettings, false, java.util.Set.of());
			}
			JsonElement read = KeptFile.read(path(), JsonParser::parseReader).value();
			if (read != null && read.isJsonObject() && read.getAsJsonObject().get("friends") instanceof JsonArray cards) {
				friends.addAll(readAll(cards));
			}
		}
		return java.util.Collections.unmodifiableList(friends);
	}

	static List<UserCard> readAll(JsonArray cards) {
		List<UserCard> out = new ArrayList<>();
		for (JsonElement element : cards) {
			UserCard card = UserCard.read(element);
			if (card != null) {
				out.add(card);
			}
		}
		return out;
	}

	/** Takes in a friend, or a newer card of one. */
	public static boolean addFriend(UserCard card) {
		friends();
		friends.removeIf(friend -> friend.id().equals(card.id()) || friend.name().equals(card.name()));
		if (friends.size() >= MAX_FRIENDS) {
			return false;
		}
		friends.addFirst(card);
		saveFriends();
		return true;
	}

	public static void removeFriend(UserCard card) {
		friends();
		if (friends.remove(card)) {
			saveFriends();
		}
	}

	private static void saveFriends() {
		stale = true;
		com.google.gson.JsonObject out = new com.google.gson.JsonObject();
		out.addProperty("savedAt", System.currentTimeMillis());
		JsonArray cards = new JsonArray();
		friends.forEach(friend -> cards.add(friend.json()));
		out.add("friends", cards);
		if (file == null) {
			SharedStore.save(path(), out.toString(), RngConfig.get().sharedSettings);
		} else {
			try {
				dev.rngdropfx.config.BackgroundWriter.writeNow(file, out.toString());
			} catch (java.io.IOException e) {
				RngDropFxClient.LOGGER.error("Could not save {}", file, e);
			}
		}
	}

	// ----- How they look -----

	/**
	 * The sign that stands behind the name of a player with the mod.
	 *
	 * @param told whether it says what it means under the mouse; for the chat
	 */
	public static Component sign(boolean told) {
		Style style = Style.EMPTY.withFont(FONT).withColor(0xFFFFFF).withoutShadow();
		if (told) {
			style = style.withHoverEvent(new HoverEvent.ShowText(Component.translatable("rngdropfx.users.sign")));
		}
		return Component.literal(" ").append(Component.literal(SIGN).withStyle(style));
	}

	private static final Component PLAIN_SIGN = sign(false);

	/** Whether the others see the sign behind your name. */
	private static boolean ownSign(RngConfig config) {
		return config.userTags && config.userShare && UserSync.INSTANCE.published();
	}

	/** A line of the chat: your name and those of the players it is from or about. What somebody says stays as they said it. */
	public static Component chat(Component line) {
		if (line == null) {
			return null;
		}
		RngConfig config = RngConfig.get();
		boolean own = ownSign(config);
		boolean others = (config.userTags || config.userLooks) && !known().isEmpty();
		if (!own && !others) {
			return NameStyle.style(line);
		}
		String plain = line.getString();
		int speaks = plain.indexOf(SPEAKS);
		String where = speaks < 0 ? plain : plain.substring(0, speaks);
		Component out = others ? style(line, where, config, true) : line;
		return NameStyle.style(out, own && !NameStyle.ownName().isEmpty() && where.contains(NameStyle.ownName()) ? sign(true) : null);
	}

	/** A name of the tab list or over a head; asked for in every frame. */
	public static Component name(Component line, boolean styleOwn) {
		if (line == null) {
			return null;
		}
		RngConfig config = RngConfig.get();
		Component out = line;
		if ((config.userTags || config.userLooks) && !known().isEmpty()) {
			int settings = (config.userTags ? 1 : 0) | (config.userLooks ? 2 : 0);
			if (settings != doneFor) {
				doneFor = settings;
				DONE.clear();
			}
			String plain = line.getString();
			Done done = DONE.get(plain);
			if (done == null || !done.line.equals(line)) {
				done = new Done(line, style(line, plain, config, false));
				DONE.put(plain, done);
			}
			out = done.styled;
		}
		Component tail = ownSign(config) ? PLAIN_SIGN : null;
		return styleOwn || tail != null ? NameStyle.style(out, tail) : out;
	}

	/**
	 * @param where the beginning of the line, in which names are looked for
	 * @param told  whether the signs say what they mean under the mouse
	 */
	static Component style(Component line, String where, RngConfig config, boolean told) {
		Map<String, UserCard> all = known();
		List<UserCard> found = null;
		int from = -1;
		for (int i = 0; i <= where.length(); i++) {
			boolean letter = i < where.length() && isNameChar(where.charAt(i));
			if (letter && from < 0) {
				from = i;
			} else if (!letter && from >= 0) {
				UserCard card = i - from > 16 ? null : all.get(where.substring(from, i));
				if (card != null && (found == null || !found.contains(card)) && isPlayer(where, from, card.name())) {
					found = found == null ? new ArrayList<>() : found;
					found.add(card);
				}
				from = -1;
			}
		}
		if (found == null) {
			return line;
		}
		Component out = line;
		for (UserCard card : found) {
			out = NameStyle.apply(out, card.name(), config.userLooks ? card.looks() : null, !config.userTags ? null : told ? sign(true) : PLAIN_SIGN);
		}
		return out;
	}

	/**
	 * Whether this word is meant as a name. Some players are called like an everyday word ("Bank", "Mage"); such a word
	 * counts only behind a rank, a level or the name of a channel, or while that player is around.
	 */
	private static boolean isPlayer(String text, int at, String name) {
		if (!everyday(name) || NameStyle.introduced(text, at)) {
			return true;
		}
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft != null && minecraft.getConnection() != null && minecraft.getConnection().getPlayerInfo(name) != null;
	}

	/** A name that could be a word: letters only, and no capital but the first. */
	static boolean everyday(String name) {
		for (int i = 0; i < name.length(); i++) {
			char c = name.charAt(i);
			if (c == '_' || Character.isDigit(c) || i > 0 && Character.isUpperCase(c)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isNameChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}
}
