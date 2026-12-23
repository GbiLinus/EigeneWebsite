package dev.rngdropfx.profit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.rngdropfx.items.ItemPrices;
import org.junit.jupiter.api.Test;

/** What you earn belongs to what you do, once, and a Nucleus run is only its bundle, its costs and its time. */
class ProfitBookTest {
	private static final long START = 1_800_000_000_000L;
	private static final TrackerId DIAMOND = TrackerId.of(Gather.DIAMOND);
	private static final TrackerId VOIDGLOOM = new TrackerId(Activity.SLAYER, "SLAYER_VOIDGLOOM");

	private final ProfitData data = new ProfitData();
	private final List<ProfitSession> journal = new ArrayList<>();
	private final ProfitBook book = new ProfitBook(data, ProfitBookTest::price, journal::add);
	private long now = START;
	private int blocks;

	private static ItemPrices.Quote price(String id, String name) {
		return switch (id) {
			case "DIAMOND" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 8.4, 7.5, 0L, false);
			case "ENCHANTED_DIAMOND" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 1300.0, 1200.0, 0L, false);
			case "JUNGLE_KEY" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 250_000.0, 240_000.0, 0L, false);
			case "FLAWLESS_JADE_GEM" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 2_000_000.0, 1_900_000.0, 0L, false);
			case "ENCHANTMENT_FORTUNE_4" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 5_000_000.0, 4_900_000.0, 0L, false);
			case "SUMMONING_EYE" -> new ItemPrices.Quote(ItemPrices.Market.BAZAAR, 1_000_000.0, 900_000.0, 0L, false);
			default -> ItemPrices.Quote.NONE;
		};
	}

	private static final ProfitBook.KeyFinder KEYS = new ProfitBook.KeyFinder() {
		@Override
		public String key(RewardChest.Loot loot) {
			return id(loot);
		}

		@Override
		public String id(RewardChest.Loot loot) {
			return loot.id().isEmpty() ? loot.name().toUpperCase(java.util.Locale.ROOT).replace(' ', '_') : loot.id();
		}
	};

	private void mine(String block, int count) {
		for (int i = 0; i < count; i++) {
			now += 500L;
			book.dig(block, blocks++, now);
		}
	}

	private void seconds(int count, boolean moving) {
		for (int i = 0; i < count; i++) {
			now += 1000L;
			book.second(moving, 1000L, now);
		}
	}

	private long count(TrackerId tracker, String item) {
		ProfitSession.Item found = book.total(tracker).items.get(item);
		return found == null ? 0L : found.count;
	}

	@Test
	void theTrackerShowsUpWhenYouStartMiningAndLeavesAfterwards() {
		book.at(ProfitArea.DEEP_CAVERNS, null, now);
		assertNull(book.shown(30_000L, now), "being there is no action");
		mine("diamond_ore", 3);
		assertEquals(DIAMOND, book.shown(30_000L, now));
		assertNull(book.shown(30_000L, now + 31_000L));
	}

	@Test
	void everyIncomeHasOneOwner() {
		book.at(ProfitArea.DEEP_CAVERNS, null, now);
		mine("diamond_ore", 6);
		book.gain("DIAMOND", "DIAMOND", "Diamond", 100, false, now);
		// Something else that drops while you mine diamonds belongs to it; coal mined shortly before does not.
		book.gain("SUMMONING_EYE", "SUMMONING_EYE", "Summoning Eye", 1, false, now);
		book.coins(500L, now);
		assertEquals(100, count(DIAMOND, "DIAMOND"));
		assertEquals(1, count(DIAMOND, "SUMMONING_EYE"));
		assertEquals(500L, book.total(DIAMOND).coins);
		assertEquals(1, book.totals().size(), "nothing is counted twice");
		// The sacks report late, when you already stand somewhere else.
		book.at(ProfitArea.HUB, null, now);
		now += 20_000L;
		book.gain("DIAMOND", "DIAMOND", "Diamond", 64, true, now);
		assertEquals(164, count(DIAMOND, "DIAMOND"));
		assertEquals(1, book.data.open.size(), "and it belongs to the session it was mined in");
	}

	@Test
	void whatComesInWithoutAnActionBelongsToThePlace() {
		TrackerId hub = new TrackerId(Activity.OTHER, "HUB");
		book.at(ProfitArea.HUB, null, now);
		book.gain("SUMMONING_EYE", "SUMMONING_EYE", "Summoning Eye", 1, false, now);
		assertEquals(1, count(hub, "SUMMONING_EYE"));
		// On your own island it comes out of chests and minions.
		book.at(ProfitArea.PRIVATE_ISLAND, null, now);
		book.gain("SUMMONING_EYE", "SUMMONING_EYE", "Summoning Eye", 1, false, now);
		book.gain("DIAMOND", "DIAMOND", "Diamond", 64, false, now);
		assertEquals(1, book.totals().size());
		assertEquals(1, count(hub, "SUMMONING_EYE"));
	}

	@Test
	void switchedOffTrackersCountNothing() {
		book.setOff(Set.of("MINING/DIAMOND"));
		book.at(ProfitArea.DEEP_CAVERNS, null, now);
		mine("diamond_ore", 6);
		book.gain("DIAMOND", "DIAMOND", "Diamond", 100, false, now);
		assertNull(book.shown(30_000L, now));
		assertTrue(book.totals().isEmpty());
	}

	@Test
	void aNucleusRunIsOnlyItsBundleItsCostsAndItsTime() {
		book.at(ProfitArea.CRYSTAL_HOLLOWS, null, now);
		seconds(60, true);
		// Mining on the way: its own tracker, and the run's clock stands still.
		mine("diamond_ore", 40);
		book.gain("DIAMOND", "DIAMOND", "Diamond", 200, false, now);
		seconds(5, true);
		assertEquals(60_000L, data.run.activeMs);
		// A key from the chest opens the temple.
		book.loss("JUNGLE_KEY", "Jungle Key", 1, now);
		now += 20_000L;
		for (int i = 0; i < 5; i++) {
			seconds(30, true);
			book.crystal(now);
		}
		assertEquals(5, data.crystals);
		assertEquals(TrackerId.NUCLEUS, book.shown(30_000L, now), "on the way to the crystals it shows the run");
		ProfitSession run = book.nucleusRun(List.of(new RewardChest.Loot("", "Flawless Jade Gem", 2), new RewardChest.Loot("", "Gemstone Powder", 4000)), 0,
				KEYS, name -> !name.contains("Powder"), now);
		assertEquals(1, run.runs);
		assertEquals(210_000L, run.activeMs);
		assertEquals(Set.of("FLAWLESS_JADE_GEM", "GEMSTONE_POWDER"), run.items.keySet(), "no diamonds in the run");
		assertEquals(1, run.costs.get("JUNGLE_KEY").count);
		assertEquals(3_750_000L, ProfitValues.of(run, false, ProfitBookTest::price).total());
		// The gems of the bundle arrive in the inventory: they are counted already.
		book.gain("FLAWLESS_JADE_GEM", "FLAWLESS_JADE_GEM", "Flawless Jade Gem", 2, false, now + 2_000L);
		assertEquals(2, count(TrackerId.NUCLEUS, "FLAWLESS_JADE_GEM"));
		assertEquals(0, count(DIAMOND, "FLAWLESS_JADE_GEM"));
		assertEquals(200, count(DIAMOND, "DIAMOND"));
		now += 20_000L;
		assertEquals(TrackerId.NUCLEUS, book.shown(30_000L, now), "the result stays for a moment");
		mine("diamond_ore", 4);
		assertEquals(DIAMOND, book.shown(30_000L, now), "until you do something else");
		now += 20_000L;
		// The next run starts from nothing.
		assertNull(data.run);
		seconds(1, true);
		assertTrue(data.run.costs.isEmpty());
		assertEquals(0, data.crystals);
	}

	@Test
	void theBookOfABundleCountsWhenItIsPickedUp() {
		book.at(ProfitArea.CRYSTAL_HOLLOWS, null, now);
		seconds(10, true);
		ProfitSession run = book.nucleusRun(List.of(new RewardChest.Loot("", "Flawless Jade Gem", 1)), 1, KEYS, name -> true, now);
		seconds(3, true);
		assertTrue(journal.isEmpty(), "it waits for the book");
		book.gain("ENCHANTMENT_FORTUNE_4", "ENCHANTMENT_FORTUNE_4", "Fortune IV", 1, false, now);
		assertEquals(1, run.items.get("ENCHANTMENT_FORTUNE_4").count);
		seconds(1, true);
		assertEquals(List.of(run), journal);
		assertEquals(7_000_000L, ProfitValues.of(run, false).total());
	}

	@Test
	void runsWithShortBreaksAreShownTogether() {
		book.at(ProfitArea.CRYSTAL_HOLLOWS, null, now);
		for (int i = 0; i < 3; i++) {
			seconds(300, true);
			book.nucleusRun(List.of(new RewardChest.Loot("", "Flawless Jade Gem", 1)), 0, KEYS, name -> true, now);
		}
		ProfitSession together = book.runsInARow(now);
		assertEquals(3, together.runs);
		assertEquals(900_000L, together.activeMs);
		assertEquals(3, book.total(TrackerId.NUCLEUS).runs);
		now += ProfitBook.RUN_GAP_MS + 1000L;
		assertEquals(0, book.runsInARow(now).runs);
		seconds(1, true);
		assertEquals(3, data.trackers.get("NUCLEUS").history.size(), "every run is an entry of its own");
	}

	@Test
	void aBossCostsWhatItsQuestCosts() {
		PurseWatch purse = new PurseWatch(5_000_000L);
		PurseWatch motes = new PurseWatch(200_000L);
		book.at(ProfitArea.THE_END, ProfitArea.SLAYER_VOIDGLOOM, now);
		purse.look(1_000_000L, false, now);
		book.questBegun(now);
		purse.look(952_500L, false, now);
		book.questShown(4, purse, motes, now);
		book.questShown(4, purse, motes, now);
		for (int i = 0; i < 10; i++) {
			now += 1000L;
			book.fight(1, now);
		}
		assertEquals(VOIDGLOOM, book.shown(30_000L, now));
		book.gain("SUMMONING_EYE", "SUMMONING_EYE", "Summoning Eye", 1, false, now);
		book.questDone(true, now);
		book.questDone(false, now + 2000L);
		ProfitSession total = book.total(VOIDGLOOM);
		assertEquals(1, total.runs, "slain and complete are one boss");
		assertEquals(47_500L, total.spent, "with the perk it was cheaper, the purse shows it");
		assertEquals(50_000L, SlayerCosts.of(ProfitArea.SLAYER_VOIDGLOOM, 4));
		assertEquals(0L, SlayerCosts.of(ProfitArea.SLAYER_VOIDGLOOM, 5));
		assertEquals(952_500L, ProfitValues.of(total, false, ProfitBookTest::price).total());
	}

	@Test
	void aRewardChestCountsOnceWithItsPrice() {
		book.at(ProfitArea.DUNGEONS, null, now);
		RewardChest chest = RewardChest.of("Bedrock Chest", List.of(new RewardChest.Loot("SUMMONING_EYE", "Summoning Eye", 1)),
				List.of("Purchase this chest", "", "Cost", "400,000 Coins", "", "Click to open!"));
		book.chest(chest, KEYS, now);
		book.gain("SUMMONING_EYE", "SUMMONING_EYE", "Summoning Eye", 1, false, now + 1500L);
		ProfitSession total = book.total(TrackerId.DUNGEON);
		assertEquals(1, total.items.get("SUMMONING_EYE").count);
		assertEquals(1, total.runs);
		assertEquals(600_000L, ProfitValues.of(total, false, ProfitBookTest::price).total());
	}

	@Test
	void motesAreNoCoins() {
		book.at(ProfitArea.RIFT, null, now);
		seconds(5, true);
		assertEquals(TrackerId.RIFT, book.shown(30_000L, now));
		book.motes(1200L, now);
		book.gain("WILTED_BERBERIS", "WILTED_BERBERIS", "Wilted Berberis", 10, false, now);
		TrackerId berberis = TrackerId.of(Gather.BERBERIS);
		assertEquals(10, count(berberis, "WILTED_BERBERIS"), "what comes in says what you do");
		mine("dead_bush", 5);
		assertEquals(berberis, book.shown(30_000L, now));
		// Timite: no block tells it, the finds do.
		now += 130_000L;
		for (int i = 0; i < 3; i++) {
			now += 2_000L;
			book.gain("TIMITE", "TIMITE", "Timite", 2, false, now);
		}
		TrackerId timite = TrackerId.of(Gather.TIMITE);
		assertEquals(timite, book.shown(30_000L, now));
		ProfitValues.Valuation value = ProfitValues.of(book.total(timite), false, ProfitBookTest::price);
		assertEquals(0L, value.total(), "no coins");
		assertEquals(600L, value.motes(), "the Motes Grubber pays 100 each");
		assertEquals(1200L, book.total(TrackerId.RIFT).motes);
	}

	@Test
	void sessionsAreBookedWithThePricesOfTheirEnd() {
		book.at(ProfitArea.DEEP_CAVERNS, null, now);
		mine("diamond_ore", 201);
		book.gain("DIAMOND", "DIAMOND", "Diamond", 1000, false, now);
		seconds(300, false);
		assertTrue(journal.isEmpty(), "it still runs");
		seconds(301, false);
		assertEquals(1, journal.size());
		assertTrue(data.open.isEmpty());
		ProfitSession booked = journal.get(0);
		assertEquals(100_000L, booked.activeMs, "the ten minutes of waiting do not count");
		assertEquals(8_400L, ProfitValues.of(booked, false, (id, name) -> ItemPrices.Quote.NONE).total(), "with the decimals of the price");
		ProfitStats.Result stats = ProfitStats.of(data, List.of(), ProfitStats.Period.ALL, LocalDate.parse(ProfitData.day(now)));
		assertEquals(8_400L, stats.total());
		assertEquals("DEEP_CAVERNS", stats.byPlace().get(0).key());
		assertEquals("MINING/DIAMOND", stats.byTracker().get(0).key());
		assertEquals(8_400L, stats.items().get(0).value());
		assertEquals(8_400L, stats.bars().get(11).total());
		assertEquals(302_400L, stats.perHour());
		// Wrong after all: it goes everywhere.
		assertTrue(data.unbook(booked));
		assertTrue(book.totals().isEmpty());
		assertEquals(0L, ProfitStats.of(data, List.of(), ProfitStats.Period.ALL, LocalDate.parse(ProfitData.day(now))).total());
	}

	@Test
	void compactedItemsCountOnlyAsWhatTheyBecome() {
		book.at(ProfitArea.DEEP_CAVERNS, null, now);
		mine("diamond_ore", 6);
		book.gain("DIAMOND", "DIAMOND", "Diamond", 160, false, now);
		book.loss("DIAMOND", "Diamond", 160, now);
		book.gain("ENCHANTED_DIAMOND", "ENCHANTED_DIAMOND", "Enchanted Diamond", 1, false, now);
		assertEquals(0, count(DIAMOND, "DIAMOND"));
		assertEquals(1, count(DIAMOND, "ENCHANTED_DIAMOND"));
		// What you put into the sacks by hand was counted when you found it.
		book.movedInMenu("ENCHANTED_DIAMOND", 1, now);
		book.gain("ENCHANTED_DIAMOND", "ENCHANTED_DIAMOND", "Enchanted Diamond", 3, true, now + 20_000L);
		assertEquals(3, count(DIAMOND, "ENCHANTED_DIAMOND"));
	}

	@Test
	void yourOwnTrackerIsOnlyAnExtraView() {
		data.custom = new ProfitSession("CUSTOM", "mine", now);
		data.customRunning = true;
		book.at(ProfitArea.DEEP_CAVERNS, null, now);
		mine("diamond_ore", 6);
		book.gain("DIAMOND", "DIAMOND", "Diamond", 10, false, now);
		assertEquals(10, data.custom.items.get("DIAMOND").count);
		assertEquals(10, count(DIAMOND, "DIAMOND"));
		assertEquals(1, book.unbooked().size());
	}

	@Test
	void thePurseCountsOnlyWhatPlayingBrings() {
		PurseWatch purse = new PurseWatch(5_000_000L);
		assertEquals(0L, purse.look(1000L, false, 0L), "the first look only sets the start");
		assertEquals(200L, purse.look(1200L, false, 1L));
		assertEquals(0L, purse.look(51_200L, true, 2L), "sold in a menu");
		assertEquals(0L, purse.look(51_000L, false, 3L));
		assertEquals(0L, purse.look(-1L, false, 4L), "the sidebar shows no purse");
		assertEquals(0L, purse.look(90_000L, false, 5L));
		assertEquals(0L, purse.look(60_000_000L, false, 6L), "from the bank");
		assertEquals(59_910_000L, purse.takeSkipped());
		assertEquals(0L, purse.takeSkipped());
		purse.reset();
		assertEquals(0L, purse.look(5L, false, 7L));
		assertEquals(50_000L, purse.paidFor(50_000L, 60_000L), "nothing paid lately: the list price");
	}

	@Test
	void rewardChestMenus() {
		assertTrue(RewardChest.isTitle("Bedrock Chest"));
		assertTrue(RewardChest.isTitle("Obsidian Reward Chest"));
		assertTrue(RewardChest.isTitle("Paid Chest"));
		assertTrue(RewardChest.isKuudra("Free Chest"));
		assertFalse(RewardChest.isTitle("Large Chest"));
		assertFalse(RewardChest.isTitle("Chest"));
		assertFalse(RewardChest.isTitle("Ender Chest"));
		assertTrue(RewardChest.isButton("Open Reward Chest"));
		assertEquals(new RewardChest.Loot("", "Undead Essence", 32), RewardChest.loot("", "Undead Essence x32", 1));
		RewardChest free = RewardChest.of("Wood Chest", List.of(), List.of("Cost", "FREE"));
		assertEquals(0L, free.coins());
		assertTrue(free.keys().isEmpty());
		RewardChest kuudra = RewardChest.of("Paid Chest", List.of(), List.of("Cost", "Kuudra Key", "", "NOTE: coins"));
		assertTrue(kuudra.kuudra());
		assertEquals("Kuudra Key", kuudra.keys().get(0).name());
	}

	@Test
	void linesOfTheGame() {
		assertEquals("Mining", ProfitTrackers.skillOf("2,000/2,000❤     +12.5 Mining (1,234/5,000)     500/500✎ Mana"));
		assertEquals("Fishing", ProfitTrackers.skillOf("+1,250 Fishing (45.2%)"));
		assertNull(ProfitTrackers.skillOf("+5 Enchanting (1/2)"));
		assertTrue(ProfitTrackers.isRefusal("You don't have enough coins!"));
		assertFalse(ProfitTrackers.isRefusal("You opened the chest."));
		assertFalse(ProfitTrackers.isOld(0L, now));
		assertFalse(ProfitTrackers.isOld(now - 60_000L, now));
		assertTrue(ProfitTrackers.isOld(now - 86_400_000L, now));
		assertNotNull(TrackerId.parse("RIFT/TIMITE"));
		assertNull(TrackerId.parse("MINING/NOTHING"));
		assertEquals(Gather.DIAMOND, Gather.ofItem("ENCHANTED_DIAMOND_BLOCK"));
		assertEquals(Gather.MITHRIL, Gather.ofItem("TITANIUM_ORE"));
		assertEquals(Gather.GEMSTONE, Gather.ofItem("FINE_JADE_GEM"));
		assertNull(Gather.ofItem("DIAMOND_SWORD"));
	}
}
