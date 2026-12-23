package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class TikiTowerTest {
	@Test
	void theDropDecidesHowHighYouClimb() {
		for (int level = 1; level <= TikiTower.ROWS; level++) {
			for (long seed = 0; seed < 300; seed++) {
				TikiTower tower = TikiTower.deal(level, seed);
				assertEquals(Math.min(level + 1, TikiTower.ROWS), tower.rowsPlayed);
				int climbed = 0;
				for (int row = 0; row < tower.rowsPlayed; row++) {
					if (tower.climbs(row)) {
						climbed++;
					}
				}
				assertEquals(level, climbed, "level " + level + ", seed " + seed);
			}
		}
	}

	@Test
	void everyRowAboveTheFirstHasOneWayUp() {
		for (long seed = 0; seed < 300; seed++) {
			TikiTower tower = TikiTower.deal(4, seed);
			for (int row = 1; row < TikiTower.ROWS; row++) {
				int ways = 0;
				for (int box = 0; box < TikiTower.BOXES; box++) {
					if (tower.eye[row][box] == tower.eye[0][tower.pick[0]] && tower.aura[row][box] == tower.aura[0][tower.pick[0]]) {
						ways++;
					}
				}
				assertEquals(1, ways, "row " + row + " must have exactly one box (25 %) that lets you climb");
			}
		}
	}

	@Test
	void climbingMeansTheSameEyesAndTheDyeTheSameAura() {
		for (int level = 1; level <= TikiTower.ROWS; level++) {
			for (long seed = 0; seed < 300; seed++) {
				TikiTower tower = TikiTower.deal(level, seed);
				for (int row = 1; row < tower.rowsPlayed; row++) {
					int picked = tower.pick[row];
					boolean sameEyes = tower.eye[row][picked] == tower.eye[0][tower.pick[0]];
					if (tower.climbs(row)) {
						assertTrue(sameEyes);
						assertEquals(tower.safe[row], picked);
					} else if (tower.miss == TikiTower.Miss.AURA) {
						assertTrue(sameEyes, "an aura miss keeps the eyes");
						assertNotEquals(tower.aura[0][tower.pick[0]], tower.aura[row][picked]);
					} else {
						assertFalse(sameEyes, "a miss shows other eyes");
					}
				}
				if (level == TikiTower.ROWS) {
					assertEquals(TikiTower.Miss.NONE, tower.miss);
					for (int row = 0; row < TikiTower.ROWS; row++) {
						assertEquals(0, tower.aura[row][tower.pick[row]], "the Dye tower shines aquamarine all the way up");
					}
				}
			}
		}
	}

	@Test
	void aTikiMaskSometimesMissesByTheAuraAlone() {
		int aura = 0;
		int eyes = 0;
		for (long seed = 0; seed < 200; seed++) {
			TikiTower tower = TikiTower.deal(3, seed);
			if (tower.miss == TikiTower.Miss.AURA) {
				aura++;
			} else {
				eyes++;
			}
		}
		assertTrue(aura > 40 && eyes > 40, aura + " / " + eyes);
		assertEquals(TikiTower.Miss.EYES, TikiTower.deal(1, 5).miss);
	}

	@Test
	void sameSeedSameTower() {
		TikiTower a = TikiTower.deal(2, 42);
		TikiTower b = TikiTower.deal(2, 42);
		for (int row = 0; row < TikiTower.ROWS; row++) {
			assertEquals(a.pick[row], b.pick[row]);
			for (int box = 0; box < TikiTower.BOXES; box++) {
				assertEquals(a.eye[row][box], b.eye[row][box]);
			}
		}
		assertEquals(1, TikiTower.deal(-3, 1).level);
		assertEquals(4, TikiTower.deal(9, 1).level);
	}

	@Test
	void theDrumComesWithTheTowerAndThenKeepsTheClimbGoing() {
		for (int step = -4; step < TikiBeat.CLIMB; step++) {
			assertEquals(step == TikiBeat.RISE, TikiBeat.kick(step), "step " + step);
		}
		assertTrue(TikiBeat.kick(TikiBeat.CLIMB), "the drums begin with the first row");
		for (int half = 0; half < 8; half++) {
			assertTrue(TikiBeat.kick(TikiBeat.CLIMB + 8 * half) || half % 4 == 3, "no drum on half bar " + half);
		}
		assertEquals(1.2F, TikiBeat.RISE * TikiBeat.STEP, 1.0E-6F);
		assertEquals(1.0F, TikiBeat.pitch(12), 1.0E-6F);
		assertEquals(2.0F, TikiBeat.pitch(30), 1.0E-6F);
	}

	@Test
	void theDrumOfTheMusicAndOfTheFilmAreTheSame() throws IOException {
		String script = Files.readString(Path.of("music/tiki_lagoon.py"));
		StringBuilder kicks = new StringBuilder();
		for (int step = 0; step < 32; step++) {
			if (TikiBeat.kick(TikiBeat.CLIMB + step)) {
				kicks.append(kicks.isEmpty() ? "" : ", ").append(step);
			}
		}
		assertTrue(script.contains("KICKS = [" + kicks + "]"), "the film pulses on " + kicks);
	}

	@Test
	void theOwnMusicIsVorbisAndOtherFilesAreTold() throws IOException {
		byte[] own = Files.readAllBytes(Path.of("src/main/resources/assets/rngdropfx/sounds/tiki_lagoon.ogg"));
		assertTrue(TikiSong.isVorbis(own));
		assertTrue(TikiSong.isVorbis(java.util.Arrays.copyOf(own, 64)));
		assertFalse(TikiSong.isVorbis("ID3 an mp3 with another name".getBytes(StandardCharsets.ISO_8859_1)));
		assertFalse(TikiSong.isVorbis("OggS\0\0\0\0OpusHead".getBytes(StandardCharsets.ISO_8859_1)));
		assertFalse(TikiSong.isVorbis(new byte[0]));
	}
}
