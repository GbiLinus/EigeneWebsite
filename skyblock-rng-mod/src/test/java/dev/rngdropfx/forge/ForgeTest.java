package dev.rngdropfx.forge;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.rngdropfx.forge.ForgeProfit.Price;
import dev.rngdropfx.forge.ForgeProfit.Settings;
import dev.rngdropfx.forge.ForgeProfit.State;
import dev.rngdropfx.forge.ForgeState.Kind;
import dev.rngdropfx.forge.ForgeState.Read;

/** The Forge: recipes, what the menu and the tab list say, the reminder and the profit. */
class ForgeTest {
	private static final long NOW = 1_800_000_000_000L;
	private static final long HOUR = 3_600_000L;
	private static final Settings PLAIN = new Settings(false, false, 0, false);

	@TempDir
	Path folder;

	@BeforeEach
	void start() {
		ForgeState.reload(folder.resolve("forge.json"), "me");
	}

	@AfterEach
	void stop() {
		ForgeState.reload(null, "");
	}

	// ----- Recipes -----

	@Test
	void everyRecipeIsComplete() {
		List<ForgeRecipes.Recipe> all = ForgeRecipes.all();
		assertEquals(122, all.size());
		Set<String> ids = new HashSet<>();
		for (ForgeRecipes.Recipe recipe : all) {
			assertTrue(ids.add(recipe.id()), recipe.id());
			assertTrue(recipe.seconds() >= 30 && recipe.seconds() <= 7 * 86_400, recipe.name());
			assertTrue(recipe.hotm() >= 2 && recipe.hotm() <= 10, recipe.name());
			assertFalse(recipe.needs().isEmpty(), recipe.name());
			for (ForgeRecipes.Need need : recipe.needs()) {
				assertTrue(need.count() > 0 && !need.id().isBlank(), recipe.name());
			}
		}
	}

	@Test
	void findsARecipeHoweverTheGameWritesIt() {
		assertEquals("PERFECT_AMBER_GEM", ForgeRecipes.find("§6⸕ Perfect Amber Gemstone").id());
		assertEquals("PET_MOLE:LEGENDARY", ForgeRecipes.find("§7[Lvl 1] §6Mole").id());
		assertEquals("PET_MOLE:LEGENDARY", ForgeRecipes.find("Mole Pet").id());
		assertEquals("DIVAN_DRILL", ForgeRecipes.find("Divan's Drill").id());
		assertNull(ForgeRecipes.find("Dirt"));
		assertNull(ForgeRecipes.find(null));
	}

	// ----- Reading -----

	@Test
	void readsTimes() {
		assertArrayEquals(new long[] {30 * HOUR, HOUR}, ForgeState.time("1d 6h"));
		assertArrayEquals(new long[] {5 * HOUR + 23 * 60_000L + 10_000L, 1_000L}, ForgeState.time("5h 23m 10s"));
		assertArrayEquals(new long[] {45_000L, 1_000L}, ForgeState.time("45s"));
		assertNull(ForgeState.time("soon"));
	}

	@Test
	void readsTheSlotsOfTheMenu() {
		assertEquals(Read.EMPTY, ForgeState.menuSlot("§aSlot #1", List.of("View and start forge", "processes using the", "materials that you have.", "",
				"Click to select a process!")));
		assertEquals(Read.LOCKED, ForgeState.menuSlot("§cSlot #7", List.of("Requires Heart of the Mountain Tier 7!")));
		assertEquals(new Read(Kind.RUNNING, "Refined Titanium", 2 * HOUR + 60_000L, 60_000L),
				ForgeState.menuSlot("§6Refined Titanium", List.of("LEGENDARY", "", "Time Remaining: 2h 1m")));
		assertEquals(Read.ready("Mole"), ForgeState.menuSlot("§7[Lvl 1] §6Mole", List.of("Time Remaining: Completed!")));
		assertNull(ForgeState.menuSlot(" ", List.of()));
	}

