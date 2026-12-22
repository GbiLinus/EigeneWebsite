package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.VoidgloomStyle;
import org.junit.jupiter.api.Test;

class VoidgloomAnimeTest {
	@Test
	void theClashHoldsStillOnEveryStroke() {
		TimeWarp clash = VoidgloomAnime.clashWarp();
		for (int i = 0; i < VoidgloomAnime.STROKES.length; i++) {
			float hit = VoidgloomAnime.clashFilmTime(i);
			assertEquals(VoidgloomAnime.STROKES[i], clash.story(hit), 0.003F, "stroke " + i + " lands when its sound does");
			assertEquals(VoidgloomAnime.STROKES[i], clash.story(hit + VoidgloomAnime.HOLD), 0.003F, "and the picture holds");
			assertTrue(clash.story(hit + VoidgloomAnime.HOLD + 0.05F) > VoidgloomAnime.STROKES[i] + 0.04F, "then the fight goes on");
		}
	}

	@Test
	void soundsFindTheFilmTimeOfTheAction() {
		TimeWarp clash = VoidgloomAnime.clashWarp();
		for (float story = 0.0F; story < 1.2F; story += 0.05F) {
			assertEquals(story, clash.story(VoidgloomAnime.inverse(story)), 0.003F);
		}
	}

	@Test
	void theStyleIsAChoiceWithTheAnimeFirst() {
		RngConfig config = new RngConfig();
		assertEquals(VoidgloomStyle.ANIME, config.voidgloomStyleValue());
		config.voidgloomStyle = "classic";
		assertEquals(VoidgloomStyle.CLASSIC, config.voidgloomStyleValue());
		config.voidgloomStyle = "something newer";
		assertEquals(VoidgloomStyle.ANIME, config.voidgloomStyleValue());
		assertEquals(VoidgloomStyle.CLASSIC, VoidgloomStyle.parse(null, VoidgloomStyle.CLASSIC));
	}
}
