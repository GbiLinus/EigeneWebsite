package dev.rngdropfx.fx;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Writes down what the mod would give the graphics card for some moments of the Tarantula film, so that render.py can
 * film them without the game: Reel (file) (width) (height) (pictures per moment) (moment) (moment) ... "Reel cuts" only
 * says at which seconds there is a cut. Where something rushes past, a moment gets more pictures than that.
 *
 * <p>-Drare and -Dname are the brightness and the colour of the light in the cocoon, -Dclean=true leaves the grain out, and
 * -Dshutter=60 leaves the shutter open for a 60th of a second. With -Dlive=true a moment gets no more pictures than that,
 * and what rushes past is smeared as in the game, see BoxSmear.
 */
public final class Reel {
	/** How long the shutter is open, in seconds. */
	private static final double SHUTTER = 1.0 / Double.parseDouble(System.getProperty("shutter", "110"));
	/** How often each picture looks up a shadow. */
	private static final int LOOKS = Integer.getInteger("looks", 4);
	/** So far, in heights of the picture, a box may jump from one picture of a moment to the next: else a fast leg looks like a comb. */
	private static final double STEP = 0.006;
	/** More pictures than this never make one. */
	private static final int MOST = 72;
	/** So many boxes the game has room for in one picture. */
	private static final int ROOM = 6000;
	private static final boolean LIVE = Boolean.getBoolean("live");
	private static final TarantulaActors ACTORS = new TarantulaActors(Boolean.getBoolean("slim"));

	private Reel() {
	}

