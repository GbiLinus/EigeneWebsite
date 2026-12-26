package dev.rngdropfx.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** Every text the code asks for is in the language files, so no button shows its key. */
class TextKeysTest {
	private static final Path LANG = Path.of("src/main/resources/assets/rngdropfx/lang");
	/** Text keys as they stand in the code; followed by a plus only their beginning does. */
	private static final Pattern KEY = Pattern.compile("\"(rngdropfx\\.[a-z0-9_.]+)\"(\\s*\\+)?");
	/** Files that look like keys, and a key an old version saved. */
	private static final Set<String> OTHERS = Set.of("rngdropfx.json", "rngdropfx.shared", "rngdropfx.checklist.drill.1");

	private static JsonObject texts(String language) throws IOException {
		return JsonParser.parseString(Files.readString(LANG.resolve(language + ".json"))).getAsJsonObject();
	}

	@Test
	void bothLanguagesHaveTheSameTexts() throws IOException {
		assertEquals(new TreeSet<>(texts("en_us").keySet()), new TreeSet<>(texts("de_de").keySet()));
	}

	@Test
	void everyTextOfTheCodeExists() throws IOException {
		Set<String> known = texts("en_us").keySet();
		Set<String> missing = new TreeSet<>();
		List<Path> sources;
		try (Stream<Path> files = Files.walk(Path.of("src/client/java"))) {
			sources = files.filter(file -> file.toString().endsWith(".java")).toList();
		}
		int found = 0;
		for (Path source : sources) {
			Matcher matcher = KEY.matcher(Files.readString(source));
			while (matcher.find()) {
				String key = matcher.group(1);
				found++;
				boolean beginning = matcher.group(2) != null || key.endsWith(".") || key.endsWith("_");
				if (!OTHERS.contains(key) && !(beginning ? known.stream().anyMatch(text -> text.startsWith(key)) : known.contains(key))) {
					missing.add(key + " in " + source.getFileName());
				}
			}
		}
		assertTrue(found > 500, "only " + found + " texts found");
		assertTrue(missing.isEmpty(), "no text for " + missing);
	}

	@Test
	void theTestButtonsOfTheTikiTowerHaveNames() throws IOException {
		for (String language : List.of("en_us", "de_de")) {
			for (int level = 1; level <= 4; level++) {
				assertTrue(texts(language).has("rngdropfx.menu.tiki_" + level), language + " " + level);
			}
		}
	}
}
