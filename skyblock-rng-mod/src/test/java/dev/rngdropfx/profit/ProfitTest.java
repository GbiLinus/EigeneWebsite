package dev.rngdropfx.profit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import dev.rngdropfx.items.ItemPrices;
import org.junit.jupiter.api.Test;

class ProfitTest {
	@Test
	void areasFromTheTabList() {
		assertEquals(ProfitArea.CRYSTAL_HOLLOWS, ProfitArea.of("area: crystal hollows"));
		assertEquals(ProfitArea.CRYSTAL_HOLLOWS, ProfitArea.of("Area: Crystal Hollows"));
		assertEquals(ProfitArea.DUNGEONS, ProfitArea.of("dungeon: catacombs"));
		assertEquals(ProfitArea.SPIDERS_DEN, ProfitArea.of("area: spider's den"));
		assertEquals(ProfitArea.HUB, ProfitArea.of("area: hub"));
		assertEquals(ProfitArea.THE_END, ProfitArea.of("area: the end"));
		// The dungeon hub and the private island have no tracker.
		assertNull(ProfitArea.of("area: dungeon hub"));
		assertNull(ProfitArea.of("area: private island"));
		assertNull(ProfitArea.of(""));
		assertNull(ProfitArea.of(null));
		assertEquals(ProfitArea.SLAYER_VOIDGLOOM, ProfitArea.ofSlayer("SLAYER_VOIDGLOOM"));
		assertNull(ProfitArea.ofSlayer("MINING"));
		assertTrue(ProfitArea.CRYSTAL_HOLLOWS.countsRuns());
		assertFalse(ProfitArea.KUUDRA.countsRuns());
		assertEquals(ProfitArea.GARDEN, ProfitArea.parse("garden"));
		assertNull(ProfitArea.parse("NOWHERE"));
	}

	@Test
	void inventoryChangesBothWays() {
		InventoryDiff diff = new InventoryDiff();
		assertTrue(diff.update(Map.of("COAL", 10)).isEmpty(), "the first look only sets the start");
		List<InventoryDiff.Change> changes = diff.update(Map.of("COAL", 74, "GOLD_INGOT", 3));
		assertEquals(2, changes.size());
		assertTrue(changes.contains(new InventoryDiff.Change("COAL", 64)));
		assertTrue(changes.contains(new InventoryDiff.Change("GOLD_INGOT", 3)));
		changes = diff.update(Map.of("COAL", 74));
		assertEquals(List.of(new InventoryDiff.Change("GOLD_INGOT", -3)), changes);
		diff.reset();
		assertTrue(diff.update(Map.of("COAL", 1)).isEmpty(), "after a menu it starts over");
	}

	@Test
	void ledgerCountsWhatYouMadeNotWhatMoved() {
		ProfitSession session = new ProfitSession("CUSTOM", "", 0L);
		SessionLedger ledger = new SessionLedger();
		// 160 coal picked up, then a compactor turns it into one enchanted coal.
		ledger.gain(session, "COAL", "COAL", "Coal", 160, 1000L);
		ledger.loss(session, "COAL", 160, 2000L);
		ledger.gain(session, "ENCHANTED_COAL", "ENCHANTED_COAL", "Enchanted Coal", 1, 2000L);
		assertFalse(session.items.containsKey("COAL"));
		assertEquals(1, session.items.get("ENCHANTED_COAL").count);
		// A sword you had before, dropped and picked up again: nothing.
		ledger.loss(session, "SWORD", 1, 3000L);
		ledger.gain(session, "SWORD", "SWORD", "Sword", 1, 4000L);
		assertFalse(session.items.containsKey("SWORD"));
		// After a minute it would count as new.
		ledger.loss(session, "SWORD", 1, 5000L);
		ledger.gain(session, "SWORD", "SWORD", "Sword", 1, 5000L + SessionLedger.RETURN_WINDOW_MS + 1);
		assertEquals(1, session.items.get("SWORD").count);
	}

	@Test
	void sackTooltip() {
		String tooltip = "Added items:\n  +1,280 Enchanted Coal (Mining Sack)\n  +64 Mithril (Mining Sack)\n"
				+ "Removed items:\n  -32 Coal (Mining Sack)\nThis message can be disabled in the settings.";
		List<SackMessage.Added> added = SackMessage.parseTooltip(tooltip);
		assertEquals(List.of(new SackMessage.Added("Enchanted Coal", 1280), new SackMessage.Added("Mithril", 64)), added);
		assertTrue(SackMessage.isSackLine("[Sacks] +1,344 items. (Last 30s.)"));
		assertFalse(SackMessage.isSackLine("[MVP+] Steve: [Sacks] +1 items"));
		assertTrue(SackMessage.parseTooltip(null).isEmpty());
	}

