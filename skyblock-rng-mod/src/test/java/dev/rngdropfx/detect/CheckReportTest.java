package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class CheckReportTest {
	@Test
	void namesOfPlayersAreTakenOut() {
		assertEquals("Party: (player), (player)", CheckReport.hideNames("Party: Steve, Alex_99", List.of("Steve", "Alex_99")));
		// Only whole words: a player called "Drag" must not eat the dragon.
		assertEquals("Dragon Claw by (player)", CheckReport.hideNames("Dragon Claw by Drag", List.of("Drag")));
		// Hypixel fills its tab list with players that have no real name.
		assertEquals("!A-a Area: The End", CheckReport.hideNames("!A-a Area: The End", List.of("!A-a", "")));
		assertEquals("Nothing", CheckReport.hideNames("Nothing", List.of()));
	}

	@Test
	void rowsOfPlayersAreTakenOutEvenIfTheyAreElsewhere() {
		assertEquals("[215] [MVP+] (player) ♲", CheckReport.hideNames("[215] [MVP+] Somebody ♲", List.of()));
		assertEquals("[88] (player)", CheckReport.hideNames("[88] Somebody", List.of()));
		assertEquals("[M] (player) 12,000", CheckReport.hideNames("[M] Somebody 12,000", List.of()));
	}

	@Test
	void namesAreFoundBehindColourCodes() {
		assertEquals("&d(player) &5placed a Summoning Eye!", CheckReport.hideNames("&dSteve &5placed a Summoning Eye!", List.of("Steve")));
		assertEquals("&6Dragon Claw", CheckReport.hideNames("&6Dragon Claw", List.of("Drag")));
	}

	@Test
	void playersWithARankAreTakenOutEvenIfTheyAreGone() {
		assertEquals("[MVP++] (player) found a Dye!", CheckReport.hideNames("[MVP++] Somebody found a Dye!", List.of()));
		assertEquals("&b[MVP&c+&b] (player) &efound a Dye!", CheckReport.hideNames("&b[MVP&c+&b] Somebody &efound a Dye!", List.of()));
		assertEquals("&7From: &a[VIP] (player)", CheckReport.hideNames("&7From: &a[VIP] Somebody", List.of()));
		assertEquals("| &7To: &b(player)", CheckReport.hideNames("| &7To: &bSomebody", List.of()));
		// Not every "From:" is followed by a player.
		assertEquals("From: Crystal Hollows", CheckReport.hideNames("From: Crystal Hollows", List.of()));
	}

	@Test
	void onlyDataTheModReadsShowsItsValue() {
		CompoundTag gem = new CompoundTag();
		gem.putString("quality", "PERFECT");
		gem.putString("uuid", "0f0c1a52-6e4b-4c5e-9d6e-0123456789ab");
		CompoundTag gems = new CompoundTag();
		gems.put("COMBAT_0", gem);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "HYPERION");
		tag.putString("uuid", "0f0c1a52-6e4b-4c5e-9d6e-0123456789ab");
		tag.putString("petInfo", "{\"uniqueId\":\"0f0c1a526e4b4c5e9d6e0123456789ab\"}");
		tag.putString("recipient_name", "Somebody");
		tag.put("gems", gems);
		String text = CheckReport.hideNames(String.join("\n", CheckReport.data(tag)), List.of());
		assertTrue(text.contains("HYPERION") && text.contains("PERFECT"), text);
		assertTrue(text.endsWith("More data, values left out: petInfo, recipient_name, uuid"), text);
		assertFalse(text.contains("0123456789ab") || text.contains("Somebody"), text);
	}

	@Test
	void everyPartHasItsPlace() {
		Map<String, List<String>> parts = new LinkedHashMap<>();
		parts.put("Place", List.of("Area: The End  ", "Purse: 5"));
		parts.put("Item in the hand", List.of());
		assertEquals("== Place ==\nArea: The End\nPurse: 5\n\n== Item in the hand ==\n(nothing)\n\n", CheckReport.layout(parts));
	}
}
