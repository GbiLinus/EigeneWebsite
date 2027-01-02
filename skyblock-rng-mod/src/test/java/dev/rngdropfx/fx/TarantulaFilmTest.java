package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The film of the Tarantula Broodfather, as far as it can be worked out without a graphics card. */
class TarantulaFilmTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/rngdropfx");

	private static SceneClock clock() {
		return new SceneClock(TarantulaAnimation.PARTS, TarantulaAnimation.lengths(), TarantulaAnimation.REVEAL, 2.4F);
	}

	@Test
	void thePartsFitTheStory() {
		SceneClock clock = clock();
		double[][] starts = {{0, 0.0}, {1, TarantulaStory.TEARS[0]}, {TarantulaAnimation.REVEAL, TarantulaStory.BURST}, {TarantulaAnimation.OUTRO, TarantulaStory.LEAVE}};
		assertEquals(TarantulaAnimation.PARTS.length, starts.length);
		for (double[] start : starts) {
			int part = (int) start[0];
			assertEquals(start[1], TarantulaAnimation.story(clock, Float.MAX_VALUE, clock.start(part)), 1.0E-4, TarantulaAnimation.PARTS[part]);
			assertEquals(TarantulaAnimation.PARTS[part], clock.phaseAt(clock.start(part) + 0.01F));
		}
		assertFalse(clock.isDone((float) TarantulaStory.END - 0.05F));
		assertTrue(clock.isDone((float) TarantulaStory.END + 0.05F));
	}

	@Test
	void theWarmUpRunsThrough() {
		// It runs while the game starts, on a thread of its own: whatever goes wrong there only shows in the log.
		assertDoesNotThrow(TarantulaActors::warmUp);
	}

	@Test
	void theStoryNeverRunsBackwards() {
		SceneClock clock = clock();
		double before = 0.0;
		for (float t = 0.0F; t < TarantulaStory.END; t += 0.02F) {
			double now = TarantulaAnimation.story(clock, Float.MAX_VALUE, t);
			assertTrue(now >= before && now - before < 0.05, "at " + t);
			before = now;
		}
	}

	@Test
	void aHurriedRevealRunsFasterToTheSameEnd() {
		SceneClock clock = clock();
		float hurried = clock.start(TarantulaAnimation.REVEAL) + 1.0F;
		clock.hurry(hurried);
		float leave = clock.start(TarantulaAnimation.OUTRO);
		assertTrue(leave < clock.start(TarantulaAnimation.REVEAL) + 3.0F);
		double before = TarantulaAnimation.story(clock, hurried, hurried - 0.02F);
		for (float t = hurried; t < leave + 1.0F; t += 0.02F) {
			double now = TarantulaAnimation.story(clock, hurried, t);
			assertTrue(now >= before && now - before < 0.12, "it jumps at " + t + " from " + before + " to " + now);
			before = now;
		}
		assertEquals(TarantulaStory.LEAVE, TarantulaAnimation.story(clock, hurried, leave), 1.0E-4);
	}

	/** The last page of a sound file says how many samples there are. */
	@Test
	void itsSoundIsThereAndLongEnough() throws IOException {
		byte[] sound = Files.readAllBytes(ASSETS.resolve("sounds/" + TarantulaAnimation.MUSIC + ".ogg"));
		int page = sound.length - 27;
		while (page > 0 && !(sound[page] == 'O' && sound[page + 1] == 'g' && sound[page + 2] == 'g' && sound[page + 3] == 'S')) {
			page--;
		}
		double seconds = ByteBuffer.wrap(sound).order(ByteOrder.LITTLE_ENDIAN).getLong(page + 6) / 48000.0;
		assertTrue(seconds > TarantulaStory.END && seconds < TarantulaStory.END + 3.0, seconds + " seconds");
	}

	/** By its random number a box is found again a moment later. And it keeps its piece of material, whatever goes before it. */
	@Test
	void everyBoxKeepsANumberOfItsOwn() {
		TarantulaActors actors = new TarantulaActors();
		TarantulaStory.Glow glow = TarantulaStory.Glow.gold(1.3);
		int together = 0;
		int before = 0;
		Set<Float> last = new HashSet<>();
		for (double t = 0.01; t < TarantulaStory.END; t += 1.0 / 60.0) {
			BoxList boxes = actors.build(t, glow);
			Set<Float> numbers = new HashSet<>();
			for (int i = 0; i < boxes.count; i++) {
				assertTrue(numbers.add(boxes.rows[i * BoxList.ROW + BoxList.SEED]), "two boxes have the same number at " + t);
			}
			if (TarantulaStory.cut(t) == TarantulaStory.cut(t - 1.0 / 60.0)) {
				before += Math.min(last.size(), numbers.size());
				last.retainAll(numbers);
				together += last.size();
			}
			last = numbers;
		}
		assertTrue(together > 0.995 * before, "only " + together + " of " + before + " boxes keep their number");
	}

	@Test
	void thereIsRoomForEveryBox() {
		assertTrue(TarantulaCave.set().count <= TarantulaStudio.CAVE, TarantulaCave.set().count + " boxes in the cave");
		TarantulaActors actors = new TarantulaActors();
		for (double much : new double[] {0.45, 1.30}) {
			for (double t = 0.0; t < TarantulaStory.END; t += 0.02) {
				BoxList boxes = actors.build(t, TarantulaStory.Glow.gold(much));
				assertTrue(boxes.count > 100 && boxes.count <= TarantulaStudio.ACTORS, boxes.count + " boxes at " + t);
				assertTrue(actors.solid <= boxes.count, actors.solid + " of " + boxes.count + " at " + t);
				float sum = 0.0F;
				for (int i = 0; i < boxes.count * BoxList.ROW; i++) {
					sum += Math.abs(boxes.rows[i]);
				}
				assertTrue(Float.isFinite(sum), "a box is nowhere at " + t);
			}
		}
	}

	/** Between two cuts nothing may jump: neither the camera nor the cocoon. */
	@Test
	void nothingJumpsWithinAShot() {
		double step = 1.0 / 120.0;
		int cuts = 0;
		for (double t = step; t < TarantulaStory.END; t += step) {
			if (TarantulaStory.cut(t) != TarantulaStory.cut(t - step)) {
				cuts++;
				continue;
			}
			PhoenixStory.Camera a = TarantulaStory.camera(t - step);
			PhoenixStory.Camera b = TarantulaStory.camera(t);
			assertTrue(far(a.eye(), b.eye()) < 0.08, "the camera at " + t + ": " + far(a.eye(), b.eye()));
			assertTrue(far(a.target(), b.target()) < 0.15, "what the camera looks at, at " + t + ": " + far(a.target(), b.target()));
			assertTrue(far(TarantulaStory.cocoonPlace(t - step), TarantulaStory.cocoonPlace(t)) < 0.05, "the cocoon at " + t);
		}
		assertEquals(1, cuts);
	}

	/** The same for what they are made of: a jump is far more way in one step than in the steps before and after it. */
	@Test
	void nothingJumpsAsAWhole() {
		TarantulaActors actors = new TarantulaActors();
		TarantulaStory.Glow glow = TarantulaStory.Glow.gold(1.3);
		double step = 1.0 / 240.0;
		Map<Float, double[]> before = new HashMap<>();
		Map<Float, double[]> middle = new HashMap<>();
		for (double t = step; t < TarantulaStory.END; t += step) {
			BoxList boxes = actors.build(t, glow);
			boolean cut = TarantulaStory.cut(t) != TarantulaStory.cut(t - step);
			Map<Float, double[]> now = new HashMap<>();
			int jumped = 0;
			for (int row = 0; row < boxes.count * BoxList.ROW; row += BoxList.ROW) {
				double[] at = {boxes.rows[row], boxes.rows[row + 1], boxes.rows[row + 2], 0.0};
				double[] last = cut ? null : middle.get(boxes.rows[row + BoxList.SEED]);
				at[3] = last == null ? -1.0 : far(last, at);
				double[] first = last == null ? null : before.get(boxes.rows[row + BoxList.SEED]);
				// The step before this one was the long one.
				if (first != null && first[3] >= 0.0 && last[3] > 0.01 && last[3] > 3.0 * Math.max(first[3], at[3])) {
					jumped++;
				}
				now.put(boxes.rows[row + BoxList.SEED], at);
			}
			assertTrue(jumped < 10, jumped + " boxes jump at " + (t - step));
			before = cut ? new HashMap<>() : middle;
			middle = now;
		}
	}

	private static double far(double[] a, double[] b) {
		double sum = 0.0;
		for (int i = 0; i < 3; i++) {
			sum += (a[i] - b[i]) * (a[i] - b[i]);
		}
		return Math.sqrt(sum);
	}

	/** The light in the cocoon has the colour of the drop's name, but never one that makes the player think of a fault: green. */
	@Test
	void theLightIsNeverGreen() {
		Random random = new Random(5L);
		List<Integer> names = new ArrayList<>(List.of(0, 0xFFFFFF, 0x55FF55, 0x00AA00, 0x5555FF, 0xAA00AA, 0xFFAA00, 0xFF55FF, 0x55FFFF, 0x00AAAA, 0xFF5555, 0xAAAAAA));
		for (int i = 0; i < 2000; i++) {
			names.add(random.nextInt(0x1000000));
		}
		for (int name : names) {
			TarantulaStory.Glow glow = TarantulaStory.Glow.of(1.0, name);
			for (double[] colour : new double[][] {glow.warm(), glow.core()}) {
				assertTrue(colour[1] <= Math.max(colour[0], colour[2]) * 1.05, Integer.toHexString(name) + " shines " + Arrays.toString(colour));
			}
			double bright = 0.2126 * glow.warm()[0] + 0.7152 * glow.warm()[1] + 0.0722 * glow.warm()[2];
			assertTrue(bright > 0.25 && bright < 2.5, Integer.toHexString(name) + " is " + bright + " bright");
		}
		assertTrue(TarantulaStory.Glow.of(1.0, 0xAA00AA).warm()[2] > TarantulaStory.Glow.of(1.0, 0xAA00AA).warm()[1], "an epic drop shines violet");
	}

	/** Light that goes out gets smaller, not darker: a dark yellow spark is an olive one. */
	@Test
	void whatGlowsNeverTurnsGreen() {
		TarantulaActors actors = new TarantulaActors();
		TarantulaStory.Glow glow = TarantulaStory.Glow.of(1.0, 0xFFAA00);
		int glowing = 0;
		for (double t = 0.02; t < TarantulaStory.END; t += 0.04) {
			BoxList all = actors.build(t, glow);
			for (int row = 0; row < all.count * BoxList.ROW; row += BoxList.ROW) {
				if (all.rows[row + BoxList.MADE_OF] != BoxList.GLARE) {
					continue;
				}
				glowing++;
				float red = all.rows[row + 12];
				float green = all.rows[row + 13];
				float blue = all.rows[row + 14];
				float bright = all.rows[row + 15] * Math.max(green, blue);
				assertTrue(green < 1.15F * red || green < 0.6F * blue || bright > 0.45F, "at " + t + " something glows in " + red + " " + green + " " + blue + ", only " + bright + " bright");
			}
		}
		assertTrue(glowing > 1000, "there is light to look at: " + glowing);
	}

	/** At first the silk is closed all around; then it falls apart step by step, and each step lets out more light. */
	@Test
	void theCocoonIsWrappedAllAroundAndFallsApartInSteps() {
		assertTrue(TarantulaStory.TEARS.length + 1 >= 3 && TarantulaStory.TEARS.length + 1 <= 7);
		for (double t = 0.0; t < TarantulaStory.TEARS[0]; t += 0.05) {
			assertEquals(0.0, open(t), 0.002, "there is a hole at " + t);
		}
		double before = 0.0;
		for (int i = 0; i < TarantulaStory.TEARS.length; i++) {
			double next = i + 1 < TarantulaStory.TEARS.length ? TarantulaStory.TEARS[i + 1] : TarantulaStory.BURST;
			double now = open(next - 0.02);
			assertTrue(now > before + 0.004, "step " + i + ": " + before + " and then " + now);
			before = now;
		}
		assertTrue(before < 0.5, "something is left for the burst: " + before);
		assertTrue(open(TarantulaStory.BURST + 0.8) > 0.7);
	}

	/** The share of all directions in which light gets out of the cocoon. */
	private static double open(double t) {
		TarantulaActors actors = new TarantulaActors();
		BoxList boxes = actors.build(t, TarantulaStory.Glow.gold(1.0));
		double[] from = TarantulaStory.cocoonPlace(t);
		int rays = 4000;
		int out = 0;
		for (int i = 0; i < rays; i++) {
			double z = 1.0 - 2.0 * (i + 0.5) / rays;
			double r = Math.sqrt(1.0 - z * z);
			double[] way = {r * Math.cos(i * 2.39996323), r * Math.sin(i * 2.39996323), z};
			boolean free = true;
			for (int row = 0; free && row < actors.solid * BoxList.ROW; row += BoxList.ROW) {
				free = boxes.rows[row + BoxList.MADE_OF] == BoxList.GLARE || !hits(boxes.rows, row, from, way);
			}
			out += free ? 1 : 0;
		}
		return (double) out / rays;
	}

	private static boolean hits(float[] rows, int row, double[] from, double[] way) {
		double in = 0.0;
		double out = 1.0E9;
		for (int axis = row + 3; axis < row + 12; axis += 3) {
			double size = 0.0;
			double off = 0.0;
			double speed = 0.0;
			for (int k = 0; k < 3; k++) {
				size += rows[axis + k] * rows[axis + k];
				off += rows[axis + k] * (from[k] - rows[row + k]);
				speed += rows[axis + k] * way[k];
			}
			double one = (-size - off) / speed;
			double other = (size - off) / speed;
			in = Math.max(in, Math.min(one, other));
			out = Math.min(out, Math.max(one, other));
		}
		return in <= out;
	}

	// ----- What the camera sees -----

	@Test
	void nothingThatCanBeSeenIsLeftOut() {
		BoxList cave = TarantulaCave.set();
		BoxSight sight = new BoxSight(16);
		for (double t = 0.05; t < TarantulaStory.END; t += 0.4) {
			PhoenixStory.Camera camera = TarantulaStory.camera(t);
			double high = camera.tangent();
			double wide = high * 16.0 / 9.0;
			int count = sight.seen(cave.rows, 0, cave.count, camera, wide, high, 0.0);
			Set<Integer> seen = new HashSet<>();
			for (int i = 0; i < count; i++) {
				assertTrue(seen.add(sight.order[i]), "twice");
			}
			assertTrue(count < cave.count, "something lies behind the camera");
			for (int i = 0; i < cave.count; i++) {
				if (inside(cave.rows, i * BoxList.ROW, camera, wide, high)) {
					assertTrue(seen.contains(i), "box " + i + " is missing at " + t);
				}
			}
		}
	}

	/** Whether a corner or the middle of a box lies in the picture. */
	private static boolean inside(float[] rows, int row, PhoenixStory.Camera camera, double wide, double high) {
		double[] b = camera.basis();
		for (int corner = 0; corner < 9; corner++) {
			double[] p = new double[3];
			for (int k = 0; k < 3; k++) {
				p[k] = rows[row + k] - camera.eye()[k];
				for (int axis = 0; axis < 3 && corner < 8; axis++) {
					p[k] += ((corner >> axis & 1) * 2 - 1) * rows[row + 3 + axis * 3 + k];
				}
			}
			double far = -(b[6] * p[0] + b[7] * p[1] + b[8] * p[2]);
			if (far > 0.05 && Math.abs(b[0] * p[0] + b[1] * p[1] + b[2] * p[2]) < wide * far && Math.abs(b[3] * p[0] + b[4] * p[1] + b[5] * p[2]) < high * far) {
				return true;
			}
		}
		return false;
	}

	@Test
	void whatIsNearComesFirst() {
		BoxList boxes = new TarantulaActors().build(2.6, TarantulaStory.Glow.gold(1.0));
		double[] eye = TarantulaStory.camera(2.6).eye();
		BoxSight sight = new BoxSight(16);
		int from = 10;
		int count = sight.near(boxes.rows, from, boxes.count, eye);
		assertEquals(boxes.count - from, count);
		assertEquals(count, Arrays.stream(sight.order, 0, count).distinct().count());
		double before = 0.0;
		for (int i = 0; i < count; i++) {
			int row = sight.order[i] * BoxList.ROW;
			assertTrue(sight.order[i] >= from);
			double reach = 0.0;
			for (int k = row + 3; k < row + 12; k++) {
				reach += boxes.rows[k] * boxes.rows[k];
			}
			double far = far(new double[] {boxes.rows[row], boxes.rows[row + 1], boxes.rows[row + 2]}, eye) - Math.sqrt(reach);
			assertTrue(far > before - 0.08, "box " + i + " at " + far + " after one at " + before);
			before = Math.max(before, far);
		}
	}

	// ----- What rushes past -----

	/** What moves at every moment one picture is made of; the last one is where the shutter opened. */
	private static List<BoxSmear.Moment> moments(TarantulaActors actors, double t, int takes, TarantulaStory.Glow glow) {
		return IntStream.rangeClosed(0, takes).mapToObj(i -> moment(actors, t, (double) i / takes, glow)).toList();
	}

	private static BoxSmear.Moment moment(TarantulaActors actors, double t, double open, TarantulaStory.Glow glow) {
		return new BoxSmear.Moment().take(actors.build(Math.max(TarantulaStory.cut(t), t - TarantulaStudio.SHUTTER * open), glow), actors.solid);
	}

	/**
	 * Goes through the whole film without a gap, for whatever comes or goes does so between two pictures only. A box that is
	 * taken for another one would be smeared right across the picture, and would never be halfway between the two.
	 */
	@ParameterizedTest
	@ValueSource(ints = {2, 4})
	void whatRushesPastIsSmearedAlongItsWay(int takes) {
		TarantulaActors actors = new TarantulaActors();
		TarantulaStory.Glow glow = TarantulaStory.Glow.gold(1.3);
		BoxSmear smear = new BoxSmear();
		int room = TarantulaStudio.ACTORS + TarantulaStudio.COPIES;
		int all = 0;
		int found = 0;
		for (double t = TarantulaStudio.SHUTTER; t < TarantulaStory.END; t += TarantulaStudio.SHUTTER) {
			PhoenixStory.Camera camera = TarantulaStory.camera(t);
			double high = camera.tangent();
			List<BoxSmear.Moment> moments = moments(actors, t, takes, glow);
			for (int i = 0; i < takes; i++) {
				BoxSmear.Moment now = moments.get(i);
				if (!smear.smear(now, moments.get(i + 1), camera, high * 16.0 / 9.0, high, room)) {
					continue;
				}
				assertTrue(smear.count < room, "there is room for all of them at " + t);
				List<float[]> middles = complete(smear, now, "at " + t);
				all += middles.size();
				BoxSmear.Moment between = moment(actors, t, (i + 0.5) / takes, glow);
				for (float[] middle : middles) {
					for (int row = 0; row < between.count * BoxList.ROW; row += BoxList.ROW) {
						if (between.rows[row + BoxList.SEED] == middle[3]) {
							double off = Math.hypot(Math.hypot(between.rows[row] - middle[0], between.rows[row + 1] - middle[1]), between.rows[row + 2] - middle[2]);
							assertTrue(off < 0.06, "at " + t + " a box is " + off + " away from the middle of its way " + Arrays.toString(middle));
							found++;
						}
					}
				}
			}
		}
		assertTrue(all > 1000, "something rushes past: " + all);
		assertTrue(found > 0.999 * all, "and only " + found + " of " + all + " are there halfway");
	}

	/**
	 * Looks whether nothing is lost and every box that is smeared has all its copies, one close to the other.
	 *
	 * @return where each of these boxes is halfway, and its random number
	 */
	private static List<float[]> complete(BoxSmear smear, BoxSmear.Moment now, String when) {
		assertTrue(0 <= smear.hidden && smear.hidden <= smear.solid && smear.solid <= smear.still && smear.still < smear.count, when);
		assertEquals(now.solid, smear.solid, "every shadow stays " + when);
		List<float[]> middles = new ArrayList<>();
		for (int i = 0; i < smear.still; i++) {
			assertTrue(smear.rows[i * BoxList.ROW + BoxList.MADE_OF] < BoxSmear.COPY, when);
		}
		int next = smear.still;
		while (next < smear.count) {
			int row = next * BoxList.ROW;
			int code = (int) smear.rows[row + BoxList.MADE_OF] / BoxSmear.COPY;
			int many = code / BoxSmear.COPIES;
			assertTrue(many > 1 && many <= BoxSmear.MOST, many + " copies " + when);
			float madeOf = smear.rows[row + BoxList.MADE_OF] - code * BoxSmear.COPY;
			for (int copy = 0; copy < many; copy++) {
				assertEquals(madeOf + BoxSmear.COPY * (copy + BoxSmear.COPIES * many), smear.rows[row + copy * BoxList.ROW + BoxList.MADE_OF], "copy " + copy + " " + when);
			}
			// The first copy is where the box is, and the one after the last would be where it is in the next picture.
			float[] middle = new float[4];
			for (int k = 0; k < 3; k++) {
				middle[k] = smear.rows[row + k] + (smear.rows[row + BoxList.ROW + k] - smear.rows[row + k]) * many / 2.0F;
			}
			middle[3] = smear.rows[row + BoxList.SEED];
			middles.add(middle);
			next += many;
		}
		assertEquals(now.count, smear.still - smear.hidden + middles.size(), "every box is there once " + when);
		return middles;
	}

	@Test
	void theSmearKnowsWhereInThePictureItIs() {
		TarantulaActors actors = new TarantulaActors();
		TarantulaStory.Glow glow = TarantulaStory.Glow.gold(1.3);
		BoxSmear smear = new BoxSmear();
		int room = TarantulaStudio.ACTORS + TarantulaStudio.COPIES;
		int all = 0;
		double covered = 0.0;
		int pictures = 0;
		for (double t = TarantulaStudio.SHUTTER; t < TarantulaStory.END; t += TarantulaStudio.SHUTTER) {
			PhoenixStory.Camera camera = TarantulaStory.camera(t);
			double high = camera.tangent();
			double wide = high * 16.0 / 9.0;
			List<BoxSmear.Moment> moments = moments(actors, t, 4, glow);
			for (int i = 0; i < 4; i++) {
				if (!smear.smear(moments.get(i), moments.get(i + 1), camera, wide, high, room)) {
					continue;
				}
				PhoenixStory.Camera from = TarantulaStory.camera(Math.max(TarantulaStory.cut(t), t - TarantulaStudio.SHUTTER * i / 4), t);
				covered += Math.max(0.0, smear.right - smear.left) * Math.max(0.0, smear.up - smear.low) / 4.0;
				pictures++;
				for (int row = smear.still * BoxList.ROW; row < smear.count * BoxList.ROW; row += BoxList.ROW) {
					all += inside(smear, row, from, wide, high, "at " + t);
				}
			}
		}
		assertTrue(all > 100_000, "corners in the picture: " + all);
		assertTrue(covered / pictures < 0.7, "on average it is only a part of the picture: " + covered / pictures);
	}

	/** @return how many corners of the box are in the picture; each of them has to be in the part the smear knows */
	private static int inside(BoxSmear smear, int row, PhoenixStory.Camera camera, double wide, double high, String when) {
		double[] basis = camera.basis();
		double[] eye = camera.eye();
		int seen = 0;
		for (int corner = 0; corner < 8; corner++) {
			double[] to = new double[3];
			for (int k = 0; k < 3; k++) {
				to[k] = smear.rows[row + k] - eye[k] + ((corner & 1) * 2 - 1) * smear.rows[row + 3 + k] + ((corner >> 1 & 1) * 2 - 1) * smear.rows[row + 6 + k]
						+ ((corner >> 2 & 1) * 2 - 1) * smear.rows[row + 9 + k];
			}
			double far = -(basis[6] * to[0] + basis[7] * to[1] + basis[8] * to[2]);
			if (far < 0.05) {
				continue;
			}
			double x = (basis[0] * to[0] + basis[1] * to[1] + basis[2] * to[2]) / (far * wide);
			double y = (basis[3] * to[0] + basis[4] * to[1] + basis[5] * to[2]) / (far * high);
			if (Math.abs(x) > 1.0 || Math.abs(y) > 1.0) {
				continue;
			}
			seen++;
			double more = TarantulaStudio.SHAKE * high / wide;
			assertTrue(x > smear.left - more && x < smear.right + more && y > smear.low - TarantulaStudio.SHAKE && y < smear.up + TarantulaStudio.SHAKE,
					when + " a corner at " + x + " " + y + " is outside of " + smear.left + " " + smear.low + " " + smear.right + " " + smear.up);
		}
		return seen;
	}

	@Test
	void smearedOrNotThereIsAlwaysRoom() {
		TarantulaActors actors = new TarantulaActors();
		BoxSmear smear = new BoxSmear();
		double tear = 2.55;
		PhoenixStory.Camera camera = TarantulaStory.camera(tear);
		double high = camera.tangent();
		List<BoxSmear.Moment> moments = moments(actors, tear, 2, TarantulaStory.Glow.gold(1.0));
		BoxSmear.Moment now = moments.get(0);
		assertTrue(smear.smear(now, moments.get(1), camera, high * 16.0 / 9.0, high, 1_000_000));
		int most = smear.count;
		assertTrue(most > now.count + 300, "the ribbons are fast: " + (most - now.count));
		for (int room = now.count - 5; room < most + 20; room += 7) {
			if (smear.smear(now, moments.get(1), camera, high * 16.0 / 9.0, high, room)) {
				assertTrue(smear.count <= room, smear.count + " boxes, room for " + room);
				complete(smear, now, "with room for " + room);
			}
		}
		assertFalse(smear.smear(now, now, camera, high * 16.0 / 9.0, high, 1_000_000), "what does not move is not smeared");
	}

	// ----- The film that was shot beforehand -----

	/** All of it is unpacked, in stretches at the same time, and compared with what the pictures looked like before. */
	@Test
	void theFilmShotBeforehandIsTheSameOne() throws IOException {
		FilmReel.Head head;
		byte[][] pictures;
		try (DataInputStream from = new DataInputStream(new BufferedInputStream(Files.newInputStream(ASSETS.resolve("film/tarantula.reel"))))) {
			head = FilmReel.Head.read(from);
			pictures = head.pictures(from);
			assertEquals(-1, from.read(), "there is more in the file");
		}
		assertEquals(TarantulaStory.END, pictures.length / head.perSecond(), 0.02);
		int[] starts = IntStream.range(0, pictures.length).filter(i -> ReelCodec.first(pictures[i])).toArray();
		for (int i = 1; i < pictures.length; i++) {
			if (TarantulaStory.cut((i + 0.5) / head.perSecond()) != TarantulaStory.cut((i - 0.5) / head.perSecond())) {
				assertTrue(ReelCodec.first(pictures[i]), "after the cut before picture " + i + " the film does not start anew");
			}
		}
		assertEquals(0, starts[0]);
		IntStream.range(0, starts.length).parallel().forEach(stretch -> {
			ReelCodec codec = new ReelCodec(head.width(), head.height());
			int[] shown = new int[head.width() * head.height()];
			int until = stretch + 1 < starts.length ? starts[stretch + 1] : pictures.length;
			assertTrue(until - starts[stretch] <= 4.0 * head.perSecond(), "who comes in late waits too long before picture " + until);
			for (int i = starts[stretch]; i < until; i++) {
				codec.read(pictures[i]);
				codec.show(shown, head.width(), head.height(), i);
				long[] sum = new long[3];
				for (int p : shown) {
					sum[0] += p & 0xFF;
					sum[1] += p >> 8 & 0xFF;
					sum[2] += p >> 16 & 0xFF;
				}
				for (int k = 0; k < 3; k++) {
					assertEquals(head.means()[i] >> 16 - 8 * k & 0xFF, sum[k] / (double) shown.length, 2.5, "colour " + k + " of picture " + i);
				}
			}
		});
	}

	/** A resource pack can put another file in its place: what cannot be a film is refused before it costs any memory. */
	@Test
	void whatIsNoFilmIsRefused() throws IOException {
		assertEquals(2, FilmReel.Head.read(head(960, 540, 3000, 100, 200)).sizes().length);
		for (byte[] file : new byte[][] {bytes(65535, 65535, 3000, 100), bytes(0, 540, 3000, 100), bytes(960, 540, 0, 100), bytes(960, 540, -5, 100), bytes(960, 540, 3000),
				bytes(960, 540, 3000, -1), bytes(960, 540, 3000, 0), bytes(960, 540, 3000, Integer.MAX_VALUE), bytes(960, 540, 3000, IntStream.generate(() -> 1 << 20).limit(65).toArray())}) {
			assertThrows(IOException.class, () -> FilmReel.Head.read(new DataInputStream(new ByteArrayInputStream(file))));
		}
		byte[] endless = bytes(960, 540, 3000, 100);
		ByteBuffer.wrap(endless).putInt(8, Integer.MAX_VALUE);
		assertThrows(IOException.class, () -> FilmReel.Head.read(new DataInputStream(new ByteArrayInputStream(endless))));
		// The file ends before its pictures do.
		DataInputStream cut = head(960, 540, 3000, 100);
		FilmReel.Head head = FilmReel.Head.read(cut);
		assertThrows(IOException.class, () -> head.pictures(cut));
	}

	private static DataInputStream head(int width, int height, int perHundredSeconds, int... sizes) throws IOException {
		return new DataInputStream(new ByteArrayInputStream(bytes(width, height, perHundredSeconds, sizes)));
	}

	private static byte[] bytes(int width, int height, int perHundredSeconds, int... sizes) throws IOException {
		ByteArrayOutputStream to = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(to);
		out.writeShort(width);
		out.writeShort(height);
		out.writeInt(perHundredSeconds);
		out.writeInt(sizes.length);
		for (int size : sizes) {
			out.write(new byte[3]);
			out.writeInt(size);
		}
		return to.toByteArray();
	}

	/** Who holds a damaged file sees nonsense, but the game goes on. */
	@Test
	void nonsenseDoesNoHarm() {
		Random random = new Random(11L);
		ReelCodec codec = new ReelCodec(320, 180);
		int[] shown = new int[320 * 180];
		for (int i = 0; i < 60; i++) {
			byte[] bytes = new byte[1 + random.nextInt(6000)];
			random.nextBytes(bytes);
			assertDoesNotThrow(() -> codec.read(bytes));
			assertDoesNotThrow(() -> codec.show(shown, 320, 180, 3));
		}
	}
}
