package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropTier;

class ShardsTest {
	@Test
	void everyShardOfTheWiki() {
		assertEquals(327, Shards.all().size());
		for (Shards.Shard shard : Shards.all()) {
			assertTrue(shard.name().endsWith(" Shard"), shard.name());
			assertFalse(shard.id().isEmpty(), shard.name());
		}
	}

	@Test
	void namesInEveryForm() {
		Shards.Shard grove = Shards.find("Grove Shard");
		assertNotNull(grove);
		assertEquals(Shards.Rarity.COMMON, grove.rarity());
		assertEquals(Shards.Skill.GLOBAL, grove.skill());
		assertEquals("Nature Elemental", grove.attribute());
		assertEquals(grove, Shards.find("2 Grove Shards"));
		assertEquals(grove, Shards.find("§9Grove Shard"));
		assertNull(Shards.find("Grove"));
		assertNull(Shards.find("Baby Yeti"));
		assertNull(Shards.find("Prismarine Shard"));
		assertNull(Shards.find(null));
		// New with the Tier V Wolf Slayer (December 2026).
		assertEquals(Shards.Rarity.LEGENDARY, Shards.find("Packmaster Shard").rarity());
	}

	@Test
	void statFilters() {
		Shards.Shard demonlord = Shards.find("Inferno Demonlord Shard");
		assertTrue(Shards.Filter.ATTACK_SPEED.matches(demonlord), demonlord.stats().toString());
		int magicFind = 0;
		for (Shards.Shard shard : Shards.all()) {
			if (Shards.Filter.MAGIC_FIND.matches(shard)) {
				magicFind++;
				assertTrue(shard.stats().contains("magic find"));
			}
		}
		assertTrue(magicFind >= 18, "magic find shards: " + magicFind);
		// A shard without a stat of the groups counts as "other".
		Shards.Shard packmaster = Shards.find("Packmaster Shard");
		assertTrue(Shards.Filter.OTHER.matches(packmaster));
		assertFalse(Shards.Filter.OTHER.matches(Shards.find("Grove Shard")));
		assertTrue(Shards.Filter.FORTUNE.matches(Shards.all().stream().filter(s -> s.stats().contains("farming fortune")).findFirst().orElseThrow()));
	}

	@Test
	void onlyTheRarityDecides() {
		RngConfig config = new RngConfig();
		Shards.Shard grove = Shards.find("Grove Shard");
		// Common shards are below the default rarity.
		assertFalse(Shards.wanted(config, grove));
		config.shardMinRarity = "COMMON";
		assertTrue(Shards.wanted(config, grove));
		assertTrue(Shards.wanted(config, null));
	}

	@Test
	void shardAnimationsAreOffOnceThenThePlayerDecides() {
		RngConfig config = new RngConfig();
		config.repairValues();
		assertFalse(config.isCategoryEnabled(dev.rngdropfx.detect.DropCategory.SHARDS));
		assertTrue(config.shardsLookupOnly);
		config.categories.put(dev.rngdropfx.detect.DropCategory.SHARDS.id(), true);
		config.repairValues();
		assertTrue(config.isCategoryEnabled(dev.rngdropfx.detect.DropCategory.SHARDS));
	}

	@Test
	void everyShardCanBeLookedUp() {
		Shards.Shard grove = Shards.find("Grove Shard");
		assertEquals("Grants +2–20 Health", grove.effect());
		assertEquals(1, grove.sources().size());
		assertTrue(grove.sources().get(0).startsWith("Fusing"));
		int withEffect = 0;
		for (Shards.Shard shard : Shards.all()) {
			if (!shard.effect().isEmpty()) {
				withEffect++;
				assertFalse(shard.effect().contains("{{") || shard.effect().contains("[["), shard.name());
			}
			for (String source : shard.sources()) {
				assertFalse(source.contains("{{") || source.contains("[[") || source.contains("'''"), shard.name() + ": " + source);
			}
		}
		assertTrue(withEffect >= 320, "shards with an effect: " + withEffect);
	}

	@Test
	void searchMatchesEveryWord() {
		Shards.Shard grove = Shards.find("Grove Shard");
		assertTrue(grove.matches(""));
		assertTrue(grove.matches("grove"));
		assertTrue(grove.matches("HEALTH forest"));
		assertTrue(grove.matches("elemental"));
		assertFalse(grove.matches("grove magic"));
	}

	@Test
	void rarityGivesTheTier() {
		assertEquals(DropTier.RARE, Shards.Rarity.COMMON.tier());
		assertEquals(DropTier.PRAY_RNGESUS, Shards.Rarity.LEGENDARY.tier());
	}

	@Test
	void shardsAreHeads() {
		SkyblockItem grove = HeadIcons.find("Grove Shard");
		assertNotNull(grove);
		assertEquals("ATTRIBUTE_SHARD_NATURE_ELEMENTAL", grove.id());
		assertFalse(HeadIcons.skinHash(grove.skin()).isEmpty());
	}
}
