package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SeaCreaturesTest {
	/** The lines of the wiki. */
	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '"', value = {
			"A massive Titanoboa surfaces. Its body stretches as far as the eye can see.|Titanoboa|true",
			"The water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! You shall pay the price.|Wiki Tiki|true",
			"You have angered a legendary creature... Lord Jawbus has arrived.|Lord Jawbus|true",
			"You hear a massive rumble as Thunder emerges.|Thunder|true",
			"The sky darkens and the air thickens. The end times are upon us: Ragnarok is here.|Ragnarok|true",
			"WOAH! A Plhlegblast appeared.|Plhlegblast|true",
			"The Loch Emperor arises from the depths.|The Loch Emperor|true",
			"A Reindrake forms from the depths.|Reindrake|false",
			"A Fiery Scuttler inconspicuously waddles up to you, friends in tow.|Fiery Scuttler|false",
			"Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!|Great White Shark|false",
			"This can't be! The manifestation of death himself!|Grim Reaper|false",
			"What is this creature!?|Yeti|false",
			"You hooked a Water Hydra!|Water Hydra|false"})
	void yourOwnCatch(String line, String name, boolean top) {
		SeaCreatures.Catch creature = SeaCreatures.yours(line);
		assertNotNull(creature, line);
		assertEquals(name, creature.name());
		assertEquals(top, creature.top());
		DropEvent event = DropDetector.detectUnfiltered(StyledText.ofLegacy(line));
		assertNotNull(event, line);
		assertEquals(name, event.itemName());
		assertEquals(DropCategory.FISHING, event.category());
	}

	/** What the lobby hears of others, and what players write. */
	@ParameterizedTest
	@ValueSource(strings = {
			"WOAH! [MVP+] Alex summoned a Reindrake from the depths!",
			"WOAH! Steve summoned TWO Reindrakes from the depths!",
			"DEFEATED! A Reindrake was slain and dropped all its loot!",
			"[MVP+] Alex: A Reindrake forms from the depths.",
			"Party > [VIP] Bob: You have angered a legendary creature... Lord Jawbus has arrived.",
			"Alex hooked a Lord Jawbus!",
			"A Thunder has spawned nearby!",
			"[VIP] Bob caught a Great White Shark!",
			"Co-op > Alex: You hear a massive rumble as Thunder emerges.",
			"Thunder Sword has arrived in your stash",
			""})
	void whatOthersCatchIsNotYours(String line) {
		assertNull(SeaCreatures.yours(line), line);
		assertNull(DropDetector.detectUnfiltered(StyledText.ofLegacy(line)), line);
	}
}
