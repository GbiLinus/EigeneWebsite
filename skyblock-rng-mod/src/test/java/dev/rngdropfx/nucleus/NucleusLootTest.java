package dev.rngdropfx.nucleus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.rngdropfx.detect.StyledText;

class NucleusLootTest {
	@AfterEach
	void reset() {
		NucleusLoot.reset();
	}

	private static NucleusReward parse(String legacy) {
		return NucleusLoot.parseReward(StyledText.ofLegacy(legacy));
	}

	@Test
	void countsInEveryForm() {
		NucleusReward leading = parse("§a2x §5Treasurite");
		assertEquals("Treasurite", leading.name());
		assertEquals(2, leading.count());

		NucleusReward trailing = parse("§9Bob-omb §8x20");
		assertEquals("Bob-omb", trailing.name());
		assertEquals(20, trailing.count());

		NucleusReward powder = parse("§dGemstone Powder §84,325");
		assertEquals("Gemstone Powder", powder.name());
		assertEquals(4325, powder.count());

		NucleusReward pick = parse("§5Pickonimbus 2000");
		assertEquals("Pickonimbus 2000", pick.name());
		assertEquals(1, pick.count());
		assertEquals(0xAA00AA, pick.color());
	}

	@Test
	void jackpotsLandInTheMiddle() {
		assertTrue(parse("§6Divan's Alloy").isJackpot());
		assertTrue(parse("§6Jade Dye").isJackpot());
		assertTrue(parse("§5Quick Claw").isJackpot());
		assertFalse(parse("§aFlawed Ruby Gemstone §8x40").isJackpot());
	}

	@Test
	void theDyeIsTheBiggestJackpot() {
		assertEquals(3, NucleusLoot.jackpotRank(parse("§6Jade Dye")));
		assertEquals(2, NucleusLoot.jackpotRank(parse("§6Divan's Alloy")));
		assertEquals(1, NucleusLoot.jackpotRank(parse("§5Quick Claw")));
		assertEquals(0, NucleusLoot.jackpotRank(parse("§5Flawless Ruby Gemstone")));
		assertEquals(0, NucleusLoot.jackpotRank(null));
	}

	@Test
	void ringsFollowTheDropChances() {
		assertEquals(0, NucleusLoot.ring("Quick Claw", 1, 0xAA00AA));
		// Worth millions.
		assertEquals(1, NucleusLoot.ring("Flawless Jasper Gemstone", 1, 0xAA00AA));
		assertEquals(1, NucleusLoot.ring("Jaderald", 1, 0xAA00AA));
		assertEquals(1, NucleusLoot.ring("Precious Pearl", 1, 0xAA00AA));
		assertEquals(1, NucleusLoot.ring("Gemstone Mixture", 1, 0x5555FF));
		assertEquals(1, NucleusLoot.ring("Treasurite", 10, 0xAA00AA));
		assertEquals(2, NucleusLoot.ring("Treasurite", 5, 0xAA00AA));
		assertEquals(2, NucleusLoot.ring("Claw Fossil", 1, 0xFFAA00));
		assertEquals(2, NucleusLoot.ring("Divan Fragment", 1, 0xAA00AA));
		// Every bundle has a Fine gemstone of each kind.
		assertEquals(3, NucleusLoot.ring("Fine Jasper Gemstone", 1, 0x5555FF));
		assertEquals(3, NucleusLoot.ring("Fine Ruby Gemstone", 1, 0x5555FF));
		assertEquals(3, NucleusLoot.ring("Helix Fossil", 1, 0xFFAA00));
		assertEquals(3, NucleusLoot.ring("Enchanted Book (Lapidary I)", 1, 0x5555FF));
		assertEquals(4, NucleusLoot.ring("Enchanted Book (Fortune IV)", 1, 0x5555FF));
		// Flawed gemstones by how many: 40 or 6, and those of the Jasper are worth more.
		assertEquals(3, NucleusLoot.ring("Flawed Amber Gemstone", 40, 0x55FF55));
		assertEquals(4, NucleusLoot.ring("Flawed Amber Gemstone", 24, 0x55FF55));
		assertEquals(3, NucleusLoot.ring("Flawed Jasper Gemstone", 24, 0x55FF55));
		assertEquals(4, NucleusLoot.ring("Flawed Jasper Gemstone", 6, 0x55FF55));
		// Three Wishing Compasses are worth a few coins, a crystal and powder none.
		assertEquals(4, NucleusLoot.ring("Wishing Compass", 3, 0x55FF55));
		assertEquals(4, NucleusLoot.ring("Ruby Crystal", 1, 0xFFAA00));
		assertEquals(4, NucleusLoot.ring("Gemstone Powder", 4325, 0xFF55FF));
		// Unknown things by their colour in chat.
		assertEquals(1, NucleusLoot.ring("Some New Thing", 1, 0xFFAA00));
		assertEquals(4, NucleusLoot.ring("Some New Thing", 1, 0xFFFFFF));
	}

