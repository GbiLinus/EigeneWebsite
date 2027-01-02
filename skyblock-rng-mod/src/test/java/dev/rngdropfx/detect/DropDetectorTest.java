package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.rngdropfx.config.RngConfig;

class DropDetectorTest {
	/** Section sign, the legacy colour code prefix. */
	private static final String S = "§";

	private static DropEvent detect(String legacyLine) {
		return DropDetector.detect(StyledText.ofLegacy(legacyLine));
	}

	@AfterEach
	void resetConfig() {
		RngConfig config = RngConfig.get();
		config.minTier = "RARE";
		config.showGoodCatch = false;
		config.trophyFishMinRank = "GOLD";
		config.spawnEvents = true;
		config.categories.clear();
		config.ignoredItems.clear();
		config.shardMinRarity = "RARE";
	}

	@Test
	void charmedShard() {
		RngConfig.get().shardMinRarity = "COMMON";
		DropEvent event = detect(S + "b" + S + "lCHARM!" + S + "7 You charmed the " + S + "cGrove" + S + "7 and received " + S + "f1 Grove Shard" + S + "7!");
		assertNotNull(event);
		assertEquals(DropCategory.SHARDS, event.category());
		assertEquals("Grove Shard", event.itemName());
		assertEquals(DropTier.RARE, event.tier());
		assertEquals("CHARM!", event.headline());
		DropEvent two = detect("CHARM! You charmed the Grove and received 2 Grove Shards!");
		assertEquals("Grove Shard", two.itemName());
	}

	@Test
	void caughtShardOnlyForKnownShards() {
		RngConfig.get().shardMinRarity = "COMMON";
		assertEquals(DropCategory.SHARDS, detect("You caught a Grove Shard!").category());
		assertNull(detect("You caught a Prismarine Shard!"));
		// Player chat never counts.
		assertNull(detect("[MVP+] Steve: You caught a Grove Shard!"));
	}

	@Test
	void shardFromABoss() {
		DropEvent event = detect("RARE DROP! Revenant Shard (+120% ✯ Magic Find)");
		assertNotNull(event);
		assertEquals(DropCategory.SHARDS, event.category());
	}

	@Test
	void shardRarityAndCategoryApply() {
		RngConfig config = RngConfig.get();
		config.shardMinRarity = "LEGENDARY";
		assertNull(detect("CHARM! You charmed the Grove and received 1 Grove Shard!"));
		assertNotNull(DropDetector.detectUnfiltered(StyledText.ofLegacy("CHARM! You charmed the Grove and received 1 Grove Shard!")));
		config.categories.put(DropCategory.SHARDS.id(), false);
		config.shardMinRarity = "COMMON";
		assertNull(detect("CHARM! You charmed the Grove and received 1 Grove Shard!"));
	}

	@Test
	void plainRareDropWithMagicFind() {
		DropEvent event = detect(S + "6" + S + "lRARE DROP! " + S + "r" + S + "9Foul Flesh " + S + "r" + S + "b(+57% ✯ Magic Find)");
		assertNotNull(event);
		assertEquals(DropTier.RARE, event.tier());
		assertEquals(DropCategory.SLAYER_REVENANT, event.category());
		assertEquals("Foul Flesh", event.itemName());
		assertEquals(0x5555FF, event.itemColor());
		assertEquals("+57% ✯ Magic Find", event.bonus());
		assertEquals("RARE DROP!", event.headline());
	}

	@Test
	void knownItemRaisesTierAndSetsCategory() {
		DropEvent event = detect(S + "d" + S + "lCRAZY RARE DROP!  " + S + "r" + S + "7(" + S + "r" + S + "fJudgement Core" + S + "r"
				+ S + "7) " + S + "r" + S + "b(+245% ✯ Magic Find)");
		assertNotNull(event);
		assertEquals(DropTier.PRAY_RNGESUS, event.tier());
		assertEquals(DropCategory.SLAYER_VOIDGLOOM, event.category());
		assertEquals("Judgement Core", event.itemName());
		assertEquals(0xFFFFFF, event.itemColor());
		assertEquals("+245% ✯ Magic Find", event.bonus());
	}

