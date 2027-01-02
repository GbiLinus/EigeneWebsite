package dev.rngdropfx.tools;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.items.ItemUpgrades;
import dev.rngdropfx.items.SkyblockItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Reads from the data Hypixel puts on an item what has been done to it already: enchantments, books, stars,
 * gemstones, parts and the reforge, under the keys {@link MaxPlan} uses.
 */
public final class HeldItem {
	/**
	 * @param have    how far each step is
	 * @param choices which option the item has where only one fits
	 */
	public record State(Map<String, Integer> have, Map<String, String> choices) {
	}

	private HeldItem() {
	}

	/** The item's own number, which tells two swords of the same kind apart; empty if it has none. */
	public static String uuid(CompoundTag tag) {
		return tag.getStringOr("uuid", "");
	}

	public static State read(CompoundTag tag, SkyblockItem item) {
		Map<String, Integer> have = new HashMap<>();
		Map<String, String> choices = new HashMap<>();
		books(tag, have);
		enchants(tag, item, have, choices);

		String reforge = tag.getStringOr("modifier", "").toLowerCase(Locale.ROOT);
		if (!reforge.isEmpty()) {
			have.put("reforge:" + reforge, 1);
			for (MaxPlan.Step step : MaxPlan.steps(item, Map.of())) {
				if (step.key.equals("reforge")) {
					for (MaxPlan.Option option : step.options) {
						// A reforge from a stone is on the item on purpose; one the Blacksmith rolled is not a plan.
						if (option.id().equals(reforge) && option.item() != null) {
							choices.put("reforge", reforge);
						}
					}
				}
			}
		}

		int stars = Math.max(number(tag, "upgrade_level"), number(tag, "dungeon_item_level"));
		int own = item.upgrades().stars().size();
		have.put("stars", Math.min(stars, own));
		if (own == 5) {
			have.put("master", Math.max(0, Math.min(5, stars - 5)));
		}
		if (number(tag, "dungeon_item") > 0 || stars > 0) {
			have.put("dungeon", 1);
		}

		gems(tag, item, have, choices);
		// A weaker engine or tank does not change the goal; everything else is a matter of taste.
		part(tag.getStringOr("drill_part_engine", ""), "engine", have, null);
		part(tag.getStringOr("drill_part_fuel_tank", ""), "tank", have, null);
		part(tag.getStringOr("drill_part_upgrade_module", ""), "module", have, choices);
		part(tag.getStringOr("power_ability_scroll", ""), "power_scroll", have, choices);
		for (String rod : List.of("line", "hook", "sinker")) {
			tag.getCompound(rod).ifPresent(part -> part(part.getStringOr("part", ""), rod, have, choices));
		}
		ListTag scrolls = tag.getListOrEmpty("ability_scroll");
		for (int i = 0; i < scrolls.size(); i++) {
			have.put("scroll:" + scrolls.getStringOr(i, "").toUpperCase(Locale.ROOT), 1);
		}
		return new State(have, choices);
	}

	private static void books(CompoundTag tag, Map<String, Integer> have) {
		int potato = number(tag, "hot_potato_count");
		have.put("hpb", Math.min(10, potato));
		have.put("fuming", Math.max(0, potato - 10));
		have.put("recomb", Math.min(1, number(tag, "rarity_upgrades")));
		have.put("war", number(tag, "art_of_war_count"));
		have.put("peace", number(tag, "artOfPeaceApplied"));
		have.put("ffd", number(tag, "farming_for_dummies_count"));
		have.put("overclock", number(tag, "levelable_overclocks"));
		have.put("bookworm", number(tag, "bookworm_books"));
		have.put("polarvoid", number(tag, "polarvoid"));
		have.put("wetbook", number(tag, "wet_book_count"));
		have.put("singularity", number(tag, "wood_singularity_count"));
		have.put("disintegrator", number(tag, "mana_disintegrator_count"));
		have.put("jalapeno", number(tag, "jalapeno_count"));
		have.put("divan_coating", number(tag, "divan_powder_coating"));
		have.put("tuner", number(tag, "tuned_transmission"));
		have.put("etherwarp", number(tag, "ethermerge"));
		have.put("enrichment", tag.getStringOr("talisman_enrichment", "").isEmpty() ? 0 : 1);
		have.values().removeIf(value -> value <= 0);
	}

