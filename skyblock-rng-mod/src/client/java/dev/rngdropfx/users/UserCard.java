package dev.rngdropfx.users;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.chat.TextLook;
import dev.rngdropfx.config.Packed;
import dev.rngdropfx.config.RngConfig;

/**
 * What players with this mod know of each other: who you are and how you made your name look. Nothing in it is free text:
 * the name is the one of the account, and a look is made of colours and choices, so a card cannot carry a message.
 *
 * @param id    the account's id, 32 hexadecimal digits
 * @param looks how the name looks; null for a player who gave it no look
 * @param time  when the card was written, in milliseconds
 */
public record UserCard(String id, String name, NameStyle.Looks looks, long time) {
	/** What a code for friends starts with. */
	public static final String PREFIX = "RNGME1-";
	private static final int VERSION = 1;
	private static final Pattern NAME = Pattern.compile("\\w{1,16}");
	private static final Pattern ID = Pattern.compile("[0-9a-f]{32}");
	private static final int MAX_JSON = 4096;

	/** Your own card, from the settings. */
	public static UserCard own(UUID id, String name, RngConfig config, long time) {
		return new UserCard(id.toString().replace("-", ""), name, config.nameLook.on ? NameStyle.Looks.of(config) : null, time);
	}

	/** Whether both say the same, whenever they were written. */
	public boolean same(UserCard other) {
		return other != null && id.equals(other.id) && name.equals(other.name) && java.util.Objects.equals(looks, other.looks);
	}

	// ----- As JSON -----

	public JsonObject json() {
		JsonObject card = new JsonObject();
		card.addProperty("v", VERSION);
		card.addProperty("id", id);
		card.addProperty("name", name);
		card.addProperty("t", time);
		if (looks != null) {
			JsonObject look = new JsonObject();
			look.add("name", json(looks.name()));
			part(look, "rank", looks.rank(), looks.joined());
			part(look, "level", looks.level(), looks.level() == looks.name());
			if (!looks.before().isEmpty()) {
				look.addProperty("before", looks.before());
			}
			if (!looks.after().isEmpty()) {
				look.addProperty("after", looks.after());
			}
			card.add("look", look);
		}
		return card;
	}

	/** Rank or level: not there if it stays as it is, "name" if it looks like the name. */
	private static void part(JsonObject out, String key, TextLook look, boolean likeName) {
		if (look != null && likeName) {
			out.addProperty(key, "name");
		} else if (look != null) {
			out.add(key, json(look));
		}
	}

	private static JsonObject json(TextLook look) {
		JsonObject out = new JsonObject();
		out.addProperty("c", TextLook.write(look.stops()));
		if (look.effect() != TextFx.Effect.NONE) {
			out.addProperty("e", look.effect().name());
		}
		if (look.motion() != TextFx.Motion.NONE) {
			out.addProperty("m", look.motion().name());
		}
		if (look.moves() && look.speed() != 1.0F) {
			out.addProperty("s", Math.round(look.speed() * 100.0F) / 100.0);
		}
		String letters = (look.bold() ? "b" : "") + (look.italic() ? "i" : "") + (look.underline() ? "u" : "");
		if (!letters.isEmpty()) {
			out.addProperty("f", letters);
		}
		return out;
	}

	/** Reads a card, whoever wrote it: what is not right about a look is left out, a card without a good name or id is none (null). */
	public static UserCard read(JsonElement element) {
		try {
			if (element == null || !element.isJsonObject()) {
				return null;
			}
			JsonObject card = element.getAsJsonObject();
			String id = text(card, "id");
			String name = text(card, "name");
			if (!ID.matcher(id).matches() || !NAME.matcher(name).matches()) {
				return null;
			}
			long time = card.has("t") ? card.get("t").getAsLong() : 0L;
			JsonObject look = card.has("look") && card.get("look").isJsonObject() ? card.getAsJsonObject("look") : null;
			TextLook named = look == null ? null : look(look.get("name"));
			if (named == null) {
				return new UserCard(id, name, null, time);
			}
			boolean joined = "name".equals(text(look, "rank"));
			TextLook level = "name".equals(text(look, "level")) ? named : look(look.get("level"));
			return new UserCard(id, name, new NameStyle.Looks(named, joined ? named : look(look.get("rank")), level, joined, sign(look, "before"), sign(look, "after")), time);
		} catch (IllegalStateException | NumberFormatException | UnsupportedOperationException e) {
			return null;
		}
	}

	private static TextLook look(JsonElement element) {
		if (element == null || !element.isJsonObject()) {
			return null;
		}
		JsonObject look = element.getAsJsonObject();
		float speed = look.has("s") ? look.get("s").getAsFloat() : 1.0F;
		String letters = text(look, "f");
		return new TextLook(TextLook.parse(text(look, "c")), TextFx.Effect.parse(text(look, "e")), TextFx.Motion.parse(text(look, "m")),
				Float.isFinite(speed) ? Math.max(0.0F, Math.min(3.0F, speed)) : 1.0F, letters.contains("b"), letters.contains("i"), letters.contains("u"));
	}

	private static String sign(JsonObject look, String key) {
		String sign = text(look, key);
		return NameStyle.SYMBOLS.contains(sign) ? sign : "";
	}

	private static String text(JsonObject object, String key) {
		JsonElement value = object.get(key);
		return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
	}

	// ----- As a code -----

	/** A code that a friend can take in by hand. */
	public String code() {
		return PREFIX + Packed.pack(json().toString());
	}

	/** The card of a code; null if it is none. */
	public static UserCard ofCode(String code) {
		String text = code == null ? "" : code.replaceAll("\\s+", "");
		if (!text.toUpperCase(Locale.ROOT).startsWith(PREFIX)) {
			return null;
		}
		String json = Packed.unpack(text.substring(PREFIX.length()), MAX_JSON);
		try {
			return json == null ? null : read(JsonParser.parseString(json));
		} catch (JsonParseException e) {
			return null;
		}
	}
}