	public static void main(String[] args) throws IOException {
		if (args[0].equals("cuts")) {
			System.out.println(IntStream.range(0, (int) (TarantulaStory.END * 1000.0)).mapToDouble(i -> TarantulaStory.cut((i + 0.5) / 1000.0)).distinct().boxed()
					.map(String::valueOf).collect(Collectors.joining(",")));
			return;
		}
		double width = Double.parseDouble(args[1]);
		double height = Double.parseDouble(args[2]);
		int takes = Integer.parseInt(args[3]);
		try (DataOutputStream to = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[0])), 1 << 20))) {
			BoxList cave = TarantulaCave.build();
			ints(to, args.length - 4, cave.count);
			rows(to, cave);
			for (int i = 4; i < args.length; i++) {
				moment(to, Double.parseDouble(args[i]), width, height, takes);
			}
			System.err.println("cave: " + cave.count + " boxes");
		}
	}

	private static void moment(DataOutputStream to, double t, double width, double height, int least) throws IOException {
		TarantulaStory.Glow glow = TarantulaStory.Glow.of(Double.parseDouble(System.getProperty("rare", "1")), Integer.decode(System.getProperty("name", "0xFFAA00")));
		TarantulaStory.Light light = TarantulaStory.light(t, glow);
		boolean look = System.getProperty("look") != null;
		PhoenixStory.Camera camera = look ? Look.camera(t) : TarantulaStory.camera(t);
		double tangent = camera.tangent();
		floats(to, TarantulaTake.lamp(light, false));
		floats(to, TarantulaTake.heart(light, -1.0));
		floats(to, TarantulaTake.heart(light, 1.0));
		floats(to, TarantulaTake.cave(light, camera, t, width, height, tangent, 0.0, 0.0, 4, 0, 1.0, false));
		floats(to, TarantulaTake.air(light, camera, t, width, height, tangent, 28));
		float[] develop = TarantulaTake.develop(light, t, width, height);
		if (Boolean.getBoolean("clean")) {
			// Grain would only make a compressed picture bigger.
			develop[11] = 0.0F;
		}
		floats(to, develop);
		floats(to, new float[] {(float) t, (float) light.focus, (float) light.soft, (float) light.deep});
		int takes = look || LIVE || least == 1 ? least : Math.clamp((int) Math.ceil(way(t, glow, width / height) / STEP), least, Math.max(least, MOST));
		ints(to, takes);
		for (int i = 0; i < takes; i++) {
			// Points of a sunflower: no two of them in one row or column.
			double r = Math.sqrt((i + 0.5) / takes) * (takes > 1 ? 0.62 : 0.0);
			double a = i * 2.39996323 + 0.6;
			PhoenixStory.Camera moved = look ? camera : TarantulaStory.camera(Math.max(TarantulaStory.cut(t), t - SHUTTER * i / takes), t);
			floats(to, TarantulaTake.cave(light, moved, t, width, height, moved.tangent(), 2.0 * r * Math.cos(a) / width, 2.0 * r * Math.sin(a) / height, LOOKS, i, 1.0, false));
			// The shutter is open for a while: every picture of the moment is a little older than the one before.
			BoxSmear.Moment now = look ? new BoxSmear.Moment().take(Look.boxes(t), Look.boxes(t).count) : boxes(t, i, takes, glow);
			BoxSmear smear = new BoxSmear();
			boolean fast = LIVE && !look && takes > 1 && smear.smear(now, boxes(t, i + 1, takes, glow), camera, tangent * width / height, tangent, ROOM);
			float[] rows = fast ? smear.rows : now.rows;
			int count = fast ? smear.count : now.count;
			int solid = fast ? smear.solid : now.solid;
			ints(to, count, solid, fast ? smear.hidden : 0);
			floats(to, Arrays.copyOf(rows, count * BoxList.ROW));
			if (i == 0) {
				System.err.printf("%.2f: %d boxes, %d solid, %d pictures%n", t, count, solid, takes);
			}
		}
	}

	/** What moves, as it is in one of the pictures of a moment. */
	private static BoxSmear.Moment boxes(double t, int i, int takes, TarantulaStory.Glow glow) {
		return new BoxSmear.Moment().take(ACTORS.build(Math.max(TarantulaStory.cut(t), t - SHUTTER * i / takes), t, glow), ACTORS.solid);
	}

	/** How far the fastest box that throws a shadow runs over the picture while the shutter is open, in heights of the picture. */
	private static double way(double t, TarantulaStory.Glow glow, double shape) {
		double before = Math.max(TarantulaStory.cut(t), t - SHUTTER);
		BoxSmear.Moment now = new BoxSmear.Moment().take(ACTORS.build(t, t, glow), ACTORS.solid);
		BoxSmear.Moment then = new BoxSmear.Moment().take(ACTORS.build(before, t, glow), ACTORS.solid);
		PhoenixStory.Camera camera = TarantulaStory.camera(t);
		PhoenixStory.Camera moved = TarantulaStory.camera(before, t);
		double most = 0.0;
		int next = 0;
		for (int i = 0; i < now.solid; i++) {
			int row = i * BoxList.ROW;
			int same = BoxSmear.find(now.rows, row, then, next);
			if (same < 0) {
				continue;
			}
			next = same + 1;
			for (int axis = 3; axis < BoxList.TINT; axis += 3) {
				float way = BoxSmear.way(now.rows, row + axis, then.rows, same * BoxList.ROW + axis);
				for (int side = -1; side <= 1; side += 2) {
					double[] here = side(camera, now.rows, row, axis, side);
					double[] there = side(moved, then.rows, same * BoxList.ROW, axis, side * way);
					if (here[2] > 0.3 && there[2] > 0.3 && Math.abs(here[0]) < shape * 1.1 && Math.abs(here[1]) < 1.1) {
						most = Math.max(most, Math.hypot(here[0] - there[0], here[1] - there[1]) / 2.0);
					}
				}
			}
		}
		return most;
	}

	/** Where the middle of a side of a box is seen. */
	private static double[] side(PhoenixStory.Camera camera, float[] rows, int row, int axis, double side) {
		return camera.see(rows[row] + side * rows[row + axis], rows[row + 1] + side * rows[row + axis + 1], rows[row + 2] + side * rows[row + axis + 2]);
	}

	private static void ints(DataOutputStream to, int... numbers) throws IOException {
		ByteBuffer buffer = ByteBuffer.allocate(numbers.length * 4).order(ByteOrder.LITTLE_ENDIAN);
		Arrays.stream(numbers).forEach(buffer::putInt);
		to.write(buffer.array());
	}

	private static void floats(DataOutputStream to, float[] numbers) throws IOException {
		ByteBuffer buffer = ByteBuffer.allocate(numbers.length * 4).order(ByteOrder.LITTLE_ENDIAN);
		buffer.asFloatBuffer().put(numbers);
		to.write(buffer.array());
	}

	private static void rows(DataOutputStream to, BoxList boxes) throws IOException {
		floats(to, Arrays.copyOf(boxes.rows, boxes.count * BoxList.ROW));
	}
}
