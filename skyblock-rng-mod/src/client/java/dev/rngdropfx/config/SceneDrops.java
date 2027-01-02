package dev.rngdropfx.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.detect.ItemDatabase;
import dev.rngdropfx.detect.WikiTiki;

/**
 * The drops each scene knows, for the menu's per-drop switches: the Dragon Crash knows the dragon
 * loot, the slot machine the big dungeon drops, the slayer scenes their bosses' drops and the Tiki
 * tower its four rows. A known drop plays its scene if its switch is on; until you flip it, the
 * switch follows the scene's tier rule. A drop the list does not know always goes by the tier rule.
 */
public final class SceneDrops {
	/**
	 * One known drop.
	 *
	 * @param key        its key in the config, lower case
	 * @param name       its name in the menu and for its picture
	 * @param tier       how rare it is at least, for the tier rule
	 * @param multiplier the Dragon Crash value of dragon loot; 0 for the other scenes
	 */
	public record Drop(String key, String name, DropTier tier, float multiplier) {
	}

	private SceneDrops() {
	}

	/** True if the scene has a list of drops in the menu. */
	public static boolean hasList(AnimationKind kind) {
		return !of(kind).isEmpty();
	}

	/** The drops a scene knows, in the menu's order; empty for scenes without a list. */
	public static List<Drop> of(AnimationKind kind) {
		List<Drop> drops = new ArrayList<>();
		switch (kind) {
			case CRASH -> {
				for (DragonLoot.Kind loot : DragonLoot.Kind.values()) {
					String name = loot.isPet() ? loot.sampleName() + (loot == DragonLoot.Kind.PET_LEGENDARY ? " (Legendary)" : " (Epic)")
							: loot.sampleName();
					drops.add(new Drop(loot.id(), name, loot.tier(), loot.multiplier()));
				}
			}
			case SLOTS -> addListed(drops, DropCategory.DUNGEONS);
			case VOIDGLOOM -> addListed(drops, DropCategory.SLAYER_VOIDGLOOM);
			case REVENANT -> addListed(drops, DropCategory.SLAYER_REVENANT);
			case TARANTULA -> addListed(drops, DropCategory.SLAYER_TARANTULA);
			case INFERNO -> addListed(drops, DropCategory.SLAYER_INFERNO);
			case TIKI -> {
				DropTier[] tiers = {DropTier.VERY_RARE, DropTier.VERY_RARE,
						DropTier.PRAY_RNGESUS, DropTier.RNGESUS_INCARNATE};
				for (int row = 0; row < WikiTiki.rows(); row++) {
					drops.add(new Drop(WikiTiki.row(row).toLowerCase(Locale.ROOT), WikiTiki.row(row), tiers[row], 0.0F));
				}
			}
			default -> {
			}
		}
		return drops;
	}

	private static void addListed(List<Drop> drops, DropCategory category) {
		for (ItemDatabase.Entry entry : ItemDatabase.inCategory(category)) {
			String name = entry.label();
			if (name != null) {
				drops.add(new Drop(entry.parts()[0], name, entry.minTier(), 0.0F));
			}
		}
	}

	/** The known drop of a scene that this drop is, or {@code null} if the scene does not know it. */
	public static Drop find(AnimationKind kind, DropEvent event) {
		if (kind == AnimationKind.CRASH) {
			DragonLoot.Kind loot = DragonLoot.classify(event.itemName(), event.itemColor());
			if (loot == null) {
				return null;
			}
			for (Drop drop : of(kind)) {
				if (drop.key().equals(loot.id())) {
					return drop;
				}
			}
			return null;
		}
		String lower = " " + event.itemName().toLowerCase(Locale.ROOT).replace('’', '\'');
		Drop best = null;
		for (Drop drop : of(kind)) {
			if (lower.contains(drop.key()) && (best == null || drop.key().length() > best.key().length())) {
				best = drop;
			}
		}
		return best;
	}
}
