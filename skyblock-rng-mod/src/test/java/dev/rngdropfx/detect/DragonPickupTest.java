package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class DragonPickupTest {
	private static final String S = "§";

	private static DropEvent found(String line) {
		return DragonPickup.found(StyledText.ofLegacy(line), "Steve");
	}

	/** As it stood in the chat of a real fight, with the colours of the ranks. */
	@Test
	void theLineOfTheLoot() {
		DropEvent event = found(S + "a[VIP] Steve " + S + "ehas obtained " + S + "6Superior Dragon Chestplate" + S + "e!");
		assertNotNull(event);
		assertEquals("Superior Dragon Chestplate", event.itemName());
		assertEquals(0xFFAA00, event.itemColor());
		assertEquals(DropCategory.END, event.category());
		assertEquals(DragonLoot.Kind.CHESTPLATE.tier(), event.tier());
	}

	@Test
	void theColourTellsTheRarityOfThePet() {
		DropEvent legendary = found("Steve has obtained " + S + "7[Lvl 1] " + S + "6Ender Dragon" + S + "e!");
		assertEquals("Ender Dragon", legendary.itemName());
		assertEquals(DragonLoot.Kind.PET_LEGENDARY, DragonLoot.classify(legendary.itemName(), legendary.itemColor()));
		assertEquals("PET DROP!", legendary.headline());
		assertEquals(DropCategory.PETS, legendary.category());
		DropEvent epic = found("Steve has obtained " + S + "7[Lvl 1] " + S + "5Ender Dragon" + S + "e!");
		assertEquals(DragonLoot.Kind.PET_EPIC, DragonLoot.classify(epic.itemName(), epic.itemColor()));
	}

	@ParameterizedTest
	@EnumSource(DragonLoot.Kind.class)
	void everythingTheCrashKnows(DragonLoot.Kind kind) {
		String code = kind.color() == 0xFFAA00 ? "6" : "5";
		DropEvent event = found("[MVP++] [123] Steve ✯ has obtained " + S + code + kind.sampleName() + S + "e!");
		assertNotNull(event, kind.id());
		assertEquals(kind, DragonLoot.classify(event.itemName(), event.itemColor()));
	}

	@Test
	void youAndOtherCaseCount() {
		assertNotNull(found("You have obtained a Dragon Claw!"));
		assertNotNull(found("steve has obtained Dragon Claw!"));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"[VIP] Alex has obtained Superior Dragon Chestplate!",
			"[VIP] Steve2 has obtained Superior Dragon Chestplate!",
			"[VIP] Steve has obtained Superior Dragon Fragment!",
			"[VIP] Steve has obtained Stick!",
			"[MVP+] Steve: Steve has obtained Dragon Claw!",
			"Party > Alex: Steve has obtained Dragon Claw!",
			"RARE DROP! Dragon Claw",
			""})
	void nothingElseCounts(String line) {
		assertNull(found(line), line);
	}

	@Test
	void withoutANameOnlyYouCounts() {
		assertNull(DragonPickup.found(StyledText.ofLegacy("Steve has obtained Dragon Claw!"), ""));
		assertNull(DragonPickup.found(StyledText.ofLegacy("Steve has obtained Dragon Claw!"), null));
		assertNotNull(DragonPickup.found(StyledText.ofLegacy("You have obtained Dragon Claw!"), null));
	}
}
