package dev.rngdropfx.profit;

/** What a slayer quest costs to start, by boss and tier, from the SkyBlock wiki: coins, for the Riftstalker Motes. */
final class SlayerCosts {
	private static final long[] ZOMBIE_SPIDER_WOLF = {2_000L, 7_500L, 20_000L, 50_000L, 100_000L};
	private static final long[] ENDERMAN = {2_000L, 7_500L, 20_000L, 50_000L};
	private static final long[] BLAZE = {10_000L, 25_000L, 60_000L, 150_000L};
	private static final long[] VAMPIRE_MOTES = {2_000L, 4_000L, 5_000L, 7_000L, 10_000L};

	private SlayerCosts() {
	}

	/** The price of a tier (from 1), or 0 if there is no such quest. */
	static long of(ProfitArea boss, int tier) {
		if (boss == null) {
			return 0L;
		}
		long[] prices = switch (boss) {
			case SLAYER_REVENANT, SLAYER_TARANTULA, SLAYER_SVEN -> ZOMBIE_SPIDER_WOLF;
			case SLAYER_VOIDGLOOM -> ENDERMAN;
			case SLAYER_INFERNO -> BLAZE;
			case SLAYER_RIFTSTALKER -> VAMPIRE_MOTES;
			default -> new long[0];
		};
		return tier >= 1 && tier <= prices.length ? prices[tier - 1] : 0L;
	}
}