	private static ItemPrices.Quote price(String id) {
		return switch (id) {
			case "ENCHANTED_COAL" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 300L, 250L, 0L, false);
			case "JUDGEMENT_CORE" -> new ItemPrices.Quote(ItemPrices.Market.AUCTION, 0L, 0L, 80_000_000L, false);
			default -> ItemPrices.Quote.NONE;
		};
	}

	@Test
	void valuesPerMarketAndPerHour() {
		ProfitSession session = new ProfitSession("CUSTOM", "Test", 0L);
		session.add("ENCHANTED_COAL", "ENCHANTED_COAL", "Enchanted Coal", 100, 1L);
		session.add("JUDGEMENT_CORE", "JUDGEMENT_CORE", "Judgement Core", 1, 1L);
		session.add("ROCK", "ROCK", "Rock", 5, 1L);
		session.addCoins(10_000L, 1L);
		session.activeMs = 30L * 60_000L;
		ProfitValues.Valuation sellOrder = ProfitValues.of(session, false, (id, name) -> price(id));
		assertEquals(30_000L, sellOrder.bazaarTotal());
		assertEquals(80_000_000L, sellOrder.binTotal());
		assertEquals(1, sellOrder.unknown());
		assertEquals(80_040_000L, sellOrder.total());
		assertEquals(160_080_000L, sellOrder.perHour(), "half an hour: twice the total per hour");
		assertEquals("JUDGEMENT_CORE", sellOrder.rows().get(0).key(), "the most worth first");
		ProfitValues.Valuation insta = ProfitValues.of(session, true, (id, name) -> price(id));
		assertEquals(25_000L, insta.bazaarTotal());
	}

	@Test
	void finishedSessionsKeepTheirPrices() {
		ProfitSession session = new ProfitSession("CUSTOM", "Test", 0L);
		session.add("ENCHANTED_COAL", "ENCHANTED_COAL", "Enchanted Coal", 10, 1L);
		ProfitValues.freeze(session, false, (id, name) -> price(id));
		session.endedAt = 2L;
		// Prices fell meanwhile: the finished session keeps what it had.
		ProfitValues.Valuation later = ProfitValues.of(session, false,
				(id, name) -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 1L, 1L, 0L, false));
		assertEquals(3000L, later.total());
	}

	@Test
	void sessionsMergeAndCopy() {
		ProfitSession a = new ProfitSession("CRYSTAL_HOLLOWS", "", 0L);
		a.add("X", "X", "X", 3, 10L);
		a.addRun(10L);
		a.activeMs = 1000L;
		ProfitSession b = a.copy();
		b.add("Y", "Y", "Y", 2, 20L);
		a.merge(b);
		assertEquals(6, a.items.get("X").count);
		assertEquals(2, a.items.get("Y").count);
		assertEquals(2, a.runs);
		assertEquals(2000L, a.activeMs);
		assertEquals(3, b.items.get("X").count, "the copy stands on its own");
		assertEquals(0L, new ProfitSession().perHour(1000L), "no rate before a minute");
		assertEquals(2, a.remove("Y", 5));
		assertFalse(a.items.containsKey("Y"));
	}

	@Test
	void brokenFilesAreRepaired() {
		ProfitTrackers.Data data = new ProfitTrackers.Data();
		data.areas = null;
		data.saved = null;
		ProfitTrackers.Data fixed = ProfitTrackers.repair(data);
		assertTrue(fixed.areas.isEmpty());
		assertTrue(fixed.saved.isEmpty());
		ProfitSession session = new ProfitSession();
		session.items.put("BAD", null);
		session.name = null;
		session.repair();
		assertTrue(session.items.isEmpty());
		assertEquals("", session.name);
		assertTrue(ProfitTrackers.defaultName(0L).startsWith("Tracker "));
	}

	@Test
	void durations() {
		assertEquals("0:05", ProfitTable.duration(5_000L));
		assertEquals("12:34", ProfitTable.duration(754_000L));
		assertEquals("1:02:03", ProfitTable.duration(3_723_000L));
	}

	@Test
	void whatIsSavedDoesNotChangeWhileItIsWritten() {
		ProfitTrackers.Data data = new ProfitTrackers.Data();
		ProfitTrackers.AreaRecord record = new ProfitTrackers.AreaRecord();
		record.session = new ProfitSession("MINING", "", 1000L);
		record.session.add("COAL", "COAL", "Coal", 5, 1000L);
		record.history.add(new ProfitSession("MINING", "old", 10L));
		data.areas.put("MINING", record);
		data.custom = new ProfitSession(ProfitTrackers.CUSTOM, "mine", 1000L);
		data.customRunning = true;

		ProfitTrackers.Data copy = ProfitTrackers.snapshot(data);
		record.session.add("COAL", "COAL", "Coal", 7, 2000L);
		record.history.clear();
		data.custom.addCoins(50, 2000L);
		data.areas.clear();

		ProfitTrackers.AreaRecord saved = copy.areas.get("MINING");
		assertEquals(5L, saved.session.items.get("COAL").count);
		assertEquals(1, saved.history.size());
		assertEquals("old", saved.history.get(0).name);
		assertEquals(0L, copy.custom.coins);
		assertTrue(copy.customRunning);
	}
}
