package dev.rngdropfx.detect;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.config.RngConfig;

/**
 * Turns a Hypixel chat line into a {@link DropEvent}, or {@code null} if the line is no RNG event.
 *
 * <p>The patterns are deliberately loose: Hypixel changes wording now and then, so instead of
 * exact strings the detector looks for an announcement at the very start of a server line
 * ("RARE DROP!", "CRAZY RARE DROP!", "PET DROP!", "GREAT CATCH!", "RARE CROP!", ...),
 * reads the rarity from the words of that announcement and the item from the rest.
 * Player chat can never match, because it always starts with a name, a rank or a channel.
 */
public final class DropDetector {
	/** Up to four words, then DROP, REWARD, CATCH or CROP, then "!". */
	private static final Pattern ANNOUNCEMENT = Pattern.compile(
			"^(?<prefix>(?:[A-Za-z']+ ){0,4}(?:DROP|REWARD|CATCH|CROP))! *(?<rest>.*)$",
			Pattern.CASE_INSENSITIVE);

	private static final Pattern TROPHY_FISH = Pattern.compile(
			"^TROPHY FISH! *You caught (?:an? )?(?<fish>.+?) (?<rank>BRONZE|SILVER|GOLD|DIAMOND)\\.?$",
			Pattern.CASE_INSENSITIVE);

	/** Bonus text in brackets at the end, e.g. "(+245% ✯ Magic Find)". */
	private static final Pattern BONUS = Pattern.compile(
			"\\s*\\((?<bonus>[^()]*(?:Magic Find|Pet Luck|Fortune|Luck|Bonus)[^()]*)\\)\\s*$",
			Pattern.CASE_INSENSITIVE);

	/** "You found a ...", "You dug out a ..." and similar. */
	private static final Pattern YOU_GOT = Pattern.compile(
			"^you\\s+(?:found|dug out|caught|got|received|fished up|uncovered|looted|obtained|discovered)\\s+(?:an?\\s+|the\\s+|some\\s+)?(?<item>.+?)[.!]*$",
			Pattern.CASE_INSENSITIVE);

	/** A dungeon chest: "RARE REWARD! [MVP+] Steve found a Necron's Handle in their Bedrock Chest!". */
	private static final Pattern FOUND_IN_CHEST = Pattern.compile(
			"^(?:.+?\\s+)?found\\s+(?:an?\\s+|the\\s+)?(?<item>.+?)\\s+in\\s+(?:their|your|his|her|the)\\s+.*?Chest[.!]*$",
			Pattern.CASE_INSENSITIVE);

	/** Charming a mob: "CHARM! You charmed the Grove and received 1 Grove Shard!" (the wiki's game message). */
	private static final Pattern CHARM = Pattern.compile(
			"^CHARM!\\s*You charmed the (?<mob>.+?) and received (?:(?<count>[\\d,]+)x?\\s+)?(?<item>.+? Shards?)[.!]*$",
			Pattern.CASE_INSENSITIVE);

	/**
	 * Other shard lines ("You caught a Grove Shard!", "You received 2 Grove Shards"): only for names on the
	 * shard list, so a Prismarine Shard or a trade never counts.
	 */
	private static final Pattern SHARD_LINE = Pattern.compile(
			"^(?:\\+\\s*)?you\\s+(?:caught|captured|received|obtained|found|got|trapped|hunted)\\s+(?:an?\\s+|x?[\\d,]+x?\\s+)?(?<item>[A-Za-z' -]+? Shards?)\\b.*$",
			Pattern.CASE_INSENSITIVE);

	private static final Pattern SPECIAL_ZEALOT = Pattern.compile(
			"\\bA special Zealot has spawned nearby\\b", Pattern.CASE_INSENSITIVE);

	private static final Pattern INQUISITOR = Pattern.compile(
			"\\bdug out an? (?<item>(?:[A-Za-z]+ )?Minos Inquisitor)\\b", Pattern.CASE_INSENSITIVE);

