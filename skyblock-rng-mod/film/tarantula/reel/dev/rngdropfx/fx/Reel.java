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
 * says at which seconds there is a cut.
 *
 * <p>-Drare and -Dname are the brightness and the colour of the light in the cocoon, -Dclean=true leaves the grain out, and
 * -Dshutter=60 leaves the shutter open for a 60th of a second.
 */
public final class Reel {
	/** How long the shutter is open, in seconds. */
	private static final double SHUTTER = 1.0 / Double.parseDouble(System.getProperty("shutter", "110"));
	/** How often each picture looks up a shadow. */
	private static final int LOOKS = Integer.getInteger("looks", 4);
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
			ints(to, args.length - 4, takes, cave.count);
			rows(to, cave);
			for (int i = 4; i < args.length; i++) {
				moment(to, Double.parseDouble(args[i]), width, height, takes);
			}
			System.err.println("cave: " + cave.count + " boxes");
		}
	}

	private static void moment(DataOutputStream to, double t, double width, double height, int takes) throws IOException {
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
		for (int i = 0; i < takes; i++) {
			// Points of a sunflower: no two of them in one row or column.
			double r = Math.sqrt((i + 0.5) / takes) * (takes > 1 ? 0.62 : 0.0);
			double a = i * 2.39996323 + 0.6;
			PhoenixStory.Camera moved = look ? camera : TarantulaStory.camera(Math.max(TarantulaStory.cut(t), t - SHUTTER * i / takes), t);
			floats(to, TarantulaTake.cave(light, moved, t, width, height, moved.tangent(), 2.0 * r * Math.cos(a) / width, 2.0 * r * Math.sin(a) / height, LOOKS, i, 1.0, false));
			// The shutter is open for a while: every picture of the moment is a little older than the one before.
			double at = look ? t : Math.max(TarantulaStory.cut(t), t - SHUTTER * i / takes);
			BoxList boxes = look ? Look.boxes(t) : ACTORS.build(at, t, glow);
			ints(to, boxes.count, look ? boxes.count : ACTORS.solid);
			rows(to, boxes);
			if (i == 0) {
				System.err.printf("%.2f: %d boxes, %d solid%n", t, boxes.count, look ? boxes.count : ACTORS.solid);
			}
		}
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
