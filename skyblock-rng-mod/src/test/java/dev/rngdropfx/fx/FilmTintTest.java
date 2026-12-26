package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.function.IntBinaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** No green veil over the films: the shaders cannot make one any more, and if it comes back the mod sees it. */
class FilmTintTest {
	private static final int WIDTH = 32;
	private static final int HEIGHT = 18;

	/** A picture with light and shade in the given colour, the same every time. */
	private static int[] scene(int red, int green, int blue) {
		Random random = new Random(7L);
		int[] rgb = new int[WIDTH * HEIGHT * 3];
		for (int i = 0; i < WIDTH * HEIGHT; i++) {
			double light = 0.45 + 0.8 * (i % WIDTH) / WIDTH + 0.5 * Math.sin(i / WIDTH * 0.7) + 0.2 * random.nextDouble();
			rgb[i * 3] = clamp(red * light + 12 * random.nextDouble());
			rgb[i * 3 + 1] = clamp(green * light + 12 * random.nextDouble());
			rgb[i * 3 + 2] = clamp(blue * light + 12 * random.nextDouble());
		}
		return rgb;
	}

	private static int clamp(double value) {
		return (int) Math.max(0, Math.min(255, Math.round(value)));
	}

	/** Each colour through the same function: (channel, value) to value. */
	private static int[] through(int[] rgb, IntBinaryOperator change) {
		int[] out = new int[rgb.length];
		for (int i = 0; i < rgb.length; i++) {
			out[i] = clamp(change.applyAsInt(i % 3, rgb[i]));
		}
		return out;
	}

	/** Lays a colour over the picture, as much of it as {@code alpha} says. */
	private static int[] under(int[] rgb, int color, double alpha) {
		return through(rgb, (channel, value) -> (int) Math.round(value * (1.0 - alpha) + (color >> 16 - 8 * channel & 255) * alpha));
	}

	/**
	 * The colours of the films' pictures: Scatha, Tiki by night and by lantern light, Revenant, the Voidgloom films, the
	 * Phoenix, the Tarantula in her cave and when the cocoon bursts.
	 */
	@ParameterizedTest
	@CsvSource({"122,97,167", "69,53,93", "94,122,145", "108,86,56", "88,80,90", "72,55,70", "133,81,164", "118,60,40", "62,63,94", "149,105,98"})
	void theVeilIsSeenOnEveryFilm(int red, int green, int blue) {
		int[] scene = scene(red, green, blue);
		// Half of the red, all of the green, none of the blue: what the players saw.
		int[] veiled = through(scene, (channel, value) -> channel == 0 ? value / 2 : channel == 1 ? value : 0);
		assertTrue(FilmTint.inFilm(scene, scene) < 1.1F);
		assertTrue(FilmTint.inFilm(scene, veiled) > FilmTint.FAULT, "in the film: " + FilmTint.inFilm(scene, veiled));
		assertEquals(1.0F, FilmTint.onScreen(scene, scene), 0.01F);
		assertTrue(FilmTint.onScreen(scene, veiled) > FilmTint.FAULT, "on the screen: " + FilmTint.onScreen(scene, veiled));
	}

	@ParameterizedTest
	@CsvSource({"122,97,167", "94,122,145", "108,86,56", "72,55,70"})
	void aThinGreenLayerIsSeenOnTheScreen(int red, int green, int blue) {
		int[] film = scene(red, green, blue);
		assertTrue(FilmTint.onScreen(film, under(film, 0x00FF00, 0.2)) > FilmTint.FAULT);
	}

	/** A film may flash up in any colour but green, and fade. */
	@ParameterizedTest
	@CsvSource({"FFFFFF,0.6", "FFFFFF,0.3", "000000,0.5", "FF2020,0.4", "FFD27A,0.35", "9A5CFF,0.4", "7FD8FF,0.3"})
	void flashesAreNoVeil(String color, double alpha) {
		int[] scene = scene(122, 97, 167);
		int[] flash = under(scene, Integer.parseInt(color, 16), alpha);
		assertTrue(FilmTint.inFilm(scene, flash) < FilmTint.FAULT, "in the film: " + FilmTint.inFilm(scene, flash));
		assertTrue(FilmTint.onScreen(scene, flash) < FilmTint.FAULT, "on the screen: " + FilmTint.onScreen(scene, flash));
	}