	@Test
	void collectsAWholeBundle() {
		String bar = "§5▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬";
		assertFalse(NucleusLoot.onMessage(StyledText.ofLegacy(bar)));
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy("  §5§lCRYSTAL NUCLEUS LOOT BUNDLE")));
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy("  §a§lREWARDS")));
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy("    §6Divan's Alloy")));
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy("    §9Fine Ruby Gemstone")));
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy("    §dGemstone Powder §83,000")));
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy(bar)));
		List<NucleusReward> rewards = NucleusLoot.takeFinished();
		assertEquals(3, rewards.size());
		assertTrue(rewards.get(0).isJackpot());
		assertEquals(3000, rewards.get(2).count());
		assertTrue(NucleusLoot.takeFinished().isEmpty());
		// The closing line after the bar is not part of a new bundle.
		assertFalse(NucleusLoot.onMessage(StyledText.ofLegacy("§ePick it up near the Nucleus Vault!")));
	}

	@Test
	void collectsABundleSentAsOneMessage() {
		String message = "§5▬▬▬▬▬▬▬▬▬▬\n  §5§lCRYSTAL NUCLEUS LOOT BUNDLE\n  §a§lREWARDS\n    §5Jaderald\n    §a2x §5Treasurite\n§5▬▬▬▬▬▬▬▬▬▬\n  §ePick it up near the Nucleus Vault!";
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy(message)));
		List<NucleusReward> rewards = NucleusLoot.takeFinished();
		assertEquals(2, rewards.size());
		assertEquals("Jaderald", rewards.get(0).name());
		assertEquals(2, rewards.get(1).count());
	}

	@Test
	void playerChatEndsTheBundle() {
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy("CRYSTAL NUCLEUS LOOT BUNDLE")));
		assertTrue(NucleusLoot.onMessage(StyledText.ofLegacy("§6Divan's Alloy")));
		assertFalse(NucleusLoot.onMessage(StyledText.ofLegacy("[MVP+] Steve: nice")));
		assertEquals(1, NucleusLoot.takeFinished().size());
	}

	@Test
	void linesWithoutLettersAreNoRewards() {
		assertNull(parse("§8 12,345 "));
		assertNull(parse("   "));
	}

	@Test
	void demoBundleHasOneJackpotAtMost() {
		assertEquals(0, NucleusDemo.rewards(null).stream().filter(NucleusReward::isJackpot).count());
		assertEquals(1, NucleusDemo.rewards("Divan's Alloy").stream().filter(NucleusReward::isJackpot).count());
		assertEquals(1, NucleusDemo.rewards("Jade Dye").stream().filter(NucleusReward::isJackpot).count());
	}

	@Test
	void slotsFollowTheWorth() {
		NucleusReward compass = new NucleusReward("Wishing Compass", 3, 0x55FF55, 4);
		assertEquals(4, NucleusLoot.ringByWorth(compass, 0L), "without a price the known ring counts");
		assertEquals(4, NucleusLoot.ringByWorth(compass, 36L));
		assertEquals(3, NucleusLoot.ringByWorth(compass, 15_000L));
		assertEquals(2, NucleusLoot.ringByWorth(compass, 499_999L));
		assertEquals(1, NucleusLoot.ringByWorth(compass, 500_000_000L), "only the named three are a jackpot");
		NucleusReward claw = new NucleusReward("Quick Claw", 1, 0xAA00AA, 0);
		assertEquals(0, NucleusLoot.ringByWorth(claw, 10L), "a jackpot stays one");
		assertEquals(2, compass.inRing(2).ring());
		for (int ring = 2; ring < NucleusLoot.RINGS; ring++) {
			assertTrue(NucleusLoot.worthOf(ring) < NucleusLoot.worthOf(ring - 1));
		}
	}
}