	private static final List<String> TAB = List.of("Info", "Area: Hub", "Profile: Strawberry ♲", "", "Forges:", "1) Refined Titanium: 5h 23m", "2) EMPTY",
			"Info", "3) Drill Motor: Ready!", "4) LOCKED", "", "Commissions:", "1) Mithril Miner: 50%");

	@Test
	void readsTheTabList() {
		Map<Integer, Read> slots = ForgeState.tab(TAB);
		assertEquals(4, slots.size());
		assertEquals(new Read(Kind.RUNNING, "Refined Titanium", 5 * HOUR + 23 * 60_000L, 60_000L), slots.get(1));
		assertEquals(Read.EMPTY, slots.get(2));
		assertEquals(Read.ready("Drill Motor"), slots.get(3));
		assertEquals(Read.LOCKED, slots.get(4));
		assertEquals("Strawberry", ForgeState.tabProfile(TAB));
		assertNull(ForgeState.tab(List.of("Area: Hub", "1) Not a forge: 5h")));
	}

	@Test
	void readsTheHeartOfTheMountain() {
		assertEquals(5, ForgeState.hotmTier("Tier 5", List.of("You have unlocked this tier.", "UNLOCKED")));
		assertEquals(0, ForgeState.hotmTier("Tier 6", List.of("Progress: 10%")));
		assertEquals(0, ForgeState.hotmTier("Mole", List.of("UNLOCKED")));
		assertEquals(12, ForgeState.quickForge(List.of("Level 12/20", "", "ENABLED")));
		assertEquals(0, ForgeState.quickForge(List.of("Level 12/20", "", "DISABLED")));
	}

	// ----- Following it -----

	private static Map<Integer, Read> one(Read read) {
		return Map.of(1, read);
	}

	private static Read running(String item, long millis) {
		return new Read(Kind.RUNNING, item, millis, 1_000L);
	}

	@Test
	void remindsOnceWhenAProcessEnds() {
		ForgeState.apply(one(running("Refined Titanium", HOUR)), NOW, true);
		assertTrue(ForgeState.due(NOW + HOUR - 1_000L, 0L).isEmpty());
		List<ForgeState.Due> due = ForgeState.due(NOW + HOUR, 0L);
		assertEquals(1, due.size());
		assertEquals("Refined Titanium", due.get(0).process().item);
		assertEquals("", due.get(0).otherProfile());
		assertTrue(ForgeState.due(NOW + 5 * HOUR, 0L).isEmpty());
	}

	@Test
	void remindsAgainUntilCollected() {
		ForgeState.apply(one(running("Drill Motor", HOUR)), NOW, true);
		assertEquals(1, ForgeState.due(NOW + HOUR, 600_000L).size());
		assertTrue(ForgeState.due(NOW + HOUR + 599_000L, 600_000L).isEmpty());
		assertEquals(1, ForgeState.due(NOW + HOUR + 600_000L, 600_000L).size());
		ForgeState.apply(one(Read.EMPTY), NOW + HOUR + 700_000L, true);
		assertTrue(ForgeState.due(NOW + 9 * HOUR, 600_000L).isEmpty());
		assertTrue(ForgeState.processes().isEmpty());
	}

	@Test
	void whatIsSeenFinishedInTheMenuNeedsNoReminder() {
		ForgeState.apply(one(Read.ready("Drill Motor")), NOW, true);
		assertTrue(ForgeState.due(NOW + 1L, 0L).isEmpty());
		ForgeState.reload(folder.resolve("other.json"), "me");
		ForgeState.apply(one(Read.ready("Drill Motor")), NOW, false);
		assertEquals(1, ForgeState.due(NOW + 1L, 0L).size());
	}

