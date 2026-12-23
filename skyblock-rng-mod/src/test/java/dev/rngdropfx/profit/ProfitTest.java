package dev.rngdropfx.profit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import dev.rngdropfx.items.ItemPrices;
import net.minecraft.nbt.CompoundTag;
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
			case "JUNGLE_KEY" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 250_000L, 240_000L, 0L, false);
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

	@Test
	void whatARunUsesUpIsACost() {
		ProfitSession session = new ProfitSession("CRYSTAL_HOLLOWS", "", 0L);
		SessionLedger ledger = new SessionLedger();
		// A key that was bought before the run opens the temple.
		assertEquals(1, ledger.loss(session, "JUNGLE_KEY", "Jungle Key", 1, true, 1000L));
		assertEquals(1, session.costs.get("JUNGLE_KEY").count);
		assertFalse(session.isEmpty());
		session.add("ENCHANTED_COAL", "ENCHANTED_COAL", "Enchanted Coal", 1000, 1000L);
		ProfitValues.Valuation value = ProfitValues.of(session, true, (id, name) -> price(id));
		assertEquals(250_000L, value.costs(), "at what it costs to buy, also when selling instantly");
		assertEquals(0L, value.total());
		assertEquals(-50_000L, ProfitValues.of(session, false, (id, name) -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR,
				id.equals("JUNGLE_KEY") ? 250_000L : 200L, 0L, 0L, false)).total(), "a run can lose coins");
		// Dropped by mistake and picked up again: no cost.
		assertEquals(1, ledger.gain(session, "JUNGLE_KEY", "JUNGLE_KEY", "Jungle Key", 1, 2000L));
		assertTrue(session.costs.isEmpty());
		assertFalse(session.items.containsKey("JUNGLE_KEY"));
		// A key found on the way and used: neither a gain nor a cost.
		ledger.gain(session, "JUNGLE_KEY", "JUNGLE_KEY", "Jungle Key", 1, 3000L);
		assertEquals(0, ledger.loss(session, "JUNGLE_KEY", "Jungle Key", 1, true, 4000L));
		assertFalse(session.items.containsKey("JUNGLE_KEY"));
		assertTrue(session.costs.isEmpty());
		assertTrue(RunCosts.isCost("GOBLIN_EGG_BLUE"));
		assertFalse(RunCosts.isCost("DIVAN_DRILL"));
	}

	@Test
	void costsOfARunStartOverWithTheNext() {
		RunCosts costs = new RunCosts();
		costs.spend("JUNGLE_KEY", "Jungle Key", 2);
		costs.spend("FTX_3070", "FTX 3070", 1);
		costs.refund("FTX_3070", 1);
		costs.refund("JUNGLE_KEY", 1);
		Map<String, ProfitSession.Item> run = costs.takeRun();
		assertEquals(1, run.size());
		assertEquals(1, run.get("JUNGLE_KEY").count);
		assertTrue(costs.takeRun().isEmpty());
	}

	@Test
	void costsAreMergedCopiedFrozenAndRepaired() {
		ProfitSession a = new ProfitSession("CRYSTAL_HOLLOWS", "", 0L);
		a.spend("JUNGLE_KEY", "JUNGLE_KEY", "Jungle Key", 1, 1L);
		ProfitSession b = a.copy();
		b.merge(a);
		assertEquals(2, b.costs.get("JUNGLE_KEY").count);
		assertEquals(1, a.costs.get("JUNGLE_KEY").count);
		ProfitValues.freeze(a, false, (id, name) -> price(id));
		a.endedAt = 5L;
		assertEquals(-250_000L, ProfitValues.of(a, false, (id, name) -> ItemPrices.Quote.NONE).total());
		// Files from before 5.5 have no costs.
		a.costs = null;
		a.repair();
		assertTrue(a.costs.isEmpty());
	}

	@Test
	void theClockOfARunIncludesTheWay() {
		ProfitSession session = new ProfitSession("CRYSTAL_HOLLOWS", "", 0L);
		long now = 1_000_000L;
		assertTrue(ProfitTrackers.clockRuns(ProfitArea.CRYSTAL_HOLLOWS, session, now - 1000L, now), "on the way to the first crystal");
		assertFalse(ProfitTrackers.clockRuns(ProfitArea.CRYSTAL_HOLLOWS, session, now - ProfitTrackers.IDLE_MS, now), "standing around");
		assertFalse(ProfitTrackers.clockRuns(ProfitArea.DWARVEN_MINES, session, now - 1000L, now), "elsewhere from the first item on");
		session.add("X", "X", "X", 1, now - 1000L);
		assertTrue(ProfitTrackers.clockRuns(ProfitArea.DWARVEN_MINES, session, 0L, now));
	}

	@Test
	void powderIsNoItemWithoutAPrice() {
		ProfitSession session = new ProfitSession("CRYSTAL_HOLLOWS", "", 0L);
		session.add("gemstonepowder", "", "Gemstone Powder", 4325, 1L);
		session.add("ROCK", "ROCK", "Rock", 5, 1L);
		assertEquals(1, ProfitValues.of(session, false, (id, name) -> price(id)).unknown());
	}

	@Test
	void booksAndPetsGetTheIdTheyAreSoldBy() {
		CompoundTag book = new CompoundTag();
		book.putString("id", "ENCHANTED_BOOK");
		CompoundTag enchants = new CompoundTag();
		enchants.putInt("fortune", 4);
		book.put("enchantments", enchants);
		assertEquals("ENCHANTMENT_FORTUNE_4", ProfitTrackers.marketId(book));
		enchants.putInt("lapidary", 1);
		assertEquals("ENCHANTED_BOOK", ProfitTrackers.marketId(book), "two enchantments: no product");
		CompoundTag pet = new CompoundTag();
		pet.putString("id", "PET");
		pet.putString("petInfo", "{\"type\":\"ENDER_DRAGON\",\"active\":false,\"exp\":0.0,\"tier\":\"LEGENDARY\"}");
		assertEquals("PET_ENDER_DRAGON:LEGENDARY", ProfitTrackers.marketId(pet));
		CompoundTag coal = new CompoundTag();
		coal.putString("id", "ENCHANTED_COAL");
		assertEquals("ENCHANTED_COAL", ProfitTrackers.marketId(coal));
	}
}