	/** A number however the server stores it: byte, int, or text such as "5". */
	private static int number(CompoundTag tag, String key) {
		Tag value = tag.get(key);
		if (value == null) {
			return 0;
		}
		int number = tag.getIntOr(key, Integer.MIN_VALUE);
		if (number != Integer.MIN_VALUE) {
			return number;
		}
		try {
			return Integer.parseInt(tag.getStringOr(key, "0").replaceAll("\\D", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static void enchants(CompoundTag tag, SkyblockItem item, Map<String, Integer> have, Map<String, String> choices) {
		CompoundTag enchants = tag.getCompoundOrEmpty("enchantments");
		for (String key : enchants.keySet()) {
			String id = key.toLowerCase(Locale.ROOT);
			// Looting was rebuilt in 2026 under a new ID; both are the same enchantment to the player.
			if (id.equals("looting")) {
				id = "looting_new";
			} else if (id.equals("ultimate_duplex")) {
				id = "ultimate_reiterate";
			}
			have.merge("ench:" + id, enchants.getIntOr(key, 0), Math::max);
		}
		for (MaxPlan.Step step : MaxPlan.steps(item, Map.of())) {
			if (step.enchant == null || step.options.isEmpty()) {
				continue;
			}
			for (MaxPlan.Option option : step.options) {
				if (have.getOrDefault("ench:" + option.id(), 0) > 0) {
					choices.put(step.key, option.id());
				}
			}
		}
	}

	/**
	 * The slots are stored as {@code SAPPHIRE_0: "PERFECT"} or {@code COMBAT_0: {quality: "PERFECT"}} with
	 * {@code COMBAT_0_gem: "JASPER"}, and paid slots in {@code unlocked_slots}.
	 */
	private static void gems(CompoundTag tag, SkyblockItem item, Map<String, Integer> have, Map<String, String> choices) {
		CompoundTag gems = tag.getCompoundOrEmpty("gems");
		List<ItemUpgrades.Slot> slots = item.upgrades().gems();
		ListTag open = gems.getListOrEmpty("unlocked_slots");
		Map<String, Integer> seen = new HashMap<>();
		for (int i = 0; i < slots.size(); i++) {
			ItemUpgrades.Slot slot = slots.get(i);
			String key = slot.type() + "_" + (seen.merge(slot.type(), 1, Integer::sum) - 1);
			boolean paid = !slot.unlock().isEmpty();
			String quality = gems.getStringOr(key, "");
			if (quality.isEmpty()) {
				quality = gems.getCompoundOrEmpty(key).getStringOr("quality", "");
			}
			String gem = gems.getStringOr(key + "_gem", slot.type());
			boolean unlocked = !quality.isEmpty();
			for (int j = 0; j < open.size(); j++) {
				unlocked |= open.getStringOr(j, "").equals(key);
			}
			boolean choice = !gem.equals(slot.type());
			if (choice && !quality.isEmpty()) {
				choices.put("gem:" + i, gem);
			}
			if (unlocked && paid) {
				have.put("gem:" + i, 1);
			}
			if (quality.equals("PERFECT")) {
				have.put(choice ? "gem:" + i + ":" + gem : "gem:" + i, paid ? 2 : 1);
			}
		}
	}

	private static void part(String id, String key, Map<String, Integer> have, Map<String, String> choices) {
		if (!id.isEmpty()) {
			String part = id.toUpperCase(Locale.ROOT);
			have.put("part:" + key + ":" + part, 1);
			if (choices != null) {
				choices.put("part:" + key, part);
			}
		}
	}
}
