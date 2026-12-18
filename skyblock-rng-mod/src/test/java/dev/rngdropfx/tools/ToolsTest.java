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
		Checklists.Checklist drill = Checklists.create(Checklists.Template.DRILL, key -> "<" + key + ">");
		assertNotNull(drill);
		assertEquals("<rngdropfx.checklist.template.drill>", drill.title);
		assertEquals(11, drill.steps.size());
		assertEquals("<rngdropfx.checklist.drill.1>", drill.steps.get(0).text);
		Checklists.toggle(drill.id, 0);
		Checklists.toggle(drill.id, 3);
		assertTrue(Checklists.addStep(drill.id, "  Polarvoid Book  "));
		assertFalse(Checklists.addStep(drill.id, "   "));
		Checklists.removeStep(drill.id, 1);
		Checklists.rename(drill.id, "Divan's Drill");
		Checklists.Checklist empty = Checklists.create(Checklists.Template.EMPTY, key -> key);
		assertEquals(0, empty.steps.size());

		// Read back from the file.
		Checklists.useFile(dir.resolve("lists.json"));
		List<Checklists.Checklist> lists = Checklists.all();
		assertEquals(2, lists.size());
		Checklists.Checklist read = lists.get(1);
		assertEquals("Divan's Drill", read.title);
		assertEquals(11, read.steps.size());
		assertEquals("Polarvoid Book", read.steps.get(10).text);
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
		// Syphon, Life Steal and Mana Steal exclude each other.
		assertTrue(sword.choices().stream().anyMatch(choice -> choice.stream().anyMatch(e -> e.id().equals("syphon"))));
		assertNull(findOrNull(sword.single(), "syphon"));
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