	@Test
	void titleCaseAnnouncement() {
		DropEvent event = detect("Rare Drop! Tier Boost Core");
		assertNotNull(event);
		assertEquals(DropCategory.END, event.category());
		assertEquals(DropTier.CRAZY_RARE, event.tier());
	}

	@Test
	void tierWordsOfTheAnnouncement() {
		assertEquals(DropTier.VERY_RARE, detect("VERY RARE DROP! Some Unknown Thing").tier());
		assertEquals(DropTier.CRAZY_RARE, detect("CRAZY RARE DROP! Some Unknown Thing").tier());
		assertEquals(DropTier.PRAY_RNGESUS, detect("PRAY RNGESUS DROP! Some Unknown Thing").tier());
		assertEquals(DropTier.RNGESUS_INCARNATE, detect("RNGESUS INCARNATE DROP! Some Unknown Thing").tier());
		assertEquals(DropTier.RNGESUS_INCARNATE, detect("INSANE DROP! (Overflux Capacitor)").tier());
	}

	@Test
	void unknownItemOutsideKnownAreasIsGeneral() {
		DropEvent event = detect("RARE DROP! Enchanted Book");
		assertNotNull(event);
		assertEquals(DropCategory.GENERAL, event.category());
		assertEquals(DropTier.RARE, event.tier());
	}

	@Test
	void longestItemKeyWins() {
		assertEquals(DropTier.CRAZY_RARE, detect("RARE DROP! High Class Archfiend Dice").tier());
		assertEquals(DropTier.VERY_RARE, detect("RARE DROP! Archfiend Dice").tier());
	}

	@Test
	void theSpiritSceptreNeverDrops() {
		// It is crafted from Spirit Wings; no chest or mob drops it.
		assertNull(detect("RARE REWARD! Spirit Sceptre"));
		assertNull(detect("CRAZY RARE DROP! (Spirit Sceptre)"));
		assertNotNull(detect("RARE REWARD! Spirit Wing"));
		assertTrue(ItemDatabase.isNeverDropped("§6Spirit Sceptre"));
	}

	@Test
	void scorpiusBooksDropWhereTheTrialPutThem() {
		// After the Trial of Scorpius (December 2026) the Darker Auction books drop from these bosses.
		assertEquals(DropCategory.SLAYER_VOIDGLOOM, detect("CRAZY RARE DROP! (Big Brain III)").category());
		assertEquals(DropCategory.SLAYER_INFERNO, detect("CRAZY RARE DROP! (Sharpness VII)").category());
		assertEquals(DropCategory.DUNGEONS, detect("RARE REWARD! Enchanted Book (Giant Killer VII)").category());
		assertEquals(DropCategory.CRIMSON_ISLE, detect("RARE DROP! (Vicious III)").category());
		assertEquals(DropCategory.CRIMSON_ISLE, detect("RARE DROP! (Counter-Strike V)").category());
		assertEquals(DropCategory.END, detect("RARE DROP! (Protection VII)").category());
	}

	@Test
	void wolfSlayerTierFive() {
		DropEvent nucleus = detect("RARE DROP! Plasma Nucleus");
		assertEquals(DropCategory.SLAYER_SVEN, nucleus.category());
		assertEquals(DropTier.RNGESUS_INCARNATE, nucleus.tier());
		assertEquals(DropCategory.SLAYER_SVEN, detect("RARE DROP! Soul of the Omega").category());
	}

	@Test
	void petDropUsesRarityColour() {
		DropEvent legendary = detect(S + "6" + S + "lPET DROP! " + S + "r" + S + "6Baby Yeti " + S + "r" + S + "b(+300% ✯ Magic Find)");
		assertNotNull(legendary);
		assertEquals(DropCategory.PETS, legendary.category());
		assertEquals(DropTier.PRAY_RNGESUS, legendary.tier());

		DropEvent rare = detect(S + "6" + S + "lPET DROP! " + S + "r" + S + "9Some Pet");
		assertNotNull(rare);
		assertEquals(DropTier.VERY_RARE, rare.tier());
	}

