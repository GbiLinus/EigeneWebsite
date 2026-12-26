package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

class PhoenixRebirthTest {
	private static SceneClock clock() {
		return new SceneClock(PhoenixRebirth.PARTS, PhoenixRebirth.LENGTHS, PhoenixRebirth.REVEAL, 2.4F);
	}

	private static float length() {
		float length = 0.0F;
		for (float part : PhoenixRebirth.LENGTHS) {
			length += part;
		}
		return length;
	}

	@Test
	void thePartsFitTheStory() {
		SceneClock clock = clock();
		assertEquals(PhoenixRebirth.PARTS.length, PhoenixRebirth.LENGTHS.length);
		for (int part = 0; part < PhoenixRebirth.PARTS.length; part++) {
			assertEquals(PhoenixRebirth.PARTS[part], clock.phaseAt(clock.start(part) + 0.01F));
		}
		double[][] starts = {{clock.indexOf("BIRTH"), PhoenixStory.OPEN}, {clock.indexOf("FEED"), PhoenixStory.NEAR}, {clock.indexOf("COLLAPSE"), PhoenixStory.FALL},
				{clock.indexOf("NOVA"), PhoenixStory.NOVA}, {clock.indexOf("REBIRTH"), PhoenixStory.BIRTH}, {PhoenixRebirth.REVEAL, PhoenixStory.DROP},
				{PhoenixRebirth.OUTRO, PhoenixStory.LEAVE}};
		for (double[] start : starts) {
			assertEquals(start[1], PhoenixRebirth.story(clock, Float.MAX_VALUE, clock.start((int) start[0])), 1.0E-4, PhoenixRebirth.PARTS[(int) start[0]]);
		}
		assertTrue(length() > 2.0F * new PhoenixTimeline().duration(), "only " + length() + " seconds");
		assertFalse(clock.isDone(length() - 0.05F));
		assertTrue(clock.isDone(length() + 0.05F));
	}

	@Test
	void theStoryNeverRunsBackwards() {
		double before = 0.0;
		for (float t = 0.0F; t < length(); t += 0.02F) {
			double now = PhoenixRebirth.story(clock(), Float.MAX_VALUE, t);
			assertTrue(now >= before && now - before < 0.05, "at " + t);
			before = now;
		}
	}

	@Test
	void aHurriedRevealRunsFasterToTheSameEnd() {
		SceneClock clock = clock();
		float hurried = clock.start(PhoenixRebirth.REVEAL) + 1.0F;
		clock.hurry(hurried);
		float leave = clock.start(PhoenixRebirth.OUTRO);
		assertTrue(leave < clock.start(PhoenixRebirth.REVEAL) + 3.0F);
		double before = PhoenixRebirth.story(clock, hurried, hurried - 0.02F);
		for (float t = hurried; t < leave + 1.0F; t += 0.02F) {
			double now = PhoenixRebirth.story(clock, hurried, t);
			assertTrue(now >= before && now - before < 0.12, "it jumps at " + t + " from " + before + " to " + now);
			before = now;
		}
		assertEquals(PhoenixStory.LEAVE, PhoenixRebirth.story(clock, hurried, leave), 1.0E-4);
	}

	@Test
	void itsMusicIsThere() {
		assertTrue(Files.exists(Path.of("src/main/resources/assets/rngdropfx/sounds", PhoenixRebirth.MUSIC + ".ogg")));
	}

	/** The film was approved as a draft, made by the scripts in {@code film/phoenix}. The mod has to compute the same one. */
	@Test
	void itIsTheFilmOfTheDraft() throws IOException {
		int lines = 0;
		for (String line : Files.readAllLines(Path.of("src/test/resources/phoenix_film.txt"))) {
			String[] words = line.split(" ");
			double t = Double.parseDouble(words[1]);
			double[] draft = Arrays.stream(words).skip(2).mapToDouble(Double::parseDouble).toArray();
			double[] mod = numbers(words[0], t);
			assertEquals(draft.length, mod.length, words[0] + " at " + t);
			for (int i = 0; i < draft.length; i++) {
				assertEquals(draft[i], mod[i], 2.0E-4 * Math.max(1.0, Math.abs(draft[i])), words[0] + " at " + t + ", number " + i);
			}
			lines++;
		}
		assertTrue(lines > 150);
	}

