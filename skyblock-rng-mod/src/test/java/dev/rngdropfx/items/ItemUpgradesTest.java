package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class ItemUpgradesTest {
	private static ItemUpgrades read(String json) {
		return ItemUpgrades.fromApi(JsonParser.parseString(json).getAsJsonObject());
	}

	@Test
	void readsSlotsAndStars() {
		ItemUpgrades hyperion = read("""
				{"dungeon_item":true,"gemstone_slots":[{"slot_type":"SAPPHIRE","costs":[{"type":"COINS","coins":250000},
				{"type":"ITEM","item_id":"FLAWLESS_SAPPHIRE_GEM","amount":4}]},{"slot_type":"COMBAT"}],
				"upgrade_costs":[[{"type":"ESSENCE","essence_type":"WITHER","amount":150}],[{"type":"ESSENCE","essence_type":"WITHER","amount":300}]]}""");
		assertTrue(hyperion.dungeon());
		assertNull(hyperion.convert());
		assertEquals(2, hyperion.gems().size());
		assertEquals(List.of(new ItemUpgrades.Cost("COINS", 250_000), new ItemUpgrades.Cost("FLAWLESS_SAPPHIRE_GEM", 4)), hyperion.gems().get(0).unlock());
		assertTrue(hyperion.gems().get(1).unlock().isEmpty());
		assertEquals(List.of(new ItemUpgrades.Cost("ESSENCE_WITHER", 300)), hyperion.stars().get(1));
		assertSame(ItemUpgrades.NONE, read("{\"id\":\"DIRT\"}"));
	}

	@Test
	void theCacheKeepsEverything() {
		for (String json : List.of(
				"{\"dungeon_item\":true,\"gemstone_slots\":[{\"slot_type\":\"SAPPHIRE\",\"costs\":[{\"type\":\"COINS\",\"coins\":5}]},{\"slot_type\":\"JADE\"}]}",
				"{\"dungeon_item_conversion_cost\":{\"essence_type\":\"DRAGON\",\"amount\":300},\"upgrade_costs\":[[{\"essence_type\":\"DRAGON\",\"amount\":100},"
						+ "{\"item_id\":\"HEAVY_PEARL\",\"amount\":3}]]}",
				"{\"can_have_power_scroll\":true}")) {
			ItemUpgrades upgrades = read(json);
			assertEquals(upgrades, ItemUpgrades.unpack(upgrades.pack()));
		}
		assertSame(ItemUpgrades.NONE, ItemUpgrades.unpack(""));
		assertFalse(ItemUpgrades.unpack("s=X*oops").dungeon());
	}
}