	@Test
	void scathaPetDropKeepsItsRarity() {
		// White: the Common pet, the only one the Scatha drops now; the others are the upgraded pets' colours.
		String[] colours = {"f", "9", "5", "6"};
		ScathaPet.Rarity[] rarities = ScathaPet.Rarity.values();
		for (int i = 0; i < colours.length; i++) {
			DropEvent event = detect(S + "6" + S + "lPET DROP! " + S + "r" + S + colours[i] + "Scatha " + S + "r" + S + "b(+284% ✯ Magic Find)");
			assertNotNull(event);
			assertEquals(DropCategory.PETS, event.category());
			assertEquals(true, ScathaPet.isScatha(event.itemName()), event.itemName());
			assertEquals(rarities[i], ScathaPet.rarity(event));
		}
	}

	@Test
	void treasureCatches() {
		assertNull(detect(S + "6" + S + "lGOOD CATCH! " + S + "r" + S + "bYou found a " + S + "r" + S + "aFish Bait" + S + "r" + S + "b."));

		DropEvent outstanding = detect(S + "5" + S + "lOUTSTANDING CATCH! " + S + "r" + S + "bYou found a " + S + "r" + S
				+ "6Lucky Clover Core" + S + "r" + S + "b.");
		assertNotNull(outstanding);
		assertEquals(DropCategory.FISHING, outstanding.category());
		assertEquals(DropTier.CRAZY_RARE, outstanding.tier());
		assertEquals("Lucky Clover Core", outstanding.itemName());
		assertEquals(0xFFAA00, outstanding.itemColor());

		RngConfig.get().showGoodCatch = true;
		DropEvent good = detect("GOOD CATCH! You found a Fish Bait.");
		assertNotNull(good);
		assertEquals("Fish Bait", good.itemName());
	}

	@Test
	void trophyFish() {
		DropEvent diamond = detect(S + "6" + S + "lTROPHY FISH! " + S + "r" + S + "bYou caught a " + S + "r" + S + "5Golden Fish" + S + "r "
				+ S + "r" + S + "l" + S + "r" + S + "bDIAMOND" + S + "r" + S + "b.");
		assertNotNull(diamond);
		assertEquals(DropCategory.TROPHY_FISHING, diamond.category());
		assertEquals(DropTier.PRAY_RNGESUS, diamond.tier());
		assertEquals("Golden Fish DIAMOND", diamond.itemName());
		assertEquals(0xAA00AA, diamond.itemColor());

		assertNull(detect("TROPHY FISH! You caught a Sulphur Skitter BRONZE."));
		RngConfig.get().trophyFishMinRank = "BRONZE";
		assertNotNull(detect("TROPHY FISH! You caught a Sulphur Skitter BRONZE."));
	}

	@Test
	void gardenCrop() {
		DropEvent event = detect(S + "6" + S + "lRARE CROP! " + S + "r" + S + "fCropie " + S + "r" + S + "b(Armor Set Bonus)");
		assertNotNull(event);
		assertEquals(DropCategory.GARDEN, event.category());
		assertEquals("Cropie", event.itemName());
		assertEquals("Armor Set Bonus", event.bonus());
	}

	@Test
	void playerChatNeverTriggers() {
		assertNull(detect("[MVP+] Steve: RARE DROP! Necron's Handle"));
		assertNull(detect("Party > [VIP] Bob: CRAZY RARE DROP! Necron's Handle"));
		assertNull(detect("Guild > Alex: INSANE DROP! Judgement Core"));
		assertNull(detect("[MVP+] Steve: A special Zealot has spawned nearby!"));
		assertNull(detect("Steve: Uh oh! You dug out a Minos Inquisitor!"));
		assertNull(detect("you got a drop! nice"));
	}

	@Test
	void rareSpawns() {
		DropEvent zealot = detect("A special Zealot has spawned nearby!");
		assertNotNull(zealot);
		assertEquals(DropCategory.END, zealot.category());
		assertEquals("Special Zealot", zealot.itemName());

		DropEvent inquisitor = detect(S + "c" + S + "lUh oh! " + S + "r" + S + "eYou dug out a " + S + "r" + S + "2Minos Inquisitor" + S + "r" + S + "e!");
		assertNotNull(inquisitor);
		assertEquals(DropCategory.DIANA, inquisitor.category());
		assertEquals(DropTier.PRAY_RNGESUS, inquisitor.tier());
		assertEquals("Minos Inquisitor", inquisitor.itemName());
		assertEquals(0x00AA00, inquisitor.itemColor());

		DropEvent jawbus = detect("You have angered a legendary creature... Lord Jawbus has arrived from the depths!");
		assertNotNull(jawbus);
		assertEquals(DropCategory.FISHING, jawbus.category());
		assertEquals(DropTier.PRAY_RNGESUS, jawbus.tier());

		// The Wiki Tiki's catch line names it after the verb: it starts the Tiki Tiki song.
		DropEvent tiki = detect(S + "aThe water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! You shall pay the price.");
		assertNotNull(tiki);
		assertEquals("RARE SPAWN!", tiki.headline());
		assertEquals("Wiki Tiki", tiki.itemName());
		assertEquals(DropCategory.FISHING, tiki.category());

		RngConfig.get().spawnEvents = false;
		assertNull(detect("A special Zealot has spawned nearby!"));
	}

