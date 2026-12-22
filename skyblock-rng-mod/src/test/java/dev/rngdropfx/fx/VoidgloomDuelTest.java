package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.VoidgloomStyle;
import org.junit.jupiter.api.Test;

class VoidgloomDuelTest {
	@Test
	void theClashHoldsStillOnEveryStroke() {
		TimeWarp clash = VoidgloomDuel.clashWarp();
		for (int i = 0; i < VoidgloomDuel.STROKES.length; i++) {
			float hit = VoidgloomDuel.clashFilmTime(i);
			assertEquals(VoidgloomDuel.STROKES[i], clash.story(hit), 0.003F, "stroke " + i + " lands when its sound does");
			assertEquals(VoidgloomDuel.STROKES[i], clash.story(hit + VoidgloomDuel.HOLD), 0.003F, "and the picture holds");
			assertTrue(clash.story(hit + VoidgloomDuel.HOLD + 0.05F) > VoidgloomDuel.STROKES[i] + 0.04F, "then the fight goes on");
		}
	}

	@Test
	void soundsFindTheFilmTimeOfTheAction() {
		TimeWarp clash = VoidgloomDuel.clashWarp();
		for (float story = 0.0F; story < 1.2F; story += 0.05F) {
			assertEquals(story, clash.story(VoidgloomDuel.inverse(story)), 0.003F);
		}
	}

	@Test
	void theStyleIsAChoiceWithTheAnimeFirst() {
		RngConfig config = new RngConfig();
		assertEquals(VoidgloomStyle.ANIME, config.voidgloomStyleValue());
		config.voidgloomStyle = "classic";
		assertEquals(VoidgloomStyle.CLASSIC, config.voidgloomStyleValue());
		config.voidgloomStyle = "Cinema";
		assertEquals(VoidgloomStyle.CINEMA, config.voidgloomStyleValue());
		config.voidgloomStyle = "something newer";
		assertEquals(VoidgloomStyle.ANIME, config.voidgloomStyleValue());
		assertEquals(VoidgloomStyle.CLASSIC, VoidgloomStyle.parse(null, VoidgloomStyle.CLASSIC));
	}
}
