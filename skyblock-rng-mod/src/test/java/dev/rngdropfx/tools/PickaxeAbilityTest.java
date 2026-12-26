package dev.rngdropfx.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** The bar says what the game says, and shows only while you mine. */
class PickaxeAbilityTest {
	private static final long START = 1_800_000_000_000L;
	private static final List<String> DRILL = List.of("Damage: +85", "Mining Speed: +1,600", "", "Ability: Mining Speed Boost  RIGHT CLICK",
			"Grants +300% Mining Speed for", "20s.", "Cooldown: 120s", "", "LEGENDARY DRILL");
	private final PickaxeAbility ability = new PickaxeAbility();

	@Test
	void whatTheToolSays() {
		assertEquals(new PickaxeAbility.Lore("Mining Speed Boost", 120_000L, 20_000L), PickaxeAbility.lore(DRILL));
		assertEquals(new PickaxeAbility.Lore("Pickobulus", 50_000L, 0L), PickaxeAbility.lore(List.of("Ability: Pickobulus  RIGHT CLICK",
				"Throw your pickaxe to create an", "explosion mining all ores in a 3 block", "radius.", "Cooldown: 50s")));
		assertNull(PickaxeAbility.lore(List.of("Ability: Instant Transmission  RIGHT CLICK", "Teleport 8 blocks ahead", "Cooldown: 1s")));
		assertNull(PickaxeAbility.lore(List.of("Mining Speed: +100")));
	}

	@Test
	void itRunsLoadsAndIsReady() {
		assertNull(ability.state(START), "nothing known yet");
		ability.onTool(PickaxeAbility.lore(DRILL));
		assertTrue(ability.state(START).ready());
		ability.onChat("You used your Mining Speed Boost Pickaxe Ability!", START);
		PickaxeAbility.State state = ability.state(START + 5_000L);
		assertTrue(state.active());
		assertEquals(15_000L, state.remaining());
		assertEquals(0.75F, state.progress(), 0.001F);
		ability.onChat("Your Mining Speed Boost has expired!", START + 20_000L);
		state = ability.state(START + 30_000L);
		assertFalse(state.active() || state.ready());
		assertEquals(90_000L, state.remaining());
		assertEquals(0.25F, state.progress(), 0.001F);
		// Perks make it faster: the game says when, and next time the bar knows.
		ability.onChat("Mining Speed Boost is now available!", START + 100_000L);
		assertTrue(ability.state(START + 100_000L).ready());
		ability.onChat("You used your Mining Speed Boost Pickaxe Ability!", START + 200_000L);
		assertEquals(70_000L, ability.state(START + 230_000L).remaining());
		ability.onChat("Your pickaxe ability is on cooldown for 40s.", START + 230_000L);
		assertEquals(40_000L, ability.state(START + 230_000L).remaining());
		ability.onChat("Bazaar Flipper is now available!", START + 231_000L);
		assertFalse(ability.state(START + 231_000L).ready(), "something else");
	}

	@Test
	void theTabListCorrectsIt() {
		List<String> tab = List.of("Area: Dwarven Mines", "Pickaxe Ability:", " Pickobulus: 37s", "Powders:");
		ability.onTab(tab, START);
		assertEquals("Pickobulus", ability.state(START).name());
		assertEquals(37_000L, ability.state(START).remaining());
		assertEquals(23 / 60.0F, ability.state(START).progress(), 0.001F);
		ability.onTab(List.of("Pickaxe Ability:", " Pickobulus: Available"), START + 20_000L);
		assertTrue(ability.state(START + 20_000L).ready());
		ability.onChat("You used your Pickobulus Pickaxe Ability!", START + 30_000L);
		ability.onTab(List.of("Pickaxe Ability:", " Pickobulus: Available"), START + 31_000L);
		assertFalse(ability.state(START + 31_000L).ready(), "the tab list is a moment late");
		ability.onTab(List.of("Pickaxe Ability:", " Pickobulus: 42s"), START + 36_000L);
		assertEquals(42_000L, ability.state(START + 36_000L).remaining());
		ability.onTab(List.of("Pickaxe Ability:", "Powders:", " Mithril: 12,345"), START + 40_000L);
		assertEquals("Pickobulus", ability.state(START + 40_000L).name());
	}

	@Test
	void aMineshaftMakesItReady() {
		ability.onArea("area: dwarven mines", START);
		ability.onChat("You used your Pickobulus Pickaxe Ability!", START);
		assertFalse(ability.state(START + 1_000L).ready());
		ability.onArea("area: mineshaft", START + 2_000L);
		assertTrue(ability.state(START + 2_000L).ready());
	}

	@Test
	void onlyWhileYouMine() {
		assertFalse(ability.mining(30_000L, START));
		ability.dig(START);
		ability.dig(START + 5_000L);
		assertFalse(ability.mining(30_000L, START + 5_000L), "one block on the way is no mining");
		long now = START + 10_000L;
		for (int i = 0; i < 20; i++) {
			ability.dig(now += 50L);
		}
		assertTrue(ability.mining(30_000L, now));
		assertTrue(ability.mining(30_000L, now + 29_000L));
		assertFalse(ability.mining(30_000L, now + 31_000L));
		ability.dig(now + 40_000L);
		assertFalse(ability.mining(30_000L, now + 40_000L));
	}
}
