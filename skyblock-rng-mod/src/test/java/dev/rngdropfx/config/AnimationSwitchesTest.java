package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class AnimationSwitchesTest {
	@Test
	void defaultsHideChatForTheBigAnimationsAndPlayThePhoenixFullscreen() {
		RngConfig config = new RngConfig();
		assertTrue(config.isFullscreen(AnimationKind.PHOENIX));
		assertFalse(config.isFullscreen(AnimationKind.CRASH));
		assertFalse(config.isFullscreen(AnimationKind.BANNER));
		assertFalse(config.hidesChat(AnimationKind.BANNER));
		for (AnimationKind kind : AnimationKind.values()) {
			if (kind != AnimationKind.BANNER) {
				assertTrue(config.hidesChat(kind), kind.name());
			}
		}
	}

	@Test
	void switchesAreKeptPerAnimation() {
		RngConfig config = new RngConfig();
		config.setFullscreen(AnimationKind.CRASH, true);
		config.setHideChat(AnimationKind.PLINKO, false);
		assertTrue(config.isFullscreen(AnimationKind.CRASH));
		assertFalse(config.isFullscreen(AnimationKind.CUTSCENE));
		assertFalse(config.hidesChat(AnimationKind.PLINKO));
		assertTrue(config.hidesChat(AnimationKind.MOVIE));
	}

	@Test
	void theTikiFilmFillsTheScreenOnceAfterTheUpdate() {
		RngConfig config = new RngConfig();
		config.setFullscreen(AnimationKind.TIKI, false);
		config.setFullscreen(AnimationKind.SCATHA, false);
		config.repairValues();
		assertTrue(config.isFullscreen(AnimationKind.TIKI));
		assertFalse(config.isFullscreen(AnimationKind.SCATHA));
		// From then on the player's own switch counts.
		config.setFullscreen(AnimationKind.TIKI, false);
		config.repairValues();
		assertFalse(config.isFullscreen(AnimationKind.TIKI));
	}

	@Test
	void missingMapsFallBackToTheDefaults() {
		RngConfig config = new RngConfig();
		config.fullscreen = null;
		config.hideChat = null;
		assertTrue(config.isFullscreen(AnimationKind.PHOENIX));
		assertTrue(config.hidesChat(AnimationKind.CRASH));
		config.setFullscreen(AnimationKind.BANNER, true);
		assertTrue(config.isFullscreen(AnimationKind.BANNER));
	}

	@Test
	void repairKeepsKnownValuesAndDropsUnknownKeys() {
		Map<String, Boolean> broken = new HashMap<>();
		broken.put("CRASH", true);
		broken.put("NOPE", true);
		broken.put("PHOENIX", null);
		Map<String, Boolean> repaired = RngConfig.repairSwitches(broken, true);
		List<String> order = new ArrayList<>();
		for (AnimationKind kind : AnimationKind.values()) {
			order.add(kind.id());
		}
		assertEquals(order, new ArrayList<>(repaired.keySet()));
		assertTrue(repaired.get("CRASH"));
		assertTrue(repaired.get("PHOENIX"));
		assertFalse(repaired.get("BANNER"));

		Map<String, Boolean> fresh = RngConfig.repairSwitches(null, false);
		assertFalse(fresh.get("BANNER"));
		assertTrue(fresh.get("CUTSCENE"));
	}

	@Test
	void theKeyTurnsEverySceneButNotTheBanner() {
		RngConfig config = new RngConfig();
		// Some are big by default: the first press makes all of them small.
		assertFalse(config.toggleFullscreen(null));
		for (AnimationKind kind : AnimationKind.values()) {
			assertFalse(config.isFullscreen(kind));
		}
		assertTrue(config.toggleFullscreen(null));
		for (AnimationKind kind : AnimationKind.values()) {
			assertEquals(kind != AnimationKind.BANNER, config.isFullscreen(kind));
		}
		// The scene that plays decides, whatever the others are.
		config.setFullscreen(AnimationKind.PLINKO, false);
		assertTrue(config.toggleFullscreen(AnimationKind.PLINKO));
		assertTrue(config.isFullscreen(AnimationKind.PLINKO));
	}
}