	/** A chat, a scoreboard with green lines and a hotbar cover a third of the film. */
	@Test
	void whatLiesOverAPartOfTheFilmDoesNotCount() {
		int[] film = scene(122, 97, 167);
		int[] screen = film.clone();
		int[] veiled = through(film, (channel, value) -> channel == 0 ? value / 2 : channel == 1 ? value : 0);
		for (int i = 0; i < WIDTH * HEIGHT; i++) {
			if (i % WIDTH > WIDTH - 8 || i / WIDTH > HEIGHT - 4) {
				screen[i * 3] = veiled[i * 3] = 20;
				screen[i * 3 + 1] = veiled[i * 3 + 1] = i % 2 == 0 ? 230 : 20;
				screen[i * 3 + 2] = veiled[i * 3 + 2] = 20;
			}
		}
		assertEquals(1.0F, FilmTint.onScreen(film, screen), 0.08F);
		assertTrue(FilmTint.onScreen(film, veiled) > FilmTint.FAULT);
	}

	@Test
	void nothingIsSaidAboutTheDarkOrAboutAnotherPicture() {
		int[] black = new int[WIDTH * HEIGHT * 3];
		int[] film = scene(122, 97, 167);
		assertTrue(Float.isNaN(FilmTint.inFilm(black, black)));
		assertTrue(Float.isNaN(FilmTint.onScreen(black, black)));
		assertTrue(Float.isNaN(FilmTint.inFilm(film, black)));
		// The green world of an island under a menu, turned around: it does not follow the film.
		int[] island = scene(60, 140, 50);
		int[] other = new int[island.length];
		for (int i = 0; i < island.length; i++) {
			other[i] = island[(island.length / 3 - 1 - i / 3) * 3 + i % 3];
		}
		assertTrue(Float.isNaN(FilmTint.onScreen(film, other)), "" + FilmTint.onScreen(film, other));
	}

	/** A step of a film that took anything from the corners' colour could show the film in that colour again. */
	@Test
	void noStepOfAFilmKnowsTheColourOfItsCorners() throws IOException {
		int steps = 0;
		for (Path shader : shaders()) {
			String code = Files.readString(shader);
			String name = shader.getFileName().toString();
			if (code.contains("FilmNumbers") || List.of("film_copy.fsh", "anime_grade.fsh", "anime_paint.fsh").contains(name)) {
				steps++;
				assertFalse(code.contains("vertexColor") || code.contains("ColorModulator"), name);
			}
			if (name.equals("film_show.fsh")) {
				assertEquals(1, code.split("vertexColor\\.", -1).length - 1);
				assertTrue(code.contains("vertexColor.a)"), "the finished film takes only its alpha from the corners");
			}
		}
		assertTrue(steps >= 17, "only " + steps + " steps found");
	}

	/** What the shader language leaves open every graphics card may answer in its own way. */
	@Test
	void theShadersAskNothingThatIsLeftOpen() throws IOException {
		Pattern step = Pattern.compile("smoothstep\\(\\s*([-0-9.]+)\\s*,\\s*([-0-9.]+)\\s*,");
		Pattern square = Pattern.compile("pow\\(\\([^,]*-[^,]*,\\s*2\\.0\\)");
		for (Path shader : shaders()) {
			String code = Files.readString(shader);
			Matcher matcher = step.matcher(code);
			while (matcher.find()) {
				assertTrue(Float.parseFloat(matcher.group(1)) < Float.parseFloat(matcher.group(2)), shader.getFileName() + ": " + matcher.group());
			}
			assertFalse(square.matcher(code).find(), shader.getFileName() + ": the power of a number that may be below zero");
		}
	}

	/** A resource pack may change the game's shader for pictures; a film goes through many steps and would get darker or greener with each. */
	@Test
	void theFilmsUseNoneOfTheGamesPictureShaders() throws IOException {
		for (String folder : List.of("fx", "ui")) {
			try (Stream<Path> files = Files.list(Path.of("src/client/java/dev/rngdropfx", folder))) {
				List<Path> sources = files.filter(file -> file.toString().endsWith(".java")).sorted().toList();
				assertTrue(sources.size() > 5, folder);
				for (Path source : sources) {
					String code = Files.readString(source);
					assertFalse(code.contains("position_tex_color") || code.contains("RenderPipelines.GUI_TEXTURED"), source.getFileName().toString());
				}
			}
		}
	}

	private static List<Path> shaders() throws IOException {
		try {
			URI folder = FilmTintTest.class.getResource("/assets/rngdropfx/shaders/core/film_show.fsh").toURI();
			try (Stream<Path> files = Files.list(Path.of(folder).getParent())) {
				List<Path> shaders = files.filter(file -> file.toString().endsWith(".fsh")).sorted().toList();
				assertTrue(shaders.size() > 20);
				return shaders;
			}
		} catch (URISyntaxException e) {
			throw new IOException(e);
		}
	}
}
