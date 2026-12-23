package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class PhoenixRebirthTest {
	private static SceneClock clock() {
		return new SceneClock(PhoenixRebirth.PARTS, PhoenixRebirth.LENGTHS, PhoenixRebirth.REVEAL, 2.4F);
	}

	@Test
	void theFilmGoesFromTheFlightOverTheSingularityToTheRebirth() {
		SceneClock clock = clock();
		assertEquals(PhoenixRebirth.PARTS.length, PhoenixRebirth.LENGTHS.length);
		for (int part = 0; part < PhoenixRebirth.PARTS.length; part++) {
			assertEquals(PhoenixRebirth.PARTS[part], clock.phaseAt(clock.start(part) + 0.01F));
		}
		assertTrue(clock.start(PhoenixRebirth.FLIGHT) < clock.start(PhoenixRebirth.BIRTH));
		assertTrue(clock.start(PhoenixRebirth.BIRTH) < clock.start(PhoenixRebirth.NOVA));
		assertTrue(clock.start(PhoenixRebirth.NOVA) < clock.start(PhoenixRebirth.REBIRTH));
	}

	@Test
	void itIsMuchLongerThanTheFlight() {
		float length = 0.0F;
		for (float part : PhoenixRebirth.LENGTHS) {
			length += part;
		}
		assertTrue(length > 2.0F * new PhoenixTimeline().duration(), "only " + length + " seconds");
		assertFalse(clock().isDone(length - 0.05F));
		assertTrue(clock().isDone(length + 0.05F));
	}

	@Test
	void everyPieceOfItsMusicIsThere() {
		for (String name : List.of("phoenix_flight", "phoenix_singularity", "phoenix_rebirth")) {
			assertTrue(Files.exists(Path.of("src/main/resources/assets/rngdropfx/sounds", name + ".ogg")), name);
		}
	}
}
