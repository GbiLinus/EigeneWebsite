package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** The lists the Forge page takes its prices from. */
class AuctionListTest {
	@Test
	void readsTheListOfLowestOffers() {
		Map<String, Long> list = AuctionList.parseList("{\"TITANIUM_RELIC\":41999999,\"MOLE;4\":3490000.4,\"DIRT\":0}");
		assertEquals(Map.of("TITANIUM_RELIC", 41_999_999L, "MOLE;4", 3_490_000L), list);
		assertThrows(RuntimeException.class, () -> AuctionList.parseList("{}"));
	}

	@Test
	void namesPetsLikeTheList() {
		assertEquals("MOLE;4", AuctionList.listKey("PET_MOLE:LEGENDARY"));
		assertEquals("PENGUIN;3", AuctionList.listKey("PET_PENGUIN:EPIC"));
		assertEquals("PET_SKIN_TIGER", AuctionList.listKey("PET_SKIN_TIGER"));
		assertEquals("DIVAN_DRILL", AuctionList.listKey("DIVAN_DRILL"));
	}

	@Test
	void readsTheSales() {
		AuctionList.Sales sales = AuctionList.parseSales("{\"min\":35000000,\"median\":46000000,\"volume\":45.5}", 7L);
		assertEquals(new AuctionList.Sales(46_000_000.0, 45.5, 7L, false), sales);
		assertEquals(0.0, AuctionList.parseSales("{\"median\":null}", 7L).perDay());
	}

	@Test
	void readsHowMuchTheBazaarMoves() throws java.io.IOException {
		Map<String, double[]> amounts = ItemPrices.readBazaar(new java.io.StringReader("{\"success\":true,\"products\":{\"A\":{\"quick_status\":"
				+ "{\"buyMovingWeek\":700,\"sellMovingWeek\":70}},\"B\":{\"quick_status\":{}}}}")).perDay();
		assertEquals(1, amounts.size());
		assertArrayEquals(new double[] {100.0, 10.0}, amounts.get("A"));
	}

	@Test
	void readsTheMayorsPerks() {
		assertEquals(Set.of("mining fiesta", "molten forge"), Mayor.parse("{\"mayor\":{\"name\":\"X\",\"perks\":[{\"name\":\"Mining Fiesta\"}],"
				+ "\"minister\":{\"name\":\"Cole\",\"perk\":{\"name\":\"Molten Forge\"}}}}"));
		assertEquals(Set.of(), Mayor.parse("{\"success\":true}"));
	}
}