	private static double[] numbers(String what, double t) {
		PhoenixStory.Look look = PhoenixStory.look(t);
		PhoenixStory.Bird bird = PhoenixStory.bird(t);
		switch (what) {
			case "camera" -> {
				PhoenixStory.Camera camera = PhoenixStory.camera(t);
				double[] all = Arrays.copyOf(new PhoenixStory.Camera(camera.eye(), camera.target(), camera.fov(), 0.0).basis(), 14);
				System.arraycopy(camera.eye(), 0, all, 9, 3);
				all[12] = camera.fov();
				all[13] = camera.roll();
				return all;
			}
			case "bird" -> {
				assertNotNull(bird);
				return new double[] {bird.at()[0], bird.at()[1], bird.at()[2], bird.forward()[0], bird.forward()[1], bird.forward()[2], bird.bank(), bird.grown()};
			}
			case "boxes" -> {
				PhoenixModel model = new PhoenixModel();
				model.build(bird.pose());
				assertEquals(PhoenixModel.BOXES, model.boxes());
				int rows = (PhoenixModel.BOXES + 12) / 13;
				double[] all = new double[rows * 15];
				for (int row = 0; row < rows; row++) {
					int at = row * 13 * PhoenixModel.ROW;
					for (int k = 0; k < 14; k++) {
						all[row * 14 + k] = model.rows[at + k];
					}
					all[rows * 14 + row] = model.rows[at + PhoenixModel.ORDER];
				}
				return all;
			}
			case "hole" -> {
				return look.hole > 0.0F ? new double[] {look.hole, look.ring, look.ringWhite, look.beams} : new double[4];
			}
			case "light" -> {
				return new double[] {look.light, look.bloom, look.shafts, look.flare, look.white, look.exposure, look.heat, look.glow, bird == null ? 1.0 : look.aura};
			}
			case "shutter" -> {
				return new double[] {PhoenixStory.shutter(t)};
			}
			case "glows" -> {
				double[] all = new double[look.lights * 7];
				for (int i = 0; i < all.length; i++) {
					all[i] = look.glows[i / 7][i % 7];
				}
				return all;
			}
			case "shock" -> {
				return look.shock > 0.001F ? new double[] {look.shock, look.shockX, look.shockY, look.shockRadius} : new double[] {0.0, 0.5, 0.5, 0.0};
			}
			default -> throw new IllegalArgumentException(what);
		}
	}

	@Test
	void thereAreEmbersOnlyWhereTheyBelong() {
		PhoenixEmbers.Rows rows = new PhoenixEmbers.Rows();
		PhoenixEmbers.get().at(1.0, 1.0, rows);
		assertEquals(0, rows.count, "embers in the dark");
		for (double t = 3.0; t < 28.0; t += 0.05) {
			PhoenixEmbers.get().at(t, 1.0, rows);
			assertTrue(rows.count <= PhoenixEmbers.MOST);
			for (int i = 0; i < rows.count * PhoenixEmbers.ROW; i++) {
				assertTrue(Float.isFinite(rows.rows[i]), "ember " + i / PhoenixEmbers.ROW + ", number " + i % PhoenixEmbers.ROW + " at " + t);
			}
		}
		PhoenixEmbers.get().at(7.2, 1.0, rows);
		int all = rows.count;
		PhoenixEmbers.get().at(7.2, 0.5, rows);
		assertTrue(all > 500 && rows.count < 0.7 * all, all + " embers, and " + rows.count + " when half of them are enough");
	}
}
