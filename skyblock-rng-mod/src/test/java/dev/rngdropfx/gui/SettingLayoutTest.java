package dev.rngdropfx.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.gui.SettingLayout.Place;
import dev.rngdropfx.ui.Lines;
import org.junit.jupiter.api.Test;

/** Titles, descriptions and controls of the settings, in windows of every width. */
class SettingLayoutTest {
	/** About what the game's font has: six for a letter, less for a thin one. */
	private static int measure(String text) {
		return text.codePoints().map(point -> "il.,:;!'|".indexOf(point) >= 0 ? 2 : " It()[]".indexOf(point) >= 0 ? 4 : 6).sum();
	}

	private static SettingLayout layout(String title, String text, int width, int control, int high) {
		return SettingLayout.of(SettingLayoutTest::measure, title, List.of(text), text, width, control, room -> high);
	}

	@Test
	void aSwitchStandsBesideItsTexts() {
		SettingLayout at = layout("MovieMode", "The film version of the cutscene, with an intro and credits.", 278, 24, 12);
		assertEquals(Place.BESIDE, at.place());
		assertEquals(List.of("MovieMode"), at.title());
		assertEquals(2, at.text().size());
		// Title, description and the control in the middle of both.
		assertEquals(7, at.titleTop());
		assertEquals(19, at.textTop());
		assertEquals(45, at.height());
		assertEquals((45 - 12) / 2, at.controlTop());
	}

	@Test
	void aTitleAloneIsInTheMiddle() {
		SettingLayout at = layout("Confetti", "", 278, 24, 12);
		assertEquals(Place.BESIDE, at.place());
		assertEquals(28, at.height());
		assertEquals(10, at.titleTop());
		assertEquals(8, at.controlTop());
	}

	@Test
	void aLongDescriptionGoesUnderTitleAndControl() {
		String text = "From this rarity on the film plays. It takes 19 seconds; the skip key ends it earlier. Below it, the drop gets a banner.";
		SettingLayout at = layout("Film from", text, 278, 124, 16);
		assertEquals(Place.BESIDE_TITLE, at.place());
		assertTrue(Lines.whole(text, at.text()));
		assertTrue(at.text().stream().allMatch(line -> measure(line) <= 258));
		assertTrue(at.textTop() >= at.controlTop() + 16, "the description runs into the control");
	}

	@Test
	void aLongTitleTakesTwoLines() {
		SettingLayout at = layout("Slayer • Tarantula Broodfather", "", 278, 124, 16);
		assertEquals(Place.BESIDE, at.place());
		assertEquals(2, at.title().size());
		assertTrue(at.height() >= 2 * 9 + 14);
	}

	@Test
	void aControlWithoutRoomGoesUnderTheTexts() {
		String text = "Plays the film here in the menu, with sound. The rarer the drop, the brighter the cocoon glows.";
		int[] asked = {0};
		SettingLayout at = SettingLayout.of(SettingLayoutTest::measure, "Watch the film", List.of(text), text, 278, 330, room -> {
			asked[0] = room;
			return 36;
		});
		assertEquals(Place.UNDER, at.place());
		assertEquals(258, asked[0], "the control may be as wide as the row");
		assertTrue(Lines.whole(text, at.text()));
		assertTrue(at.controlTop() >= at.textTop() + at.text().size() * 10 - 1);
		assertEquals(at.controlTop() + 36 + 7, at.height());
	}

	@Test
	void theControlStaysWhileItsDescriptionChanges() {
		List<String> texts = List.of("Short.", "Automatic keeps the scenes between 45 and 60 pictures per second: when they get slow it leaves out effects, one after the other.");
		List<SettingLayout> layouts = new ArrayList<>();
		for (String text : texts) {
			layouts.add(SettingLayout.of(SettingLayoutTest::measure, "Film quality", texts, text, 278, 124, room -> 16));
		}
		assertEquals(Place.BESIDE_TITLE, layouts.get(0).place());
		assertEquals(layouts.get(0).controlTop(), layouts.get(1).controlTop());
		assertTrue(layouts.get(0).height() < layouts.get(1).height());
	}

	@Test
	void nothingIsCutOrCoveredInAnyWidth() {
		String word = "The rarer the drop, the brighter the cocoon glows through its silk. ";
		for (int width = 222; width <= 462; width++) {
			for (int control : new int[] {24, 96, 124, 142, 165, 330}) {
				for (int length = 0; length <= 4; length++) {
					String text = word.repeat(length).trim();
					SettingLayout at = layout("Tarantula Broodfather", text, width, control, 16);
					String where = width + " wide, control " + control + ", " + length + " sentences: " + at;
					assertTrue(Lines.whole("Tarantula Broodfather", at.title()), where);
					assertTrue(Lines.whole(text, at.text()), where);
					int textEnd = at.textTop() + at.text().size() * 10 - 1;
					assertTrue(at.titleTop() >= 0 && at.controlTop() >= 0 && at.controlTop() + 16 <= at.height(), where);
					assertTrue(at.text().isEmpty() || textEnd <= at.height(), where);
					assertTrue(at.titleTop() + at.title().size() * 10 - 1 <= at.textTop(), where);
					int beside = at.place() == Place.UNDER ? width - 20 : width - 20 - control - 14;
					assertTrue(at.title().stream().allMatch(line -> measure(line) <= beside), where);
					if (at.place() == Place.BESIDE) {
						assertTrue(at.text().stream().allMatch(line -> measure(line) <= beside), where);
					}
				}
			}
		}
	}

	@Test
	void aLongWordGoesOnInTheNextLine() {
		assertEquals(List.of("Herausforderungs-", "Fanfare"), Lines.wrap(SettingLayoutTest::measure, "Herausforderungs-Fanfare", 110, 2));
		String folder = "C:\\Users\\Player\\AppData\\Roaming\\.minecraft\\rngdropfx-shared\\settings.json";
		for (int width = 110; width < 500; width += 7) {
			List<String> lines = Lines.wrap(SettingLayoutTest::measure, "Folder: " + folder, width, 12);
			int most = width;
			assertTrue(Lines.whole("Folder: " + folder, lines), lines.toString());
			assertTrue(lines.stream().allMatch(line -> measure(line) <= most), lines.toString());
		}
	}

	@Test
	void whatIsLeftOverEndsWithDots() {
		List<String> lines = Lines.wrap(SettingLayoutTest::measure, "one two three four five six", 40, 2);
		assertEquals(2, lines.size());
		assertTrue(lines.get(1).endsWith("…"));
		assertFalse(Lines.whole("one two three four five six", lines));
		// A word longer than its line, without a hyphen.
		lines = Lines.wrap(SettingLayoutTest::measure, "Mikrofonlautstärke", 60, 3);
		assertEquals(1, lines.size());
		assertTrue(lines.get(0).endsWith("…") && measure(lines.get(0)) <= 60, lines.toString());
		assertEquals(List.of(), Lines.wrap(SettingLayoutTest::measure, "  ", 60, 3));
		assertTrue(Lines.whole(" two  words ", Lines.wrap(SettingLayoutTest::measure, " two  words ", 200, 3)));
	}
}