	@Test
	void theTabListsRoughTimesDoNotMoveAnExactEnd() {
		ForgeState.apply(one(running("Refined Titanium", 2 * HOUR + 59_000L)), NOW, true);
		long end = ForgeState.processes().get(0).end;
		for (long later = 60_000L; later < 2 * HOUR; later += 61_000L) {
			long left = end - NOW - later;
			ForgeState.apply(one(new Read(Kind.RUNNING, "Refined Titanium", left / 60_000L * 60_000L, 60_000L)), NOW + later, false);
			assertEquals(end, ForgeState.processes().get(0).end);
		}
		// The Gauntlet took ten minutes off: that is followed.
		ForgeState.apply(one(new Read(Kind.RUNNING, "Refined Titanium", 60 * 60_000L, 60_000L)), NOW + 50 * 60_000L, false);
		assertTrue(ForgeState.processes().get(0).end < end - 9 * 60_000L);
	}

	@Test
	void theSameItemAgainIsANewProcess() {
		ForgeState.apply(one(running("Refined Titanium", 12 * HOUR)), NOW, true);
		assertEquals(1, ForgeState.due(NOW + 12 * HOUR, 0L).size());
		ForgeState.apply(one(running("Refined Titanium", 12 * HOUR)), NOW + 13 * HOUR, false);
		assertTrue(ForgeState.due(NOW + 24 * HOUR, 0L).isEmpty());
		assertEquals(0.5F, ForgeState.processes().get(0).progress(NOW + 19 * HOUR), 0.01F);
		assertEquals(1, ForgeState.due(NOW + 25 * HOUR, 0L).size());
	}

	@Test
	void theTabListLagsBehindTheMenu() {
		ForgeState.apply(Map.of(3, Read.EMPTY), NOW, true);
		ForgeState.onTab(TAB, NOW + 2_000L);
		assertTrue(ForgeState.processes().isEmpty());
		ForgeState.onTab(TAB, NOW + ForgeState.TAB_LAG_MS);
		assertEquals(2, ForgeState.processes().size());
		assertEquals(3, ForgeState.unlocked());
	}

	@Test
	void everyProfileIsKeptAndRemindedOf() {
		ForgeState.onTab(List.of("Profile: Apple", "Forges:", "1) Refined Titanium: 1h 0m"), NOW);
		ForgeState.onTab(List.of("Profile: Banana", "Forges:", "1) EMPTY"), NOW + 1_000L);
		assertTrue(ForgeState.processes().isEmpty());
		// After a restart, from the file.
		ForgeState.reload(folder.resolve("forge.json"), "me");
		List<ForgeState.Due> due = ForgeState.due(NOW + 2 * HOUR, 0L);
		assertEquals(1, due.size());
		assertEquals("Apple", due.get(0).otherProfile());
		ForgeState.reload(folder.resolve("forge.json"), "someone else");
		assertTrue(ForgeState.due(NOW + 9 * HOUR, 1L).isEmpty());
	}

	@Test
	void whatWasReadBeforeTheProfileWasKnownMovesToIt() {
		ForgeState.apply(one(running("Drill Motor", HOUR)), NOW, true);
		ForgeState.onTab(List.of("Profile: Apple"), NOW + 1_000L);
		assertEquals(1, ForgeState.processes().size());
		List<ForgeState.Due> due = ForgeState.due(NOW + HOUR, 0L);
		assertEquals(1, due.size());
		assertEquals("", due.get(0).otherProfile());
	}

	@Test
	void aBrokenFileStartsEmpty() throws java.io.IOException {
		java.nio.file.Files.writeString(folder.resolve("forge.json"), "{\"profiles\": 5");
		ForgeState.reload(folder.resolve("forge.json"), "me");
		assertFalse(ForgeState.known());
	}

	// ----- Profit -----

	private static Price bazaar(double sellOrder, double instant, double perDay) {
		return new Price(false, true, sellOrder, instant, sellOrder, instant, perDay, perDay / 2.0);
	}

	private static ForgeProfit.Market market(Map<String, Price> prices) {
		return (id, result) -> prices.getOrDefault(id, Price.NONE);
	}

