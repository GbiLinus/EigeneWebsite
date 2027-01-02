package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

import dev.rngdropfx.config.RngConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The films fill the screen, have no black holes and no green veil. */
class FilmPictureTest {
	@ParameterizedTest
	@CsvSource({"1920,1080", "854,480", "427,240", "1280,660", "1720,720", "3440,1440", "960,720", "1080,1920", "2560,1600", "320,241"})
	void thePictureCoversEveryWindow(int width, int height) {
		SceneFrame frame = SceneFrame.cover(width, height);
		assertTrue(frame.screenX(0.0F) <= 0.01F && frame.screenY(0.0F) <= 0.01F);
		assertTrue(frame.screenX(SceneFrame.WIDTH) >= width - 0.01F && frame.screenY(SceneFrame.HEIGHT) >= height - 0.01F);
	}

	@ParameterizedTest
	@CsvSource({"1920,1080", "1280,660", "3440,1440", "960,720", "1080,1920"})
	void titlesStayOnTheScreen(int width, int height) {
		SceneFrame frame = SceneFrame.cover(width, height);
		float halfWidth = SceneFrame.WIDTH / 2.0F * frame.whole * frame.scale;
		float halfHeight = SceneFrame.HEIGHT / 2.0F * frame.whole * frame.scale;
		assertTrue(halfWidth <= width / 2.0F + 0.01F && halfHeight <= height / 2.0F + 0.01F);
	}

	/** What lies over the picture knows how far it may reach: to the edges of the screen, not only of the stage. */
	@ParameterizedTest
	@CsvSource({"1920,1080", "1280,660", "3440,1440", "960,720", "1080,1920"})
	void fillsReachTheEdges(int width, int height) {
		SceneFrame frame = SceneFrame.fit(width, height, true);
		assertTrue(frame.screenX(frame.seenLeft) <= 0.01F && frame.screenY(frame.seenTop) <= 0.01F);
		assertTrue(frame.screenX(frame.seenRight) >= width - 0.01F && frame.screenY(frame.seenBottom) >= height - 0.01F);
	}

	@Test
	void blackBarsOnlyIfWanted() {
		assertFalse(new RngConfig().cinemaBars);
		boolean before = RngConfig.get().cinemaBars;
		try {
			RngConfig.get().cinemaBars = false;
			assertEquals(0.0F, SceneFrame.bar(20.0F));
			RngConfig.get().cinemaBars = true;
			assertEquals(20.0F, SceneFrame.bar(20.0F));
		} finally {
			RngConfig.get().cinemaBars = before;
		}
	}

	/** The glow at the edges of the screen for a jackpot. */
	@Test
	void theJackpotGlowIsNeverGreen() {
		for (float time = 0.0F; time < 8.0F; time += 0.05F) {
			int color = DropAnimation.festive(time);
			assertTrue((color >> 16 & 255) >= (color >> 8 & 255), Integer.toHexString(color) + " at " + time);
		}
	}

	/** The surround of the slots, the crash, the board and the banner in fullscreen, whatever their colour. */
	@ParameterizedTest
	@ValueSource(ints = {0x000000, 0xFFFFFF, 0xFF3B4E, 0x55FF55, 0xFFD700, 0xAA00AA})
	void theFullscreenStageIsNeverBlack(int accent) {
		assertTrue(brightest(FullscreenStage.high(accent)) >= 40, Integer.toHexString(FullscreenStage.high(accent)));
		assertTrue(brightest(FullscreenStage.low(accent)) >= 60, Integer.toHexString(FullscreenStage.low(accent)));
	}

	@Test
	void darkSkinsAreLiftedAndBrightOnesStay() {
		assertEquals(0xFFC08040, BrightSkin.lifted(0xFFC08040));
		for (int argb : new int[] {0xFF000000, 0xFF0A0A14, 0xFF101018, 0xFF1A0508, 0xFF202030}) {
			int lifted = BrightSkin.lifted(argb);
			assertEquals(0xFF, lifted >>> 24);
			assertTrue(brightest(lifted) >= BrightSkin.FLOOR - 1, Integer.toHexString(argb) + " " + Integer.toHexString(lifted));
			assertTrue(brightest(lifted) <= BrightSkin.DARK);
		}
		// What cannot be seen stays invisible.
		assertEquals(0, BrightSkin.lifted(0x00000000) >>> 24);
	}

	private static int brightest(int argb) {
		return Math.max(argb >> 16 & 255, Math.max(argb >> 8 & 255, argb & 255));
	}

	/** The sets of the films: no spot may be as dark as a hole. Before 6.2 the darkest ones were between 7 and 41, and at
	 * 61 the walls of the Scatha still looked like holes once the film was graded. */
	@ParameterizedTest
	@ValueSource(strings = {"scatha_head", "scatha_flight", "scatha_lair", "scatha_scope", "tiki_wide", "tiki_row1", "tiki_row2", "tiki_row3", "tiki_row4",
			"inferno_wide", "inferno_table", "inferno_first", "inferno_edge", "inferno_top"})
	void theSetsHaveNoHoles(String plate) throws IOException {
		BufferedImage picture = plate(plate);
		int step = picture.getWidth() / 96;
		for (int y = 0; y + step <= picture.getHeight(); y += step) {
			for (int x = 0; x + step <= picture.getWidth(); x += step) {
				int sum = 0;
				for (int k = 0; k < step * step; k++) {
					sum += brightest(picture.getRGB(x + k % step, y + k / step));
				}
				assertTrue(sum / (step * step) >= (plate.startsWith("scatha") ? 80 : 38), plate + ": dark spot of brightness " + sum / (step * step) + " at " + x + ", " + y);
			}
		}
	}

	/** Green may be the colour of a thing in the picture, but not of the whole picture. */
	@ParameterizedTest
	@ValueSource(strings = {"scatha_head", "scatha_flight", "scatha_lair", "scatha_scope", "tiki_wide", "tiki_row1", "tiki_row2", "tiki_row3", "tiki_row4",
			"inferno_wide", "inferno_table", "inferno_first", "inferno_edge", "inferno_top"})
	void noGreenVeil(String plate) throws IOException {
		BufferedImage picture = plate(plate);
		long red = 0;
		long green = 0;
		long blue = 0;
		int greenish = 0;
		int seen = 0;
		for (int y = 0; y < picture.getHeight(); y += 3) {
			for (int x = 0; x < picture.getWidth(); x += 3) {
				int rgb = picture.getRGB(x, y);
				int r = rgb >> 16 & 255;
				int g = rgb >> 8 & 255;
				int b = rgb & 255;
				red += r;
				green += g;
				blue += b;
				seen++;
				greenish += g > Math.max(r, b) + 10 ? 1 : 0;
			}
		}
		// Before 6.2 up to 9 % of the picture was green.
		assertTrue(green <= Math.max(red, blue), plate + ": green is the strongest colour");
		assertTrue(greenish * 200L <= seen, plate + ": " + greenish * 100 / seen + " % of it is green");
	}

	private static BufferedImage plate(String name) throws IOException {
		try (InputStream in = FilmPictureTest.class.getResourceAsStream("/assets/rngdropfx/textures/baked/plates/" + name + ".jpg")) {
			return ImageIO.read(in);
		}
	}
}
