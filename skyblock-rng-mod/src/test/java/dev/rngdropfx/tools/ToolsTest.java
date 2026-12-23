package dev.rngdropfx.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ToolsTest {
	@TempDir
	Path dir;

	@Test
	void bazaarButtonsAreRecognised() {
		assertEquals(BazaarGuard.Kind.SACKS, BazaarGuard.kind("Bazaar ➜ Mining", "Sell Sacks Now", true, true));
		assertEquals(BazaarGuard.Kind.INVENTORY, BazaarGuard.kind("Bazaar ➜ Farming", "§aSell Inventory Now", true, true));
		assertNull(BazaarGuard.kind("Bazaar ➜ Mining", "Sell Sacks Now", false, true));
		assertNull(BazaarGuard.kind("Auction House", "Sell Sacks Now", true, true));
		assertNull(BazaarGuard.kind("Bazaar ➜ Mining", "Enchanted Coal", true, true));
	}

	@Test
	void checklistsFromTemplatesAndByHand() {
		Checklists.useFile(dir.resolve("lists.json"));
		Checklists.Checklist run = Checklists.create(Checklists.Template.NUCLEUS, key -> "<" + key + ">");
		assertNotNull(run);
		assertEquals("<rngdropfx.checklist.template.nucleus>", run.title);
		assertEquals(6, run.steps.size());
		assertEquals("<rngdropfx.checklist.nucleus.1>", run.steps.get(0).text);
		Checklists.toggle(run.id, 0);
		Checklists.toggle(run.id, 3);
		assertTrue(Checklists.addStep(run.id, "  Quick Claw  "));
		assertFalse(Checklists.addStep(run.id, "   "));
		Checklists.removeStep(run.id, 1);
		Checklists.rename(run.id, "My run");
		Checklists.Checklist empty = Checklists.create(Checklists.Template.EMPTY, key -> key);
		assertEquals(0, empty.steps.size());

		// Read back from the file.
		Checklists.useFile(dir.resolve("lists.json"));
		List<Checklists.Checklist> lists = Checklists.all();
		assertEquals(2, lists.size());
		Checklists.Checklist read = lists.get(1);
		assertEquals("My run", read.title);
		assertEquals(6, read.steps.size());
		assertEquals("Quick Claw", read.steps.get(5).text);
		assertEquals(2, read.doneCount());
		Checklists.reset(read.id);
		assertEquals(0, Checklists.all().get(1).doneCount());
		Checklists.delete(read.id);
		assertEquals(1, Checklists.all().size());
	}

	@Test
	void templatesHaveTheirStepCounts() {
		assertEquals(6, Checklists.Template.NUCLEUS.steps());
		assertEquals("nucleus", Checklists.Template.NUCLEUS.id());
	}

	@Test
	void enchantmentsOfASword() {
		assertTrue(Enchants.hasData());
		assertEquals("SWORD", Enchants.typeOf("SWORD"));
		assertEquals("SHOVEL", Enchants.typeOf("spade"));
		assertEquals("FISHING_ROD", Enchants.typeOf("FISHING_ROD"));
		assertNull(Enchants.typeOf("ACCESSORY"));
		Enchants.Sheet sword = Enchants.sheet("SWORD");
		assertNotNull(sword);
		Enchants.Enchant critical = find(sword.single(), "critical");
		assertEquals(7, critical.max());
		assertEquals("VII", critical.roman());
		assertEquals("Critical", critical.name());
		Enchants.Enchant wise = find(sword.ultimates(), "ultimate_wise");
		assertEquals("Ultimate Wise", wise.name());
		assertEquals(5, wise.max());
		assertTrue(wise.ultimate());
		// Life Steal and Drain fit together; Mana Steal fits with neither.
		assertNotNull(findOrNull(sword.single(), "syphon"));
		assertNotNull(findOrNull(sword.single(), "life_steal"));
		assertEquals(List.of("life_steal", "syphon"), Enchants.conflictsOf("mana_steal"));
		assertEquals(List.of(), Enchants.conflictsOf("syphon"));
		assertEquals(List.of("mana_steal"), Enchants.excludes("syphon"));
		assertTrue(sword.choices().stream().anyMatch(choice -> choice.stream().anyMatch(e -> e.id().equals("thunderlord"))));
		assertNull(findOrNull(sword.single(), "thunderlord"));
	}

	@Test
	void highestLevelByShownName() {
		assertEquals(7, Enchants.maxLevel("Sharpness", null));
		assertEquals(7, Enchants.maxLevel("sharpness", "SWORD"));
		assertEquals(10, Enchants.maxLevel("Efficiency", "DRILL"));
		assertEquals(5, Enchants.maxLevel("Efficiency", "AXE"));
		assertEquals(5, Enchants.maxLevel("Drain", "SWORD"));
		// Enchantments nobody can get any more keep their old maximum.
		assertEquals(1, Enchants.maxLevel("Telekinesis", null));
		assertEquals(0, Enchants.maxLevel("Not An Enchantment", null));
		assertEquals(9, Enchants.level("IX"));
		assertEquals(10, Enchants.level("X"));
	}

	@Test
	void enchantmentsThatGrowOrNeedSilEx() {
		Enchants.Sheet drill = Enchants.sheet("DRILL");
		assertEquals(10, find(drill.single(), "efficiency").max());
		assertEquals("silex", find(drill.single(), "efficiency").note());
		assertEquals(10, find(drill.single(), "compact").max());
		assertEquals("grows", find(drill.single(), "compact").note());
		Enchants.Sheet chestplate = Enchants.sheet("CHESTPLATE");
		assertTrue(chestplate.choices().stream().anyMatch(choice -> choice.size() == 4 && choice.stream().anyMatch(e -> e.id().equals("protection"))));
		assertNull(Enchants.sheet("ACCESSORY"));
	}

	@Test
	void enchantmentNames() {
		assertEquals("Bane of Arthropods", Enchants.name("bane_of_arthropods"));
		assertEquals("Soul Eater", Enchants.name("ultimate_soul_eater"));
		assertEquals("One For All", Enchants.name("ultimate_one_for_all"));
		assertEquals("Prosecute", Enchants.name("PROSECUTE"));
		assertEquals("X", Enchants.roman(10));
	}

	private static Enchants.Enchant find(List<Enchants.Enchant> list, String id) {
		Enchants.Enchant enchant = findOrNull(list, id);
		assertNotNull(enchant, id);
		return enchant;
	}

	private static Enchants.Enchant findOrNull(List<Enchants.Enchant> list, String id) {
		for (Enchants.Enchant enchant : list) {
			if (enchant.id().equals(id)) {
				return enchant;
			}
		}
		return null;
	}
}