	@Test
	void quickForgeAsInTheGame() {
		assertEquals(1.0, ForgeProfit.quickForge(0), 1e-9);
		assertEquals(0.895, ForgeProfit.quickForge(1), 1e-9);
		assertEquals(0.85, ForgeProfit.quickForge(10), 1e-9);
		assertEquals(0.7, ForgeProfit.quickForge(20), 1e-9);
		ForgeRecipes.Recipe mixture = ForgeRecipes.find("Gemstone Mixture");
		assertEquals(3 * HOUR, ForgeProfit.millis(mixture, new Settings(false, false, 0, true)));
		assertEquals(Math.round(4 * HOUR * 0.7 * 0.75), ForgeProfit.millis(mixture, new Settings(false, false, 20, true)));
	}

	@Test
	void auctionFees() {
		assertEquals(5_000.0, ForgeProfit.auctionFee(500_000.0), 1e-6);
		assertEquals(100_000.0, ForgeProfit.auctionFee(5_000_000.0), 1e-6);
		assertEquals(600_000.0, ForgeProfit.auctionFee(20_000_000.0), 1e-6);
		assertEquals(7_000_000.0, ForgeProfit.auctionFee(200_000_000.0), 1e-6);
		// Collecting never leaves less than a million.
		assertEquals(10_050.0 + 5_000.0, ForgeProfit.auctionFee(1_005_000.0), 1e-6);
	}

	@Test
	void addsARecipeUp() {
		ForgeRecipes.Recipe titanium = ForgeRecipes.find("Refined Titanium");
		Map<String, Price> prices = Map.of("ENCHANTED_TITANIUM", bazaar(10_000.0, 9_000.0, 1e6), "REFINED_TITANIUM", bazaar(400_000.0, 380_000.0, 1e4));
		ForgeProfit.Result result = ForgeProfit.of(titanium, PLAIN, market(prices));
		assertEquals(State.KNOWN, result.state());
		assertEquals(160_000.0, result.cost(), 1e-6);
		assertEquals(235_000.0, result.profit(), 1e-6);
		assertEquals(235_000.0 / 12.0, result.perHour(), 1e-6);
		assertFalse(result.limited());
		ForgeProfit.Result other = ForgeProfit.of(titanium, new Settings(true, true, 0, false), market(prices));
		assertEquals(380_000.0 * 0.9875 - 144_000.0, other.profit(), 1e-6);
	}

	@Test
	void demandLimitsTheProfitPerHour() {
		ForgeRecipes.Recipe key = ForgeRecipes.find("Tungsten Key");
		assertTrue(ForgeProfit.isShort(key));
		Map<String, Price> prices = Map.of("ENCHANTED_TUNGSTEN", bazaar(1.0, 1.0, 1e6), "BEJEWELED_HANDLE", bazaar(8.0, 8.0, 1e6), "TUNGSTEN_KEY",
				bazaar(1_000.0, 900.0, 48.0));
		ForgeProfit.Result result = ForgeProfit.of(key, PLAIN, market(prices));
		assertTrue(result.limited());
		assertEquals(2.0 * (987.5 - 200.0), result.perHour(), 1e-6);
	}

	@Test
	void saysWhyThereIsNoProfit() {
		Map<String, Price> prices = Map.of("FLAWLESS_RUBY_GEM", bazaar(3e6, 3e6, 100.0), "PERFECT_RUBY_GEM", bazaar(16e6, 15e6, 100.0));
		ForgeProfit.Result ruby = ForgeProfit.of(ForgeRecipes.find("Perfect Ruby Gemstone"), PLAIN, market(prices));
		assertEquals(State.KNOWN, ruby.state());
		assertEquals(15e6, ruby.cost(), 1e-6);
		assertTrue(ruby.lines().get(1).own());
		assertEquals(State.UNSELLABLE, ForgeProfit.of(ForgeRecipes.find("Secret Railroad Pass"), PLAIN, market(prices)).state());
		assertEquals(State.NO_PRICE, ForgeProfit.of(ForgeRecipes.find("Perfect Opal Gemstone"), PLAIN, market(prices)).state());
		assertEquals(State.LOADING, ForgeProfit.of(ForgeRecipes.find("Diamonite"), PLAIN, (id, result) -> Price.LOADING).state());
		List<ForgeProfit.Result> ranking = ForgeProfit.ranking(PLAIN, ForgeProfit.Sort.PROFIT, market(prices));
		assertEquals("PERFECT_RUBY_GEM", ranking.get(0).recipe().id());
		assertEquals(122, ranking.size());
	}

