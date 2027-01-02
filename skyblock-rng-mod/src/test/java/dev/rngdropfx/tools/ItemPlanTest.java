package dev.rngdropfx.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonParser;
import dev.rngdropfx.items.ItemUpgrades;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ItemPlanTest {
	private static final String STARS = "\"upgrade_costs\":[[{\"essence_type\":\"WITHER\",\"amount\":150}],[{\"essence_type\":\"WITHER\",\"amount\":300}],"
			+ "[{\"essence_type\":\"WITHER\",\"amount\":500}],[{\"essence_type\":\"WITHER\",\"amount\":900}],[{\"essence_type\":\"WITHER\",\"amount\":1500}]]";
	private static final SkyblockItem HYPERION = item("HYPERION", "Hyperion", "SWORD", "LEGENDARY",
			"{\"dungeon_item\":true," + STARS + ",\"gemstone_slots\":[{\"slot_type\":\"SAPPHIRE\",\"costs\":[{\"type\":\"COINS\",\"coins\":250000},"
					+ "{\"item_id\":\"FLAWLESS_SAPPHIRE_GEM\",\"amount\":4}]},{\"slot_type\":\"COMBAT\",\"costs\":[{\"type\":\"COINS\",\"coins\":250000}]}]}");
	private static final SkyblockItem TERMINATOR = item("TERMINATOR", "Terminator", "BOW", "LEGENDARY",
			"{\"dungeon_item_conversion_cost\":{\"essence_type\":\"DRAGON\",\"amount\":300}," + STARS + "}");
	private static final SkyblockItem DRILL = item("DIVAN_DRILL", "Divan's Drill", "DRILL", "MYTHIC",
			"{\"gemstone_slots\":[{\"slot_type\":\"AMBER\"},{\"slot_type\":\"MINING\"}]}");
	private static final SkyblockItem HOE = item("THEORETICAL_HOE_WHEAT_3", "Euclid's Wheat Hoe", "FARMING_TOOL", "RARE", "{}");

	@TempDir
	Path dir;

	private static SkyblockItem item(String id, String name, String category, String tier, String json) {
		return new SkyblockItem(id, name, "", 0, "", "", "", false, -1, category, tier,
				ItemUpgrades.fromApi(JsonParser.parseString(json).getAsJsonObject()));
	}

	@BeforeAll
	static void items() {
		SkyblockItemIndex.useForTest(List.of(HYPERION, TERMINATOR, DRILL, HOE));
	}

	@BeforeEach
	void file() {
		ItemPlans.useFile(dir.resolve("plans.json"));
	}

	private static MaxPlan.Step step(List<MaxPlan.Step> steps, String key) {
		for (MaxPlan.Step step : steps) {
			if (step.key.equals(key)) {
				return step;
			}
		}
		return null;
	}

	private static List<MaxPlan.Step> steps(SkyblockItem item) {
		return MaxPlan.steps(item, Map.of());
	}

	@Test
	void aHyperionGetsWhatAMageNeeds() {
		List<MaxPlan.Step> steps = steps(HYPERION);
		assertEquals("ultimate_wise", step(steps, "ultimate").option.id());
		assertEquals("heroic", step(steps, "reforge").option.id());
		assertEquals(10, step(steps, "hpb").need);
		assertEquals(5, step(steps, "fuming").need);
		assertEquals(5, step(steps, "stars").need);
		assertEquals(5, step(steps, "master").need);
		assertNull(step(steps, "dungeon"), "it is a dungeon item from the start");
		assertNotNull(step(steps, "scroll:IMPLOSION_SCROLL"));
		// The open slot follows the item's own Sapphire slot.
		assertEquals("SAPPHIRE", step(steps, "gem:1").option.id());
		assertTrue(step(steps, "gem:0").options.isEmpty());
		assertEquals(7, step(steps, "ench:sharpness") == null ? step(steps, "ench:critical").need : 7);
		assertTrue(step(steps, "ench:mana_steal").optional);
		assertFalse(step(steps, "ench:life_steal").optional);
	}

	@Test
	void otherItemsGetTheirOwnSteps() {
		List<MaxPlan.Step> bow = steps(TERMINATOR);
		assertEquals(300, step(bow, "dungeon").levels.get(0).get(0).amount());
		assertNotNull(step(bow, "master"));
		assertNull(step(bow, "scroll:IMPLOSION_SCROLL"));
		List<MaxPlan.Step> drill = steps(DRILL);
		assertNotNull(step(drill, "part:engine"));
		assertNotNull(step(drill, "divan_coating"));
		assertNull(step(drill, "hpb"));
		assertNull(step(drill, "stars"));
		assertEquals("AMBER", step(drill, "gem:1").option.id());
	}

	@Test
	void aHoeGetsItsCropsTurboEnchantment() {
		List<MaxPlan.Step> hoe = steps(HOE);
		MaxPlan.Step turbo = hoe.stream().filter(step -> step.option != null && step.option.id().startsWith("turbo_")).findFirst().orElseThrow();
		assertEquals("turbo_wheat", turbo.option.id());
		assertEquals(5, step(hoe, "ffd").need);
	}

	@Test
	void oneForAllStandsAlone() {
		List<MaxPlan.Step> steps = MaxPlan.steps(HYPERION, Map.of("ultimate", "ultimate_one_for_all"));
		assertTrue(steps.stream().noneMatch(step -> step.group == MaxPlan.Group.ENCHANTS));
	}

	@Test
	void theCheapestWayToABook() {
		Enchants.Enchant chimera = Enchants.enchant("ultimate_chimera", "SWORD");
		Map<String, Double> prices = new HashMap<>();
		prices.put(chimera.book(5), 2000.0);
		prices.put(chimera.book(1), 100.0);
		MaxPlan.Buy buy = MaxPlan.book(chimera, 5, id -> prices.getOrDefault(id, 0.0));
		assertEquals(chimera.book(1), buy.id());
		assertEquals(16, buy.amount());
		assertEquals(1600.0, buy.total());
		prices.put(chimera.book(5), 1500.0);
		assertEquals(chimera.book(5), MaxPlan.book(chimera, 5, id -> prices.getOrDefault(id, 0.0)).id());
		assertNull(MaxPlan.book(chimera, 5, id -> 0.0));
		assertTrue(MaxPlan.book(chimera, 5, id -> -1.0).each() < 0.0);
	}

	@Test
	void levelsAboveTheBookCostTheirItem() {
		MaxPlan.Step critical = step(steps(HYPERION), "ench:critical");
		MaxPlan.Prices prices = id -> id.equals("POINTY_EYE") ? 500.0 : id.equals("ENCHANTMENT_CRITICAL_6") ? 50.0 : 0.0;
		assertEquals(550.0, MaxPlan.price(critical, 0, prices).coins());
		assertEquals(500.0, MaxPlan.price(critical, 6, prices).coins());
		assertEquals(0.0, MaxPlan.price(critical, 7, prices).coins());
		// Efficiency above V: one Sil-Ex per level.
		MaxPlan.Step efficiency = step(steps(DRILL), "ench:efficiency");
		MaxPlan.Price price = MaxPlan.price(efficiency, 7, id -> id.equals("SIL_EX") ? 10.0 : 0.0);
		assertEquals(30.0, price.coins());
		assertEquals(5, MaxPlan.price(efficiency, 0, id -> id.equals("SIL_EX") ? 10.0 : 0.0).buys().get(0).amount());
	}

	@Test
	void starsCostWhatIsLeft() {
		MaxPlan.Step stars = step(steps(HYPERION), "stars");
		MaxPlan.Price price = MaxPlan.price(stars, 3, id -> 2.0);
		assertEquals(1, price.buys().size());
		assertEquals(2400, price.buys().get(0).amount());
		assertEquals(4800.0, price.coins());
		assertTrue(MaxPlan.price(stars, 3, id -> 0.0).unknown());
		assertTrue(MaxPlan.price(stars, 3, id -> -1.0).loading());
	}

	private static CompoundTag hyperion(String uuid) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "HYPERION");
		tag.putString("uuid", uuid);
		tag.putInt("hot_potato_count", 12);
		tag.putInt("rarity_upgrades", 1);
		tag.putInt("upgrade_level", 7);
		tag.putString("modifier", "heroic");
		CompoundTag enchants = new CompoundTag();
		enchants.putInt("sharpness", 6);
		enchants.putInt("critical", 7);
		enchants.putInt("ultimate_chimera", 3);
		enchants.putInt("smite", 7);
		tag.put("enchantments", enchants);
		CompoundTag gems = new CompoundTag();
		gems.putString("SAPPHIRE_0", "PERFECT");
		CompoundTag combat = new CompoundTag();
		combat.putString("quality", "FLAWLESS");
		gems.put("COMBAT_0", combat);
		gems.putString("COMBAT_0_gem", "JASPER");
		ListTag open = new ListTag();
		open.add(StringTag.valueOf("SAPPHIRE_0"));
		open.add(StringTag.valueOf("COMBAT_0"));
		gems.put("unlocked_slots", open);
		tag.put("gems", gems);
		ListTag scrolls = new ListTag();
		scrolls.add(StringTag.valueOf("IMPLOSION_SCROLL"));
		tag.put("ability_scroll", scrolls);
		return tag;
	}

	@Test
	void readsWhatIsOnTheItem() {
		HeldItem.State state = HeldItem.read(hyperion("a"), HYPERION);
		List<MaxPlan.Step> steps = MaxPlan.steps(HYPERION, state.choices());
		assertEquals(10, step(steps, "hpb").have(state.have()));
		assertEquals(2, step(steps, "fuming").have(state.have()));
		assertEquals(1, step(steps, "recomb").have(state.have()));
		assertEquals(5, step(steps, "stars").have(state.have()));
		assertEquals(2, step(steps, "master").have(state.have()));
		assertEquals(1, step(steps, "reforge").have(state.have()));
		assertEquals(1, step(steps, "scroll:IMPLOSION_SCROLL").have(state.have()));
		assertEquals(0, step(steps, "scroll:SHADOW_WARP_SCROLL").have(state.have()));
		assertEquals("ultimate_chimera", step(steps, "ultimate").option.id());
		assertEquals(3, step(steps, "ultimate").have(state.have()));
		assertEquals(7, step(steps, "ench:critical").have(state.have()));
		// A perfect gemstone is done; a flawless one leaves the open slot.
		assertEquals(2, step(steps, "gem:0").have(state.have()));
		assertEquals("JASPER", step(steps, "gem:1").option.id());
		assertEquals(1, step(steps, "gem:1").have(state.have()));
	}

	@Test
	void anotherGemstoneNeedsItsOwnPerfectOne() {
		CompoundTag tag = hyperion("a");
		tag.getCompoundOrEmpty("gems").getCompoundOrEmpty("COMBAT_0").putString("quality", "PERFECT");
		HeldItem.State state = HeldItem.read(tag, HYPERION);
		assertEquals(2, step(MaxPlan.steps(HYPERION, state.choices()), "gem:1").have(state.have()));
		assertEquals(1, step(MaxPlan.steps(HYPERION, Map.of("gem:1", "SAPPHIRE")), "gem:1").have(state.have()));
	}

	@Test
	void plansFollowTheHeldItem() {
		assertEquals(ItemPlans.Read.DONE, ItemPlans.read(hyperion("a"), "Hyperion"));
		ItemPlans.Plan plan = ItemPlans.selected();
		assertEquals("a", plan.uuid);
		MaxPlan.Step ultimate = step(MaxPlan.steps(HYPERION, plan.choices), "ultimate");
		// Another ultimate picked by hand stays when the item is held again.
		ItemPlans.choose(plan, ultimate, ultimate.options.stream().filter(option -> option.id().equals("ultimate_wise")).findFirst().orElseThrow());
		CompoundTag better = hyperion("a");
		better.putInt("hot_potato_count", 15);
		ItemPlans.follow(better);
		assertEquals(5, plan.have.get("fuming"));
		assertEquals("ultimate_wise", plan.choices.get("ultimate"));
		// Another sword of the same kind gets a plan of its own.
		assertEquals(ItemPlans.Read.DONE, ItemPlans.read(hyperion("b"), "Hyperion"));
		assertEquals(2, ItemPlans.all().size());
		assertEquals(ItemPlans.Read.UNKNOWN, ItemPlans.read(new CompoundTag(), "Dirt"));
	}

	@Test
	void aLookUpIsOnlyKeptWithAChange() {
		ItemPlans.Plan plan = ItemPlans.open("DIVAN_DRILL", "Divan's Drill");
		assertTrue(ItemPlans.isDraft(plan));
		assertSame(plan, ItemPlans.selected());
		assertTrue(ItemPlans.all().isEmpty());
		MaxPlan.Step recomb = step(steps(DRILL), "recomb");
		ItemPlans.toggle(plan, recomb);
		assertFalse(ItemPlans.isDraft(plan));
		assertEquals(1, ItemPlans.all().size());
		MaxPlan.Step polarvoid = step(steps(DRILL), "polarvoid");
		ItemPlans.advance(plan, polarvoid);
		ItemPlans.advance(plan, polarvoid);
		ItemPlans.setSkipped(plan, step(steps(DRILL), "divan_coating"), true);
		ItemPlans.Summary before = ItemPlans.summary(plan, id -> 100.0);

		// Everything is still there after a restart.
		ItemPlans.useFile(dir.resolve("plans.json"));
		ItemPlans.Plan read = ItemPlans.selected();
		assertEquals("DIVAN_DRILL", read.item);
		assertEquals(2, read.have.get("polarvoid"));
		assertTrue(ItemPlans.skipped(read, step(steps(DRILL), "divan_coating")));
		ItemPlans.Summary after = ItemPlans.summary(read, id -> 100.0);
		assertEquals(before.done(), after.done());
		assertEquals(before.coins(), after.coins());
		assertEquals(1, after.done());
		assertTrue(after.shopping().stream().anyMatch(buy -> buy.id().equals("POLARVOID_BOOK") && buy.amount() == 3));
		assertTrue(after.shopping().stream().noneMatch(buy -> buy.id().equals("DIVAN_POWDER_COATING")));
		ItemPlans.toggle(read, recomb);
		assertEquals(0, ItemPlans.summary(read, id -> 100.0).done());
	}

	@Test
	void aWholeTypeCanBePlanned() {
		ItemPlans.Plan plan = ItemPlans.open(MaxPlan.TYPE + "HELMET", "Helmet");
		ItemPlans.Summary summary = ItemPlans.summary(plan, id -> 0.0);
		assertTrue(summary.steps().size() > 10);
		assertNotNull(step(summary.steps(), "ultimate"));
		assertTrue(summary.unknown());
	}
}