	private static final Pattern VANQUISHER = Pattern.compile(
			"\\bVanquisher\\b.*\\b(?:spawning|spawned|spawns|appeared|appears)\\b", Pattern.CASE_INSENSITIVE);

	private static final Pattern GOBLIN = Pattern.compile(
			"\\b(?<item>Golden Goblin|Diamond Goblin)\\b.*\\b(?:spawned|appeared|appears|is nearby|has spawned)\\b",
			Pattern.CASE_INSENSITIVE);

	private DropDetector() {
	}

	/**
	 * Checks one chat line.
	 *
	 * @param styled the line with colours
	 * @return the event, or {@code null} if the line is no RNG event or is filtered out by the config
	 */
	public static DropEvent detect(StyledText styled) {
		DropEvent event = detectUnfiltered(styled);
		return event != null && passesFilters(event, RngConfig.get()) ? event : null;
	}

	/** Like {@link #detect}, without the settings that leave drops out (tier, areas, ignored items). */
	public static DropEvent detectUnfiltered(StyledText styled) {
		String text = styled.text();
		if (text.isEmpty() || text.length() > 300) {
			return null;
		}
		RngConfig config = RngConfig.get();

		DropEvent event = matchCustom(styled, config);
		if (event == null) {
			event = matchTrophyFish(styled, config);
		}
		if (event == null) {
			event = matchAnnouncement(styled, config);
		}
		if (event == null) {
			event = matchShard(styled);
		}
		if (event == null && config.spawnEvents) {
			event = matchSpawn(styled);
		}
		return event;
	}

	/** True if the settings let this event through: minimum tier, area switches and ignored items. */
	public static boolean accepts(DropEvent event) {
		return passesFilters(event, RngConfig.get());
	}

	private static boolean passesFilters(DropEvent event, RngConfig config) {
		// Most pets drop at Common rarity since SkyBlock 0.28, and yet each is a big find: no minimum tier hides one.
		if (event.category() != DropCategory.PETS && !event.tier().atLeast(config.minTierValue())) {
			return false;
		}
		if (!config.isCategoryEnabled(event.category())) {
			return false;
		}
		if (event.category() == DropCategory.SHARDS && !dev.rngdropfx.items.Shards.wanted(config, dev.rngdropfx.items.Shards.find(event.itemName()))) {
			return false;
		}
		String lowerItem = event.itemName().toLowerCase(Locale.ROOT);
		for (String ignored : config.ignoredItems) {
			if (!ignored.isBlank() && lowerItem.contains(ignored.toLowerCase(Locale.ROOT).trim())) {
				return false;
			}
		}
		return true;
	}

	// ----- Custom triggers from the config -----

	private static DropEvent matchCustom(StyledText styled, RngConfig config) {
		String text = styled.text();
		for (RngConfig.CompiledTrigger trigger : RngConfig.customTriggers()) {
			Matcher matcher = trigger.pattern().matcher(text);
			if (!matcher.find()) {
				continue;
			}
			String item = trigger.label();
			int itemStart = matcher.start();
			if (item.isEmpty()) {
				String group = namedGroup(matcher, "item");
				if (group != null && !group.isBlank()) {
					item = group.trim();
					itemStart = matcher.start("item");
				} else {
					item = matcher.group().trim();
				}
			}
			String headline = trigger.headline().isEmpty() ? null : trigger.headline();
			return new DropEvent(trigger.tier(), trigger.category(), headline, item, styled.colorAt(itemStart), "", text);
		}
		return null;
	}