	// ----- Times as text -----

	@Test
	void writesTimes() {
		assertEquals("1d 6h", ForgeReminder.left(30 * HOUR));
		assertEquals("3h 12m", ForgeReminder.left(3 * HOUR + 12 * 60_000L));
		assertEquals("12:34", ForgeReminder.left(12 * 60_000L + 34_000L));
		assertEquals("6h", ForgeReminder.length(6 * HOUR));
		assertEquals("1d 6h", ForgeReminder.length(30 * HOUR));
		assertEquals("4h 30m", ForgeReminder.length(4 * HOUR + 30 * 60_000L));
		assertEquals("30s", ForgeReminder.length(30_000L));
		assertNotNull(ForgeReminder.clock(NOW, NOW, Locale.GERMANY));
		assertTrue(ForgeReminder.clock(NOW + 48 * HOUR, NOW, Locale.GERMANY).length() > ForgeReminder.clock(NOW, NOW, Locale.GERMANY).length());
	}

	// ----- The planner -----

	private static ForgePlan.Result plan(String name, int count, String start, Map<String, Long> stock) {
		return ForgePlan.of(ForgeRecipes.find(name), count, start, stock, PLAIN);
	}

	private static ForgePlan.Piece piece(List<ForgePlan.Piece> pieces, String id) {
		return pieces.stream().filter(piece -> piece.id().equals(id)).findFirst().orElse(null);
	}

	@Test
	void plansADrillDownToTheBaseResources() {
		ForgePlan.Result plan = plan("Titanium Drill DR-X655", 1, null, Map.of());
		assertEquals("TITANIUM_DRILL_3", plan.start());
		assertEquals(5, piece(plan.direct(), "REFINED_DIAMOND").needed());
		// Five go in directly, ten more into the Golden Plates of the ten Mithril Plates.
		assertEquals(15, piece(plan.forge(), "REFINED_DIAMOND").needed());
		assertEquals(30, piece(plan.base(), "ENCHANTED_DIAMOND_BLOCK").needed());
		assertEquals((32 + 10) * 16, piece(plan.base(), "ENCHANTED_TITANIUM").needed());
		assertEquals(50 * 160, piece(plan.base(), "ENCHANTED_MITHRIL").needed());
		assertEquals(16 * 320, piece(plan.base(), "SLUDGE_JUICE").needed());
		assertNull(piece(plan.base(), "TITANIUM_DRILL_3"));
		assertNull(piece(plan.base(), "ENCHANTED_COAL_BLOCK"));
		assertEquals(0.0F, plan.progress());
		// Refined Diamond, Golden Plate, Mithril Plate, drill.
		assertEquals((8 + 6 + 18) * HOUR + 30_000L, plan.chain());
		assertEquals((15 * 8 + 50 * 6 + 42 * 12 + 10 * 6 + 10 * 18 + 16 * 4) * HOUR + 30_000L, plan.work());
		assertEquals(plan.work(), plan.time(1));
		assertEquals(plan.work() / 7, plan.time(7));
	}

