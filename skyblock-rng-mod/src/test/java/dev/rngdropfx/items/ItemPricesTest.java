package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ItemPricesTest {
	@Test
	void coinsAreWrittenTheSkyBlockWay() {
		assertEquals("950", ItemPrices.format(950L, false));
		assertEquals("12.5k", ItemPrices.format(12_500L, false));
		assertEquals("540k", ItemPrices.format(540_000L, false));
		assertEquals("4.6M", ItemPrices.format(4_600_000L, false));
		assertEquals("82.5M", ItemPrices.format(82_500_000L, false));
		assertEquals("82M", ItemPrices.format(82_000_000L, false));
		assertEquals("280M", ItemPrices.format(280_000_000L, false));
		assertEquals("1.25B", ItemPrices.format(1_250_000_000L, false));
		assertEquals("0", ItemPrices.format(0L, false));
		assertEquals("-5", ItemPrices.format(-5L, false));
		assertEquals("-254k", ItemPrices.format(-254_497L, false));
	}

	@Test
	void roundingUpMovesToTheNextUnit() {
		assertEquals("1M", ItemPrices.format(999_999L, false));
		assertEquals("1B", ItemPrices.format(999_999_999L, false));
	}

	@Test
	void germanWritesADecimalComma() {
		assertEquals("82,5M", ItemPrices.format(82_500_000L, true));
		assertEquals("1,25B", ItemPrices.format(1_250_000_000L, true));
	}

	@Test
	void countsInChatNames() {
		assertEquals(1, ItemPrices.count("Judgement Core"));
		assertEquals(2, ItemPrices.count("2x Null Atom"));
		assertEquals(3, ItemPrices.count("Null Atom x3"));
		assertEquals(4, ItemPrices.count("§9Null Atom (4)"));
		assertEquals(1_200, ItemPrices.count("1,200x Enchanted Ender Pearl"));
		assertEquals(1, ItemPrices.count("Enchanted Book (Ender Slayer VII)"));
		assertEquals(1, ItemPrices.count(null));
	}

	@Test
	void enchantedBooksGetBazaarIds() {
		List<String> ids = ItemPrices.candidateIds("Enchanted Book (Ender Slayer VII)");
		assertTrue(ids.contains("ENCHANTMENT_ENDER_SLAYER_7"), ids.toString());
		assertTrue(ids.contains("ENCHANTMENT_ULTIMATE_ENDER_SLAYER_7"), ids.toString());
		assertEquals("ENCHANTMENT_ULTIMATE_LEGION_1", ItemPrices.candidateIds("Enchanted Book (Legion I)").get(1));
		assertTrue(ItemPrices.candidateIds("Ultimate Wise V").contains("ENCHANTMENT_ULTIMATE_WISE_5"));
		assertFalse(ItemPrices.candidateIds("Ultimate Wise V").contains("ENCHANTMENT_ULTIMATE_ULTIMATE_WISE_5"));
		assertTrue(ItemPrices.candidateIds("Power VII").contains("ENCHANTMENT_POWER_7"));
	}

	@Test
	void otherItemsAreGuessedFromTheirName() {
		assertTrue(ItemPrices.candidateIds("Judgement Core").contains("JUDGEMENT_CORE"));
		assertTrue(ItemPrices.candidateIds("Byzantium Dye").contains("DYE_BYZANTIUM"));
		assertTrue(ItemPrices.candidateIds("Phoenix Pet").contains("PET_PHOENIX"));
		assertEquals(List.of("JUDGEMENT_CORE"), ItemPrices.candidateIds("Judgement Core"));
	}

	@Test
	void romanNumerals() {
		assertEquals(7, ItemPrices.roman("VII"));
		assertEquals(10, ItemPrices.roman("X"));
		assertEquals(0, ItemPrices.roman("XL"));
	}

	@Test
	void bazaarTakesTheInstantBuyPrice() throws IOException {
		String json = "{\"success\":true,\"products\":{"
				+ "\"NULL_ATOM\":{\"quick_status\":{\"sellPrice\":5547.1,\"buyPrice\":17769.6}},"
				+ "\"ENCHANTMENT_ULTIMATE_SOUL_EATER_1\":{\"quick_status\":{\"sellPrice\":2.8,\"buyPrice\":0.0}},"
				+ "\"ENCHANTMENT_ENDER_SLAYER_7\":{\"quick_status\":{\"sellPrice\":0.0,\"buyPrice\":0.0}},"
				+ "\"BROKEN\":{}}}";
		Map<String, Double> prices = ItemPrices.readBazaar(new StringReader(json)).prices();
		assertEquals(17769.6, prices.get("NULL_ATOM"), 0.001);
		// Without sell offers, the buy orders give the price.
		assertEquals(2.8, prices.get("ENCHANTMENT_ULTIMATE_SOUL_EATER_1"), 0.001);
		// No orders at all: no price.
		assertFalse(prices.containsKey("ENCHANTMENT_ENDER_SLAYER_7"));
		assertFalse(prices.containsKey("BROKEN"));
		assertThrows(IllegalStateException.class, () -> ItemPrices.readBazaar(new StringReader("{\"success\":false}")));
		// Sold instantly: only what somebody buys.
		assertEquals(Map.of("NULL_ATOM", 5547.1, "ENCHANTMENT_ULTIMATE_SOUL_EATER_1", 2.8), ItemPrices.readBazaar(new StringReader(json)).instaSell());
	}

	@Test
	void theOrdersOfTheBazaarDoNotFillTheMemory() throws IOException {
		// As long as Hypixel's answer: 1,900 products with sixty orders each.
		StringBuilder json = new StringBuilder("{\"success\":true,\"lastUpdated\":1766700000000,\"products\":{");
		for (int i = 0; i < 1_900; i++) {
			json.append(i == 0 ? "" : ",").append("\"ITEM_").append(i).append("\":{\"product_id\":\"ITEM_").append(i).append("\",\"sell_summary\":[");
			for (int order = 0; order < 60; order++) {
				json.append(order == 0 ? "" : ",").append("{\"amount\":").append(order * 71).append(",\"pricePerUnit\":").append(order + 0.5).append(",\"orders\":1}");
			}
			json.append("],\"quick_status\":{\"productId\":\"ITEM_").append(i).append("\",\"sellPrice\":").append(i + 1)
					.append(".5,\"sellMovingWeek\":70,\"buyPrice\":").append(i + 2).append(".5,\"buyMovingWeek\":700}}");
		}
		String answer = json.append("}}").toString();
		com.sun.management.ThreadMXBean memory = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
		long before = memory.getCurrentThreadAllocatedBytes();
		ItemPrices.Bazaar bazaar = ItemPrices.readBazaar(new StringReader(answer));
		long used = memory.getCurrentThreadAllocatedBytes() - before;
		assertEquals(1_900, bazaar.prices().size());
		assertEquals(101.5, bazaar.prices().get("ITEM_99"));
		assertEquals(100.5, bazaar.instaSell().get("ITEM_99"));
		assertArrayEquals(new double[] {100.0, 10.0}, bazaar.perDay().get("ITEM_99"));
		assertTrue(used < answer.length(), "reading " + answer.length() + " characters took " + used + " bytes");
	}

	@Test
	void lowestBinFromSkyCofl() {
		assertEquals(82_500_000L, ItemPrices.parseLowestBin("{\"lowest\":82500000,\"uuid\":\"x\",\"secondLowest\":82500000}"));
		assertEquals(0L, ItemPrices.parseLowestBin("{\"lowest\":0,\"uuid\":null,\"secondLowest\":0}"));
		assertEquals(0L, ItemPrices.parseLowestBin("{\"slug\":\"item_not_found\"}"));
	}

	@Test
	void runesAreFoundByNameAndLevel() {
		assertEquals(new ItemPrices.Rune("Pestilence Rune", 1), ItemPrices.rune("Pestilence Rune I"));
		assertEquals(new ItemPrices.Rune("Snake Rune", 3), ItemPrices.rune("◆ Snake Rune III"));
		assertEquals(new ItemPrices.Rune("Bite Rune", 2), ItemPrices.rune("§9Bite Rune II"));
		assertNull(ItemPrices.rune("Runebook"));
		assertNull(ItemPrices.rune("Pestilence Rune"));
		assertNull(ItemPrices.rune("Ender Slayer VII"));
	}

	@Test
	void runeTagFromSkyCoflSearch() {
		String search = "[{\"name\":\"Pestilence Rune\",\"id\":\"RUNE_ZOMBIE_SLAYER\",\"type\":\"item\"}]";
		assertEquals("RUNE_ZOMBIE_SLAYER", ItemPrices.parseRuneTag(search, "Pestilence Rune"));
		String grand = "[{\"name\":\"◆ Grand Searing Rune\",\"id\":\"RUNE_GRAND_SEARING\"},{\"name\":\"Searing\",\"id\":\"SEARING\"}]";
		assertEquals("RUNE_GRAND_SEARING", ItemPrices.parseRuneTag(grand, "Grand Searing Rune"));
		// Something with the same name that is no rune, and other answers.
		assertNull(ItemPrices.parseRuneTag("[{\"name\":\"Jerry Rune\",\"id\":\"ENCHANTED_BOOK\"}]", "Jerry Rune"));
		assertNull(ItemPrices.parseRuneTag("[]", "Pestilence Rune"));
		assertNull(ItemPrices.parseRuneTag("{\"slug\":\"error\"}", "Pestilence Rune"));
	}

	@Test
	void runeLevelFilterFromSkyCoflOptions() {
		String options = "[{\"name\":\"Clean\",\"options\":[\"yes\"]},{\"name\":\"PestilenceRune\",\"options\":[\"0\",\"3\"]}]";
		assertEquals("PestilenceRune", ItemPrices.parseRuneFilter(options));
		assertNull(ItemPrices.parseRuneFilter("[{\"name\":\"Clean\"}]"));
		assertNull(ItemPrices.parseRuneFilter("{}"));
	}

	@Test
	void whatIsNeverSold() {
		assertTrue(ItemPrices.neverSold("Gemstone Powder"));
		assertTrue(ItemPrices.neverSold("Mithril Powder"));
		assertTrue(ItemPrices.neverSold("HOTM Experience"));
		assertTrue(ItemPrices.neverSold("Ruby Crystal"));
		assertFalse(ItemPrices.neverSold("Blaze Powder Extra"));
		assertFalse(ItemPrices.neverSold("Jaderald"));
		assertFalse(ItemPrices.neverSold(null));
	}

	@Test
	void booksOfLootLines() {
		assertEquals("ENCHANTMENT_FORTUNE_4", ItemPrices.bookId("Enchanted Book (Fortune IV)"));
		assertEquals("ENCHANTMENT_LAPIDARY_1", ItemPrices.bookId("Enchanted Book (Lapidary I)"));
		assertEquals(null, ItemPrices.bookId("Jaderald"));
		assertEquals(null, ItemPrices.bookId("Pestilence Rune I"));
	}
}