	private static String namedGroup(Matcher matcher, String name) {
		try {
			return matcher.group(name);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	// ----- Trophy Fish -----

	private static DropEvent matchTrophyFish(StyledText styled, RngConfig config) {
		Matcher matcher = TROPHY_FISH.matcher(styled.text());
		if (!matcher.matches()) {
			return null;
		}
		String rankName = matcher.group("rank").toUpperCase(Locale.ROOT);
		int rank = RngConfig.trophyRank(rankName);
		if (rank < config.trophyFishMinRankValue()) {
			return null;
		}
		DropTier tier = switch (rank) {
			case 3 -> DropTier.PRAY_RNGESUS;
			case 2 -> DropTier.VERY_RARE;
			default -> DropTier.RARE;
		};
		String fish = matcher.group("fish").trim();
		return new DropEvent(tier, DropCategory.TROPHY_FISHING, "TROPHY FISH!", fish + " " + rankName,
				styled.colorAt(matcher.start("fish")), "", styled.text());
	}

	// ----- "XYZ DROP!" style announcements -----

	private static DropEvent matchAnnouncement(StyledText styled, RngConfig config) {
		String text = styled.text();
		Matcher matcher = ANNOUNCEMENT.matcher(text);
		if (!matcher.matches()) {
			return null;
		}
		String prefix = matcher.group("prefix");
		if (!isAnnouncementCase(prefix)) {
			return null;
		}
		String upper = prefix.toUpperCase(Locale.ROOT);

		// Item name and bonus text from the rest of the line.
		String rest = matcher.group("rest");
		int offset = matcher.start("rest");
		String bonus = "";
		Matcher bonusMatcher = BONUS.matcher(rest);
		if (bonusMatcher.find()) {
			bonus = bonusMatcher.group("bonus").trim();
			rest = rest.substring(0, bonusMatcher.start());
		}
		String item = rest.strip();
		offset += rest.indexOf(item.isEmpty() ? rest : item);
		if (item.length() >= 2 && item.startsWith("(") && item.endsWith(")")) {
			item = item.substring(1, item.length() - 1).strip();
			offset += 1;
		}
		Matcher youGot = YOU_GOT.matcher(item);
		Matcher inChest = FOUND_IN_CHEST.matcher(item);
		if (youGot.matches()) {
			offset += youGot.start("item");
			item = youGot.group("item").strip();
		} else if (inChest.matches()) {
			offset += inChest.start("item");
			item = inChest.group("item").strip();
		}
		item = stripTrailingPunctuation(item);
		int itemColor = styled.colorAt(offset);

		// Tier from the words of the announcement.
		DropTier tier = tierFromPrefix(upper);
		DropCategory category = null;

		if (upper.endsWith("CATCH")) {
			if (upper.startsWith("GOOD") && !config.showGoodCatch) {
				return null;
			}
			category = DropCategory.FISHING;
		} else if (upper.endsWith("CROP")) {
			category = DropCategory.GARDEN;
		} else if (upper.startsWith("PET ")) {
			category = DropCategory.PETS;
			tier = DropTier.max(tier, petTier(item, itemColor));
		}

		// Some items cannot drop at all (the Spirit Sceptre is crafted): such a line is no drop.
		if (ItemDatabase.isNeverDropped(item)) {
			return null;
		}
		// A shard (from a boss, a miniboss or a chest) belongs to the shards area, at least as rare as the shard.
		dev.rngdropfx.items.Shards.Shard shard = dev.rngdropfx.items.Shards.find(item);
		if (shard != null) {
			return new DropEvent(DropTier.max(tier, shard.rarity().tier()), DropCategory.SHARDS, upper + "!", item, itemColor, bonus, text);
		}
		// Famous items raise the tier and tell the category.
		ItemDatabase.Entry known = ItemDatabase.find(item);
		if (known != null) {
			tier = DropTier.max(tier, known.minTier());
			if (category == null && known.category() != null) {
				category = known.category();
			}
		}
		if (category == null) {
			category = categoryFromSurroundings();
		}

		if (item.isEmpty()) {
			item = "???";
		}
		return new DropEvent(tier, category, upper + "!", item, itemColor, bonus, text);
	}

	// ----- Shards -----

	/** A charmed or caught attribute shard; the tier follows the shard's rarity. */
	private static DropEvent matchShard(StyledText styled) {
		String text = styled.text().strip();
		Matcher charm = CHARM.matcher(text);
		String headline;
		Matcher matcher;
		if (charm.matches()) {
			matcher = charm;
			headline = "CHARM!";
		} else {
			Matcher line = SHARD_LINE.matcher(text);
			if (!line.matches()) {
				return null;
			}
			matcher = line;
			headline = "SHARD!";
		}
		String item = matcher.group("item").strip();
		dev.rngdropfx.items.Shards.Shard shard = dev.rngdropfx.items.Shards.find(item);
		if (shard == null) {
			return null;
		}
		int color = styled.colorAt(matcher.start("item"));
		if (color == 0xFFFFFF || color == 0xAAAAAA) {
			color = shard.rarity().color();
		}
		return new DropEvent(shard.rarity().tier(), DropCategory.SHARDS, headline, shard.name(), color, "", text);
	}

	/** Hypixel writes announcements in capitals; the wiki also shows "Rare Drop!". Anything else is ignored. */
	private static boolean isAnnouncementCase(String prefix) {
		if (prefix.equals(prefix.toUpperCase(Locale.ROOT))) {
			return true;
		}
		for (String word : prefix.split(" ")) {
			if (word.isEmpty() || !Character.isUpperCase(word.charAt(0))) {
				return false;
			}
		}
		return true;
	}

	private static DropTier tierFromPrefix(String upper) {
		if (upper.contains("INCARNATE") || upper.contains("INSANE")) {
			return DropTier.RNGESUS_INCARNATE;
		}
		if (upper.contains("RNGESUS") || upper.contains("PRAY") || upper.contains("INCREDIBL") || upper.contains("LEGENDARY")) {
			return DropTier.PRAY_RNGESUS;
		}
		if (upper.contains("CRAZY") || upper.contains("EXTRAORDINARY") || upper.contains("OUTSTANDING")) {
			return DropTier.CRAZY_RARE;
		}
		if (upper.contains("VERY") || upper.contains("GREAT") || upper.contains("EPIC")) {
			return DropTier.VERY_RARE;
		}
		return DropTier.RARE;
	}

	/** A pet that lies in the inventory without a line in the chat that told of it. */
	static DropEvent petInInventory(String name, int color) {
		return new DropEvent(petTier(name, color), DropCategory.PETS, "PET DROP!", name, color, "", "You obtained " + name);
	}

	/** How the line of a drop begins that nobody told of: it lies on the ground. */
	public static final String ON_GROUND = "On the ground: ";

	/** Loot of an Ender Dragon that lies on the ground, or {@code null} if the item is none. */
	public static DropEvent dragonOnGround(String name, int color) {
		return DragonPickup.event(name, color, ON_GROUND + name);
	}

	/**
	 * A drop that lies on the ground, or {@code null} if the item is no known drop of this area. Dragon loot is not: it only
	 * is one after a fight.
	 *
	 * @param pet      whether the item is a pet
	 * @param freshPet whether it is still at level 1
	 */
	public static DropEvent onGround(String name, int color, boolean pet, boolean freshPet, DropCategory area, DropCategory slayer) {
		if (ItemDatabase.isNeverDropped(name) || DragonLoot.classify(name, color) != null) {
			return null;
		}
		if (pet) {
			return freshPet ? new DropEvent(petTier(name, color), DropCategory.PETS, "PET DROP!", name, color, "", ON_GROUND + name) : null;
		}
		ItemDatabase.Entry known = ItemDatabase.find(name);
		if (known == null || known.category() != null && known.category() != area && known.category() != slayer) {
			return null;
		}
		DropTier tier = known.minTier();
		String headline = tier.atLeast(DropTier.CRAZY_RARE) ? "CRAZY RARE DROP!" : tier.atLeast(DropTier.VERY_RARE) ? "VERY RARE DROP!" : "RARE DROP!";
		return new DropEvent(tier, known.category() != null ? known.category() : slayer != null ? slayer : area, headline, name, color, "", ON_GROUND + name);
	}

	/** By its colour and by how rarely it drops; the chat calls a pet "Scatha", the list of drops "Scatha Pet". */
	private static DropTier petTier(String name, int color) {
		ItemDatabase.Entry known = ItemDatabase.find(name.toLowerCase(Locale.ROOT).endsWith(" pet") ? name : name + " Pet");
		DropTier tier = tierFromRarityColor(color);
		return known == null ? tier : DropTier.max(tier, known.minTier());
	}

	/** Rarity colours of SkyBlock: mythic and legendary pets are a big deal, epic a medium one. */
	private static DropTier tierFromRarityColor(int rgb) {
		return switch (rgb & 0xFFFFFF) {
			case 0xFF55FF, 0xFFAA00, 0x55FFFF -> DropTier.PRAY_RNGESUS;
			case 0xAA00AA -> DropTier.CRAZY_RARE;
			case 0x5555FF -> DropTier.VERY_RARE;
			default -> DropTier.RARE;
		};
	}

	private static DropCategory categoryFromSurroundings() {
		DropCategory slayer = AreaDetector.slayer();
		if (slayer != null) {
			return slayer;
		}
		DropCategory area = AreaDetector.area();
		return area != null ? area : DropCategory.GENERAL;
	}

	private static String stripTrailingPunctuation(String item) {
		int end = item.length();
		while (end > 0 && (item.charAt(end - 1) == '!' || item.charAt(end - 1) == '.' || Character.isWhitespace(item.charAt(end - 1)))) {
			end--;
		}
		return item.substring(0, end);
	}

	// ----- Rare spawns -----

	private static DropEvent matchSpawn(StyledText styled) {
		String text = styled.text();
		// Player chat ("Name: text", "Party > Name: text") always has a colon before the message.
		int colon = text.indexOf(':');

		Matcher matcher = SPECIAL_ZEALOT.matcher(text);
		if (matcher.find() && before(colon, matcher.start())) {
			return spawn(styled, DropTier.CRAZY_RARE, DropCategory.END, "Special Zealot", matcher.start());
		}
		matcher = INQUISITOR.matcher(text);
		if (matcher.find() && before(colon, matcher.start())) {
			return spawn(styled, DropTier.PRAY_RNGESUS, DropCategory.DIANA, matcher.group("item"), matcher.start("item"));
		}
		matcher = VANQUISHER.matcher(text);
		if (matcher.find() && before(colon, matcher.start())) {
			return spawn(styled, DropTier.CRAZY_RARE, DropCategory.CRIMSON_ISLE, "Vanquisher", matcher.start());
		}
		SeaCreatures.Catch creature = SeaCreatures.yours(text);
		if (creature != null) {
			DropTier tier = creature.top() ? DropTier.PRAY_RNGESUS : DropTier.CRAZY_RARE;
			return spawn(styled, tier, DropCategory.FISHING, creature.name(), Math.max(0, creature.start()));
		}
		matcher = GOBLIN.matcher(text);
		if (matcher.find() && before(colon, matcher.start())) {
			String goblin = matcher.group("item");
			DropTier tier = goblin.toLowerCase(Locale.ROOT).startsWith("diamond") ? DropTier.CRAZY_RARE : DropTier.VERY_RARE;
			return spawn(styled, tier, DropCategory.MINING, goblin, matcher.start("item"));
		}
		return null;
	}

	/** True if there is no colon, or the match comes before it. */
	private static boolean before(int colon, int matchStart) {
		return colon < 0 || matchStart < colon;
	}

	private static DropEvent spawn(StyledText styled, DropTier tier, DropCategory category, String name, int nameStart) {
		return new DropEvent(tier, category, "RARE SPAWN!", name.trim(), styled.colorAt(nameStart), "", styled.text());
	}
}
