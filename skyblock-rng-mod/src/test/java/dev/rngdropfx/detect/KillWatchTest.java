package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.detect.KillWatch.End;
import dev.rngdropfx.detect.KillWatch.Sight;
import dev.rngdropfx.detect.KillWatch.Verdict;

class KillWatchTest {
	private static final long STEP = 200L;
	private final KillWatch<String> watch = new KillWatch<>();
	private final List<Verdict<String>> over = new ArrayList<>();
	private double x;
	private long now = 1_000_000L;

	/** Looks around for so long at the same tags. */
	private void look(long millis, Sight... tags) {
		for (long end = now + millis; now < end; now += STEP) {
			List<Sight> seen = new ArrayList<>();
			for (Sight tag : tags) {
				assertTrue(!tag.text().contains("Titanoboa") || watch.isEmpty() || watch.concerns(tag.text()));
				seen.add(tag);
			}
			over.addAll(watch.look(now, x, 64.0, 0.0, seen));
		}
	}

	private static Sight tag(int id, String text, double at) {
		return new Sight(id, text, at, 64.0, 0.0, 0L);
	}

	private void ends(String... expected) {
		assertEquals(List.of(expected), over.stream().map(v -> v.what() + " " + v.end()).toList());
	}

	@Test
	void theFilmWaitsUntilTheHealthIsZero() {
		watch.watch("Titanoboa", "boa", now);
		look(600L);
		look(60_000L, tag(7, "[Lv176] Titanoboa 20/20❤", 8.0));
		look(5_000L, tag(7, "[Lv176] Titanoboa 1/20❤", 8.0));
		ends();
		look(800L, tag(7, "[Lv176] Titanoboa 0/20❤", 8.0));
		ends();
		look(600L);
		ends("boa KILLED");
		assertTrue(watch.isEmpty());
	}

	@Test
	void aTagThatGoesAwayNearYouIsAKill() {
		watch.watch("Titanoboa", "boa", now);
		look(10_000L, tag(7, "[Lv176] Titanoboa 12/20❤", 8.0));
		look(KillWatch.AWAY - 400L);
		ends();
		look(1_000L);
		ends("boa KILLED");
	}

	@Test
	void aMobThatDivesGetsANewTag() {
		watch.watch("Titanoboa", "boa", now);
		look(10_000L, tag(7, "[Lv176] Titanoboa 12/20❤", 8.0));
		look(800L);
		look(20_000L, tag(9, "[Lv176] Titanoboa 11/20❤", 14.0));
		ends();
		look(2_000L);
		ends("boa KILLED");
	}

	@Test
	void farAwayNothingIsKnown() {
		watch.watch("Titanoboa", "boa", now);
		look(10_000L, tag(7, "[Lv176] Titanoboa 12/20❤", 8.0));
		// You die and wake up elsewhere; the boa lives on.
		x = 300.0;
		look(30_000L);
		ends();
		x = 0.0;
		look(20_000L);
		ends();
		look(5_000L, tag(7, "[Lv176] Titanoboa 12/20❤", 8.0));
		look(3_000L);
		ends("boa KILLED");
	}

	@Test
	void whatNobodyKillsGetsNoFilm() {
		watch.watch("Titanoboa", "boa", now);
		look(360_000L, tag(7, "[Lv176] Titanoboa 20/20❤", 8.0));
		look(3_000L);
		ends("boa GONE");

		over.clear();
		watch.watch("Titanoboa", "far", now);
		look(5_000L, tag(8, "[Lv176] Titanoboa 20/20❤", 8.0));
		x = 300.0;
		look(KillWatch.FORGET + 5_000L);
		ends("far GONE");
	}

	@Test
	void withoutATagNobodyCanTell() {
		watch.watch("Titanoboa", "boa", now);
		// Neither a drop on the ground nor somebody's pet is the mob.
		look(KillWatch.SEARCH - 1_000L);
		ends();
		look(2_000L);
		ends("boa UNSEEN");
		watch.watch("Yeti", "yeti", now);
		assertFalse(watch.concerns("[Lv100] Steve's Baby Yeti"));
		assertFalse(watch.concerns("Yeti Sword"));
		assertTrue(watch.concerns("[Lv175] Yeti 2M/2M❤"));
	}

	@Test
	void somebodyElsesMobIsNotYours() {
		Sight other = new Sight(3, "[Lv176] Titanoboa 3/20❤", 5.0, 64.0, 0.0, 90_000L);
		watch.watch("Titanoboa", "boa", now);
		look(1_000L, other);
		look(5_000L, other, tag(7, "[Lv176] Titanoboa 20/20❤", 12.0));
		// Theirs dies first.
		look(5_000L, tag(7, "[Lv176] Titanoboa 20/20❤", 12.0));
		ends();
		look(3_000L);
		ends("boa KILLED");
	}

	@Test
	void twoOfAKindAreToldApart() {
		watch.watch("Lord Jawbus", "first", now);
		look(2_000L, tag(1, "﴾ [Lv600] Lord Jawbus 100M/100M❤ ﴿", 5.0));
		watch.watch("Lord Jawbus", "second", now);
		look(4_000L, tag(1, "﴾ [Lv600] Lord Jawbus 80M/100M❤ ﴿", 5.0), tag(2, "﴾ [Lv600] Lord Jawbus 100M/100M❤ ﴿", 6.0));
		look(2_000L, tag(1, "﴾ [Lv600] Lord Jawbus 0/100M❤ ﴿", 5.0), tag(2, "﴾ [Lv600] Lord Jawbus 100M/100M❤ ﴿", 6.0));
		ends("first KILLED");
		look(2_000L);
		ends("first KILLED", "second KILLED");
	}

	@Test
	void namesAndHealthAsHypixelWritesThem() {
		assertEquals(20.0, KillWatch.health("[Lv176] Titanoboa 20/20❤"));
		assertEquals(0.0, KillWatch.health("[Lv176] Titanoboa 0/20❤"));
		assertEquals(0.0, KillWatch.health("Titanoboa 0❤"));
		assertEquals(1250.0, KillWatch.health("[Lv50] Golden Goblin 1,250/2,000❤"));
		assertEquals(1.5, KillWatch.health("Yeti 1.5M/2M❤"));
		assertEquals(-1.0, KillWatch.health("[Lv176] Titanoboa"));
		watch.watch("The Loch Emperor", "loch", now);
		watch.watch("Exalted Minos Inquisitor", "inquisitor", now);
		assertTrue(watch.concerns("[Lv150] The Loch Emperor 750k/750k❤"));
		assertTrue(watch.concerns("[Lv750] Minos Inquisitor 40M/40M❤"));
		watch.clear();
		assertTrue(watch.isEmpty());
	}

	@Test
	void aScathaThatDigsAwayUnhurtWasNotKilled() {
		watch.watch("Scatha", "scatha", now, true);
		look(5_000L, tag(9, "[Lv181] Scatha 10/10❤", 8.0));
		look(5_000L);
		ends("scatha GONE");
		over.clear();
		watch.watch("Scatha", "scatha", now, true);
		look(5_000L, tag(10, "[Lv181] Scatha 10/10❤", 8.0));
		look(2_000L, tag(10, "[Lv181] Scatha 2/10❤", 8.0));
		look(5_000L);
		ends("scatha KILLED");
	}

	@Test
	void aStonewormIsNoScatha() {
		watch.watch("Scatha", "scatha", now, true);
		look(5_000L, tag(9, "[Lv175] Stoneworm 2/5❤", 8.0));
		look(15_000L);
		ends("scatha UNSEEN");
	}
}
