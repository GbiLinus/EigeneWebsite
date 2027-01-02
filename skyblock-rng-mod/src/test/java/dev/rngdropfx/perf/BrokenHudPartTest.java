package dev.rngdropfx.perf;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;

import dev.rngdropfx.Guard;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import org.junit.jupiter.api.Test;

class BrokenHudPartTest {
	@Test
	void aHudPartThatFailsIsLeftOutForAWhile() {
		AtomicInteger drawn = new AtomicInteger();
		HudElement element = ModProfiler.measured(ModProfiler.Part.MENU, (graphics, deltaTracker) -> {
			drawn.incrementAndGet();
			throw new IllegalStateException("on purpose, for the test");
		});
		for (int i = 0; i < 5; i++) {
			assertDoesNotThrow(() -> element.extractRenderState(null, null));
		}
		assertEquals(1, drawn.get());
	}

	@Test
	void aPartThatFailsDoesNotStopTheNext() {
		assertFalse(Guard.run("test part", () -> {
			throw new IllegalStateException("on purpose, for the test");
		}));
		AtomicInteger done = new AtomicInteger();
		assertTrue(Guard.run("the next one", done::incrementAndGet));
		assertEquals(1, done.get());
		assertTrue(Guard.failures().contains("test part"));
	}
}
