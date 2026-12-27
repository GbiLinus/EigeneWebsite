package dev.rngdropfx.detect;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rare sea creatures and the line each of them sends when it is on <em>your</em> hook, as the Hypixel SkyBlock Wiki
 * gives them (2026-12).
 *
 * <p>These lines go only to the one who fished the creature up. What others catch must not count as yours: for a Reindrake
 * the whole lobby reads "WOAH! [MVP+] Steve summoned a Reindrake from the depths!". So a line counts if it is one of these,
 * word for word, or if it speaks to you ("You hooked ...").
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested.
 */
public final class SeaCreatures {
	/** A creature of yours and the place of its name in the line; -1 if the line does not name it. */
	public record Catch(String name, int start, boolean top) {
	}

	private record Creature(String name, boolean top) {
	}

	private static final Map<String, Creature> LINES = new HashMap<>();

	static {
		line("Titanoboa", true, "A massive Titanoboa surfaces. Its body stretches as far as the eye can see.");
		line("Wiki Tiki", true, "The water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! You shall pay the price.");
		line("Lord Jawbus", true, "You have angered a legendary creature... Lord Jawbus has arrived.");
		line("Thunder", true, "You hear a massive rumble as Thunder emerges.");
		line("Ragnarok", true, "The sky darkens and the air thickens. The end times are upon us: Ragnarok is here.");
		line("Plhlegblast", true, "WOAH! A Plhlegblast appeared.");
		line("The Loch Emperor", true, "The Loch Emperor arises from the depths.");
		line("The Loch Emperor", true, "The Sea Emperor arises from the depths.");
		line("Reindrake", false, "A Reindrake forms from the depths.");
		line("Fiery Scuttler", false, "A Fiery Scuttler inconspicuously waddles up to you, friends in tow.");
		line("Great White Shark", false, "Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!");
		line("Phantom Fisher", false, "The spirit of a long lost Phantom Fisher has come to haunt you.");
		line("Grim Reaper", false, "This can't be! The manifestation of death himself!");
		line("Water Hydra", false, "The Water Hydra has come to test your strength.");
		line("Abyssal Miner", false, "An Abyssal Miner breaks out of the water!");
		line("Yeti", false, "What is this creature!?");
	}

	/** Lines the wiki does not know, as long as they speak to you. */
	private static final Pattern YOURS = Pattern.compile(
			"^You(?:'ve| have)? (?:angered|hooked|caught|fished up|reeled in|disturbed)\\b[^:]*?\\b(?<item>" + names() + ")\\b.*$", Pattern.CASE_INSENSITIVE);

	private SeaCreatures() {
	}

	private static void line(String name, boolean top, String text) {
		LINES.put(key(text), new Creature(name, top));
	}

	private static String names() {
		return String.join("|", LINES.values().stream().map(creature -> Pattern.quote(creature.name())).distinct().sorted().toList());
	}

	/** Only the letters: neither a dash of another kind nor a missing full stop makes it another line. */
	private static String key(String text) {
		return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim();
	}

	/** @return the rare creature you just fished up, or {@code null} if the line says nothing of the kind */
	public static Catch yours(String text) {
		Creature creature = LINES.get(key(text));
		if (creature != null) {
			return new Catch(creature.name(), text.indexOf(creature.name()), creature.top());
		}
		Matcher matcher = YOURS.matcher(text.strip());
		if (!matcher.matches()) {
			return null;
		}
		String named = matcher.group("item");
		for (Creature known : LINES.values()) {
			if (known.name().equalsIgnoreCase(named)) {
				return new Catch(known.name(), text.indexOf(named), known.top());
			}
		}
		return null;
	}
}
