package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SummoningEyesTest {
	private static final String ME = "Steve";
	private static final long MINUTE = 60_000L;

	private static String placed(String name, int count) {
		return "☬ " + name + " placed a Summoning Eye!" + (count == 8 ? " Brace yourselves!" : "") + " (" + count + "/8)";
	}

	@Test
	void countsOnlyYourOwnEyes() {
		SummoningEyes eyes = new SummoningEyes();
		assertTrue(eyes.onMessage(placed(ME, 1), ME, 0L));
		assertTrue(eyes.onMessage(placed("Alex", 2), ME, 1000L));
		assertTrue(eyes.onMessage(placed(ME, 3), ME, 2000L));
		assertTrue(eyes.onMessage(placed("steve", 4), ME, 3000L));
		assertEquals(3, eyes.eyes(4000L));
		assertEquals(4, eyes.altarEyes());
	}

	@Test
	void readsTheFullAltarAndRankTags() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage(placed("[MVP+] " + ME, 7), ME, 0L);
		assertTrue(eyes.onMessage(placed("[VIP] Alex", 8), ME, 1000L));
		assertEquals(1, eyes.eyes(2000L));
		assertEquals(8, eyes.altarEyes());
	}

	@Test
	void ignoresOtherLines() {
		SummoningEyes eyes = new SummoningEyes();
		assertFalse(eyes.onMessage("☬ The Dragon's Gate is weakening!", ME, 0L));
		assertFalse(eyes.onMessage("[MVP+] Steve: ☬ Steve placed a Summoning Eye! (1/8)", ME, 0L));
		assertFalse(eyes.onMessage("RARE DROP! Summoning Eye", ME, 0L));
		assertFalse(eyes.onMessage(null, ME, 0L));
		assertEquals(0, eyes.eyes(0L));
	}

	@Test
	void aNewRoundStartsFromZero() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage(placed(ME, 6), ME, 0L);
		eyes.onMessage(placed(ME, 7), ME, 1000L);
		eyes.onMessage(placed("Alex", 8), ME, 2000L);
		assertEquals(2, eyes.eyes(3000L));
		// The next fight: someone else starts it, you place nothing.
		eyes.onMessage(placed("Alex", 1), ME, 5 * MINUTE);
		assertEquals(0, eyes.eyes(5 * MINUTE + 1000L));
		// Missing the 1/8 line does not keep the old eyes either.
		eyes.onMessage(placed(ME, 5), ME, 6 * MINUTE);
		eyes.onMessage(placed("Alex", 8), ME, 7 * MINUTE);
		eyes.onMessage(placed("Alex", 3), ME, 20 * MINUTE);
		assertEquals(0, eyes.eyes(20 * MINUTE + 1000L));
	}

	@Test
	void eyesRunOutAfterTheFight() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage(placed(ME, 8), ME, 0L);
		assertEquals(1, eyes.eyes(SummoningEyes.FIGHT_WINDOW_MILLIS));
		assertEquals(0, eyes.eyes(SummoningEyes.FIGHT_WINDOW_MILLIS + 1L));
	}

	@Test
	void eyesStayWhileTheAltarFills() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage(placed(ME, 2), ME, 0L);
		assertEquals(1, eyes.eyes(SummoningEyes.WAIT_WINDOW_MILLIS));
		assertEquals(0, eyes.eyes(SummoningEyes.WAIT_WINDOW_MILLIS + 1L));
		eyes.reset();
		assertEquals(0, eyes.eyes(0L));
		assertEquals(0, eyes.altarEyes());
	}

	@Test
	void youIsYou() {
		SummoningEyes eyes = new SummoningEyes();
		assertTrue(eyes.onMessage("☬ Alex placed a Summoning Eye! (1/8)", ME, 0L));
		assertTrue(eyes.onMessage("☬ You placed a Summoning Eye! (2/8)", ME, 1000L));
		assertTrue(eyes.onMessage("You placed a Summoning Eye! (3/8)", ME, 2000L));
		assertTrue(eyes.onMessage("☬ [MVP++] [♔] Steve ✯ placed a Summoning Eye! (4/8)", ME, 3000L));
		assertEquals(3, eyes.eyes(4000L));
	}

	@Test
	void anEyeTakenBackCountsNoLonger() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage("☬ You placed a Summoning Eye! (1/8)", ME, 0L);
		eyes.onMessage("☬ You placed a Summoning Eye! (2/8)", ME, 1000L);
		assertTrue(eyes.onMessage("You recovered a Summoning Eye!", ME, 2000L));
		assertEquals(1, eyes.eyes(3000L));
		assertEquals(1, eyes.altarEyes());
	}

	/** The mod was started, or the lines were missed, while your eyes were already in the altar. */
	@Test
	void theAwokenEyesTellThatSomeAreYours() {
		SummoningEyes eyes = new SummoningEyes();
		String awoken = "Your Sleeping Eyes have been awoken by the magic of the Dragon. They are now Remnants of the Eye!";
		assertTrue(eyes.onMessage(awoken, ME, 0L));
		assertEquals(1, eyes.eyes(1000L));
		eyes.reset();
		eyes.onMessage(placed(ME, 6), ME, 0L);
		eyes.onMessage(placed(ME, 7), ME, 0L);
		eyes.onMessage(placed(ME, 8), ME, 0L);
		assertTrue(eyes.onMessage(awoken, ME, 1000L));
		assertEquals(3, eyes.eyes(2000L));
	}

	@Test
	void theEyesCountForTheLootAfterTheFight() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage(placed(ME, 8), ME, 0L);
		assertFalse(eyes.onMessage("SUPERIOR DRAGON DOWN!", ME, 25 * MINUTE));
		assertEquals(1, eyes.eyes(25 * MINUTE + SummoningEyes.LOOT_WINDOW_MILLIS));
		assertEquals(0, eyes.eyes(25 * MINUTE + SummoningEyes.LOOT_WINDOW_MILLIS + 1L));
		// Only the next altar: its first line was missed.
		eyes.onMessage(placed("Alex", 2), ME, 26 * MINUTE);
		assertEquals(0, eyes.eyes(26 * MINUTE));
		eyes.onMessage(placed(ME, 3), ME, 26 * MINUTE);
		assertEquals(1, eyes.eyes(27 * MINUTE));
	}

	@Test
	void anotherIslandForgetsAnAltarThatNeverGotFull() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage(placed(ME, 2), ME, 0L);
		eyes.onNewWorld();
		assertEquals(0, eyes.eyes(1L));
		eyes.onMessage(placed(ME, 8), ME, 2L);
		eyes.onNewWorld();
		assertEquals(1, eyes.eyes(3L));
	}

	@Test
	void playersCannotFakeThem() {
		SummoningEyes eyes = new SummoningEyes();
		assertFalse(eyes.onMessage("Party > Alex: You placed a Summoning Eye! (3/8)", ME, 0L));
		assertFalse(eyes.onMessage("[VIP] Alex: Your Sleeping Eyes have been awoken by the magic of the Dragon.", ME, 0L));
		assertEquals(0, eyes.eyes(1L));
	}

	@Test
	void theFightBeginsWithTheFullAltarAndEndsAfterTheLoot() {
		SummoningEyes eyes = new SummoningEyes();
		eyes.onMessage("☬ Someone placed a Summoning Eye! (7/8)", "Steve", 1_000L);
		assertEquals(Long.MIN_VALUE, eyes.fight(1_000L));
		eyes.onMessage("☬ Someone placed a Summoning Eye! Brace yourselves! (8/8)", "Steve", 2_000L);
		assertEquals(2_000L, eyes.fight(60_000L));
		eyes.onMessage("                    ☠ SUPERIOR DRAGON DOWN!", "Steve", 90_000L);
		assertEquals(90_000L, eyes.fight(100_000L));
		assertEquals(Long.MIN_VALUE, eyes.fight(90_000L + SummoningEyes.LOOT_WINDOW_MILLIS + 1L));
		eyes.onMessage("[VIP] Steve: SUPERIOR DRAGON DOWN!", "Steve", 9_000_000L);
		assertEquals(Long.MIN_VALUE, eyes.fight(9_000_000L));
	}

	@Test
	void theReportNamesNobody() {
		assertEquals("(player) placed an eye (3/8)", SummoningEyes.nameless("☬ [MVP+] Eye_Guy placed a Summoning Eye! (3/8)", "Steve"));
		assertEquals("you placed an eye (8/8)", SummoningEyes.nameless("☬ Steve placed a Summoning Eye! Brace yourselves! (8/8)", "Steve"));
		assertEquals("(player) took an eye back", SummoningEyes.nameless("☬ Eye_Guy recovered a Summoning Eye!", "Steve"));
		assertEquals("DRAGON DOWN!", SummoningEyes.nameless("      SUPERIOR DRAGON DOWN!", "Steve"));
		assertNull(SummoningEyes.nameless("[VIP] Eye_Guy: DRAGON DOWN!", "Steve"));
		assertNull(SummoningEyes.nameless("Guild > Eye_Guy: hello", "Steve"));
	}
}