	@Test
	void plansAnUpgradeFromAnyOlderVersion() {
		List<ForgeRecipes.Recipe> starts = ForgePlan.starts(ForgeRecipes.find("Titanium Drill DR-X655"));
		assertEquals(List.of("TITANIUM_DRILL_3", "TITANIUM_DRILL_2", "TITANIUM_DRILL_1"), starts.stream().map(ForgeRecipes.Recipe::id).toList());
		assertEquals(30 + 60, piece(plan("Titanium Drill DR-X655", 1, "TITANIUM_DRILL_2", Map.of()).base(), "ENCHANTED_DIAMOND_BLOCK").needed());
		ForgePlan.Result scratch = plan("Titanium Drill DR-X655", 1, ForgePlan.SCRATCH, Map.of());
		assertNull(scratch.start());
		assertNotNull(piece(scratch.forge(), "TITANIUM_DRILL_1"));
		assertNotNull(piece(scratch.base(), "ENCHANTED_COAL_BLOCK"));
		// A Drill Motor is a part of an engine, not its older version; a plate has none.
		assertEquals("MITHRIL_DRILL_ENGINE", ForgePlan.older(ForgePlan.recipe("TITANIUM_DRILL_ENGINE")).id());
		assertNull(ForgePlan.older(ForgePlan.recipe("MITHRIL_PLATE")));
		assertNull(ForgePlan.older(ForgePlan.recipe("PET_MOLE:LEGENDARY")));
	}

	@Test
	void whatThePlayerHasIsTakenOffWithAllThatIsInIt() {
		ForgePlan.Result plan = plan("Titanium Drill DR-X655", 1, null, Map.of("MITHRIL_PLATE", 4L, "ENCHANTED_DIAMOND_BLOCK", 7L));
		assertEquals(6, piece(plan.forge(), "MITHRIL_PLATE").missing());
		assertEquals(11, piece(plan.forge(), "REFINED_DIAMOND").needed());
		assertEquals(new ForgePlan.Piece("ENCHANTED_DIAMOND_BLOCK", "Enchanted Diamond Block", null, 22, 7), piece(plan.base(), "ENCHANTED_DIAMOND_BLOCK"));
		assertTrue(plan.progress() > 0.0F && plan.progress() < 1.0F);
		// More than needed is no more than all of it.
		assertEquals(2, piece(plan("Refined Diamond", 1, null, Map.of("ENCHANTED_DIAMOND_BLOCK", 99L)).base(), "ENCHANTED_DIAMOND_BLOCK").have());
		assertEquals(1.0F, plan("Refined Diamond", 1, null, Map.of("ENCHANTED_DIAMOND_BLOCK", 99L)).progress());
	}

	@Test
	void everyRecipeCanBePlanned() {
		for (ForgeRecipes.Recipe recipe : ForgeRecipes.all()) {
			for (String start : new String[] {null, ForgePlan.SCRATCH}) {
				ForgePlan.Result plan = ForgePlan.of(recipe, 3, start, Map.of(), PLAIN);
				assertEquals(recipe.needs().size(), plan.direct().size(), recipe.name());
				assertFalse(plan.base().isEmpty() && plan.start() == null, recipe.name());
				Set<String> made = new HashSet<>();
				for (ForgePlan.Piece piece : plan.forge()) {
					// In the order it can be forged: everything that goes in and is forged itself came before.
					for (ForgeRecipes.Need need : piece.recipe().needs()) {
						assertTrue(ForgePlan.recipe(need.id()) == null || made.contains(need.id()), recipe.name() + ": " + need.name());
					}
					made.add(piece.id());
					assertTrue(piece.needed() > 0L, recipe.name());
				}
				assertTrue(plan.chain() <= plan.work(), recipe.name());
			}
		}
	}

	@Test
	void breaksABaseResourceDownToWhatIsMined() {
		List<ForgeRecipes.Need> raw = ForgePlan.raw("ENCHANTED_DIAMOND_BLOCK", 30);
		assertEquals(List.of("ENCHANTED_DIAMOND", "DIAMOND"), raw.stream().map(ForgeRecipes.Need::id).toList());
		assertEquals(List.of(4_800, 768_000), raw.stream().map(ForgeRecipes.Need::count).toList());
		assertEquals(80, ForgePlan.raw("FLAWLESS_RUBY_GEM", 1).getFirst().count());
		assertTrue(ForgePlan.raw("PLASMA", 5).isEmpty());
	}
}
