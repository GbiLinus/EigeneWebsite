package dev.rngdropfx.profit;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * What a Crystal Nucleus run costs. The crystals want something for them: the Jungle Key opens the Jungle
 * Temple, Professor Robot takes six robot parts or a Precursor Apparatus, King Yolkar a Goblin Egg (Hypixel
 * SkyBlock Wiki, "Gemstone Crystals"); Wishing Compasses, Ascension Ropes, Bob-ombs and Pickonimbuses are used up
 * on the way. If one of these leaves the inventory in the Crystal Hollows without a menu open, it was used; one
 * that was found there before only takes its own gain back.
 */
public final class RunCosts {
	private static final Set<String> USED_UP = Set.of("JUNGLE_KEY", "ELECTRON_TRANSMITTER", "FTX_3070", "ROBOTRON_REFLECTOR", "SUPERLITE_MOTOR",
			"CONTROL_SWITCH", "SYNTHETIC_HEART", "PRECURSOR_APPARATUS", "GOBLIN_EGG", "GOBLIN_EGG_GREEN", "GOBLIN_EGG_YELLOW", "GOBLIN_EGG_RED",
			"GOBLIN_EGG_BLUE", "WISHING_COMPASS", "ASCENSION_ROPE", "PICKONIMBUS", "BOB_OMB");

	/** What was used since the last loot bundle. */
	private final Map<String, ProfitSession.Item> sinceLastRun = new LinkedHashMap<>();

	/** Whether an item counts as a cost when it is used up in the Crystal Hollows. */
	public static boolean isCost(String id) {
		return id != null && USED_UP.contains(id);
	}

	void spend(String key, String name, long count) {
		if (count > 0) {
			sinceLastRun.computeIfAbsent(key, k -> new ProfitSession.Item(name, key)).count += count;
		}
	}

	void refund(String key, long count) {
		ProfitSession.Item item = sinceLastRun.get(key);
		if (item != null && count > 0) {
			item.count -= count;
			if (item.count <= 0) {
				sinceLastRun.remove(key);
			}
		}
	}

	/** What the run that just ended used up; the next one starts at nothing. */
	Map<String, ProfitSession.Item> takeRun() {
		Map<String, ProfitSession.Item> run = new LinkedHashMap<>(sinceLastRun);
		sinceLastRun.clear();
		return run;
	}
}
