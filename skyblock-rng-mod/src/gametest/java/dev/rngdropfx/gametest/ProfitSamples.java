package dev.rngdropfx.gametest;

import java.util.Random;

import dev.rngdropfx.profit.Activity;
import dev.rngdropfx.profit.Gather;
import dev.rngdropfx.profit.ProfitArea;
import dev.rngdropfx.profit.ProfitSession;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.profit.TrackerId;

/** Three made-up weeks of play for the pictures of the statistics page. */
final class ProfitSamples {
	private ProfitSamples() {
	}

	private static ProfitSession session(TrackerId tracker, ProfitArea place, long daysAgo, int hour, int minutes) {
		long at = java.time.LocalDate.now().minusDays(daysAgo).atTime(Math.min(23, hour), 5).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
		ProfitSession session = new ProfitSession(tracker, place, at);
		session.id = "sample-" + tracker.key() + "-" + daysAgo + "-" + hour;
		session.activeMs = minutes * 60_000L;
		session.endedAt = at + minutes * 60_000L;
		return session;
	}

	private static void item(ProfitSession session, String id, String name, long count, double each, String market) {
		session.add(id, id, name, count, session.endedAt);
		session.items.get(id).each = each;
		session.items.get(id).market = market;
	}

	static void book() {
		Random random = new Random(5L);
		for (int day = 1; day < 21; day++) {
			if (random.nextFloat() < 0.75F) {
				for (int run = 0; run < 3; run++) {
					ProfitSession nucleus = session(TrackerId.NUCLEUS, ProfitArea.CRYSTAL_HOLLOWS, day, 14 + run, 14 + random.nextInt(8));
					nucleus.runs = 1;
					item(nucleus, "FLAWLESS_JADE_GEM", "Flawless Jade Gemstone", 1 + random.nextInt(2), 2_100_000, "BAZAAR");
					item(nucleus, "GOBLIN_EGG", "Goblin Egg", 2, 60_000, "BAZAAR");
					nucleus.spend("JUNGLE_KEY", "JUNGLE_KEY", "Jungle Key", 1, nucleus.endedAt);
					nucleus.costs.get("JUNGLE_KEY").each = 240_000;
					nucleus.costs.get("JUNGLE_KEY").market = "BAZAAR";
					ProfitTrackers.bookForTest(nucleus);
				}
			}
			if (random.nextFloat() < 0.6F) {
				ProfitSession voidgloom = session(new TrackerId(Activity.SLAYER, "SLAYER_VOIDGLOOM"), ProfitArea.THE_END, day, 18, 55);
				voidgloom.runs = 11;
				voidgloom.spent = 550_000;
				item(voidgloom, "NULL_SPHERE", "Null Sphere", 900, 2_300, "BAZAAR");
				if (day % 7 == 3) {
					item(voidgloom, "JUDGEMENT_CORE", "Judgement Core", 1, 41_000_000, "AUCTION");
				}
				voidgloom.addCoins(160_000L, voidgloom.endedAt);
				ProfitTrackers.bookForTest(voidgloom);
			}
			if (random.nextFloat() < 0.5F) {
				ProfitSession diamond = session(TrackerId.of(Gather.DIAMOND), ProfitArea.DEEP_CAVERNS, day, 20, 48);
				item(diamond, "ENCHANTED_DIAMOND", "Enchanted Diamond", 2_400, 1_290.5, "BAZAAR");
				ProfitTrackers.bookForTest(diamond);
			}
			if (random.nextFloat() < 0.4F) {
				ProfitSession timite = session(TrackerId.of(Gather.TIMITE), ProfitArea.RIFT, day, 21, 20);
				item(timite, "TIMITE", "Timite", 180, 100, ProfitSession.MOTES);
				timite.addMotes(4_200L, timite.endedAt);
				ProfitTrackers.bookForTest(timite);
			}
			if (day == 5) {
				ProfitSession loss = session(new TrackerId(Activity.KUUDRA, ""), ProfitArea.KUUDRA, day, 22, 35);
				loss.runs = 4;
				loss.spent = 52_000_000L;
				item(loss, "KUUDRA_TEETH", "Kuudra Teeth", 6, 21_000, "BAZAAR");
				ProfitTrackers.bookForTest(loss);
			}
		}
	}
}