	@Test
	void ordinaryLinesAreIgnored() {
		assertNull(detect("You found a chest"));
		assertNull(detect("Welcome to Hypixel SkyBlock!"));
		assertNull(detect(""));
		assertNull(detect("SLAYER QUEST COMPLETE!"));
	}

	@Test
	void filtersFromTheConfig() {
		RngConfig.get().minTier = "CRAZY_RARE";
		assertNull(detect("RARE DROP! Foul Flesh"));
		assertNotNull(detect("RARE DROP! Warden Heart"));
		RngConfig.get().minTier = "RARE";

		RngConfig.get().categories.put("garden", false);
		assertNull(detect("RARE CROP! Cropie"));
		RngConfig.get().categories.put("garden", true);

		RngConfig.get().ignoredItems.add("foul flesh");
		assertNull(detect("RARE DROP! Foul Flesh"));
	}

	@Test
	void rewardLineFindsKnownItemInside() {
		DropEvent event = detect("RARE REWARD! Steve found a Necron's Handle in their Obsidian Chest!");
		assertNotNull(event);
		assertEquals(DropCategory.DUNGEONS, event.category());
		assertEquals(DropTier.RNGESUS_INCARNATE, event.tier());
		assertEquals("Necron's Handle", event.itemName());
	}

	@Test
	void rewardLineKeepsTheItemColourAndAcceptsRanks() {
		DropEvent event = detect(S + "6" + S + "lRARE REWARD! " + S + "b[MVP" + S + "c+" + S + "b] Steve " + S + "ffound a "
				+ S + "5Implosion " + S + "fin their " + S + "8Bedrock Chest" + S + "f!");
		assertNotNull(event);
		assertEquals("Implosion", event.itemName());
		assertEquals(0xAA00AA, event.itemColor());
		assertEquals(DropCategory.DUNGEONS, event.category());
	}

	@Test
	void styledTextTrimsAndKeepsColours() {
		StyledText text = StyledText.ofLegacy("   " + S + "aGreen " + S + "cRed  ");
		assertEquals("Green Red", text.text());
		assertEquals(0x55FF55, text.colorAt(0));
		assertEquals(0xFF5555, text.colorAt(6));
		assertEquals(0xFF5555, text.colorAt(5));
	}

	@Test
	void tierParser() {
		assertEquals(DropTier.PRAY_RNGESUS, DropTier.parse("pray rngesus", null));
		assertEquals(DropTier.RNGESUS_INCARNATE, DropTier.parse("5", null));
		assertEquals(DropTier.VERY_RARE, DropTier.parse("very-rare", null));
		assertNull(DropTier.parse("nonsense", null));
		assertEquals(DropCategory.SLAYER_VOIDGLOOM, DropCategory.parse("slayer_voidgloom", null));
	}

	@Test
	void noMinimumTierHidesAPet() {
		RngConfig config = RngConfig.get();
		String before = config.minTier;
		config.minTier = "RNGESUS_INCARNATE";
		try {
			DropEvent scatha = detect(S + "6" + S + "lPET DROP! " + S + "r" + S + "fScatha " + S + "r" + S + "b(+284% ✯ Magic Find)");
			assertNotNull(scatha);
			// Common and white, but still a drop of less than 1 %.
			assertEquals(DropTier.VERY_RARE, scatha.tier());
			assertNotNull(detect("PET DROP! Some Pet"));
			assertNull(detect("RARE DROP! Foul Flesh"));
		} finally {
			config.minTier = before;
		}
	}
}
