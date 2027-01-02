package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The fire of the Inferno film: flames, embers and splinters made of little squares, as big as the pixels of its dice.
 *
 * <p>All of it is a function of time. A spark is not kept anywhere: what burns now was thrown off the die where the die
 * was a moment ago, so it stays behind in the air and hangs there when time slows down.
 */
final class InfernoFire {
	/** From fresh to cold. */
	private static final int[] HEAT = {0xFFF6D0, 0xFFE07A, 0xFFB838, 0xFF8A1E, 0xF25A10, 0xC2300E, 0x7E1812};
	static final int GLOW = 0xFF7A2A;

	private static final Identifier FLAMES = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "textures/film/inferno.png");
	/** One picture of the flame, in pixels, and how they lie on the sheet; drawn by {@code film/inferno/flames.py}. */
	static final int WIDTH = 20;
	static final int HEIGHT = 28;
	static final int COLUMNS = 8;
	static final int ROWS = 3;
	/** As many pictures a second as the game has ticks: at 60 frames a second each of them stays equally long. */
	private static final float FRAMES = 20.0F;

	/** So long something that flew off the die burns, in the world's seconds, and how many of them fly off per second of the film. */
	private static final double LIFE = 0.52;
	private static final int RATE = 300;

	private InfernoFire() {
	}

	/** Reads the picture of the flames before the film needs it. */
	static void prepare() {
		Minecraft.getInstance().getTextureManager().getTexture(FLAMES);
	}

	/** The colour of what burned this share of its life, in steps. */
	static int heat(float age) {
		return HEAT[Math.max(0, Math.min(HEAT.length - 1, (int) (age * HEAT.length)))];
	}

	/** A square of light in the air, {@code size} stage units wide. */
	static void square(GuiGraphicsExtractor graphics, float x, float y, float size, int argb) {
		Paint.rect(graphics, x - size / 2.0F, y - size / 2.0F, x + size / 2.0F, y + size / 2.0F, argb);
	}

	/**
	 * A flame that burns on ({@code x}, {@code y}).
	 *
	 * @param pixel how big one of its pixels is, in stage units
	 * @param high  how high it burns, 1 for all of it
	 * @param argb  white for its own colours
	 */
	static void flame(GuiGraphicsExtractor graphics, float x, float y, float pixel, float high, float time, int argb) {
		flame(graphics, x, y, 0.0F, -1.0F, pixel, high, time, argb);
	}

	/** The same for a flame that does not burn straight up but this way, which is one unit long. */
	private static void flame(GuiGraphicsExtractor graphics, float x, float y, float upX, float upY, float pixel, float high, float time, int argb) {
		if (argb >>> 24 < 6 || high <= 0.05F) {
			return;
		}
		int frame = Math.floorMod((int) Math.floor(time * FRAMES), COLUMNS * ROWS);
		float half = WIDTH / 2.0F * pixel * (0.55F + 0.45F * Math.min(1.0F, high));
		float tall = HEIGHT * pixel * high;
		// From the middle of its foot to the right, and up.
		float rightX = -upY * half;
		float rightY = upX * half;
		float topX = x + upX * tall;
		float topY = y + upY * tall;
		float u = frame % COLUMNS * WIDTH;
		float v = frame / COLUMNS * HEIGHT;
		Paint.texture(graphics, FLAMES, COLUMNS * WIDTH, ROWS * HEIGHT, u, v, u + WIDTH, v + HEIGHT, topX - rightX, topY - rightY, topX + rightX, topY + rightY,
				x + rightX, y + rightY, x - rightX, y - rightY, argb, argb, argb, argb);
	}

	/**
	 * What burns on a die and stays behind it in the air. Where a spark left the die never changes, so that is worked out
	 * once, when it is seen first.
	 */
	static final class Trail {
		private final InfernoStory.Die die;
		private final int salt;
		/** For each spark: where it was on the die, seen from the die's middle, and where that middle was; its name as a number. */
		private final float[][] left;
		private final List<Square> squares = new ArrayList<>();
		private final float[] p = new float[3];
		private final float[] eye = new float[3];

		/** @param lasts how long the film is, in seconds */
		Trail(InfernoStory.Die die, int salt, double lasts) {
			this.die = die;
			this.salt = salt;
			this.left = new float[(int) Math.ceil(lasts * RATE) + 1][];
		}

		private float[] left(int k, int seed) {
			int place = Math.max(0, Math.min(left.length - 1, k));
			if (left[place] == null) {
				InfernoStory.Pose pose = die.at((double) k / RATE);
				Vector3d at = surface(seed, pose.turn());
				Vector3d middle = pose.at();
				float[] spark = {(float) at.x, (float) at.y, (float) at.z, (float) middle.x, (float) middle.y, (float) middle.z};
				if (k < 0) {
					return spark;
				}
				left[place] = spark;
			}
			return left[place];
		}

		/**
		 * For each square its place, its size, its colour and whether it is nearer to the camera than the die: to be drawn
		 * with {@link #squares} before the next call.
		 *
		 * @param much how much of it burns, 0 to 1
		 */
		List<Square> at(Camera3D camera, InfernoStory.Pose now, double t, float much) {
			squares.clear();
			if (much <= 0.01F) {
				return squares;
			}
			double world = die.world(t);
			camera.eye(eye);
			Vector3d middle = now.at();
			float deep = camera.depth((float) middle.x, (float) middle.y, (float) middle.z);
			for (int k = (int) Math.floor(t * RATE); k > (t - 2.0) * RATE; k--) {
				double age = world - die.world((double) k / RATE);
				if (age > LIFE) {
					break;
				}
				int seed = Math.floorMod(k * 7 + salt * 100003, 1 << 20);
				double own = LIFE * (0.35 + 0.65 * Shapes.hash(seed));
				if (age >= own || Shapes.hash(seed + 1) > much) {
					continue;
				}
				float[] from = left(k, seed);
				// What burns on the sides one looks at must not hide the numbers.
				boolean front = from[0] * (eye[0] - from[3]) + from[1] * (eye[1] - from[4]) + from[2] * (eye[2] - from[5]) > 0.0F;
				if (front && Shapes.hash(seed + 5) > 0.25F) {
					continue;
				}
				double rise = 2.4 + 1.6 * Shapes.hash(seed + 2);
				float x = (float) (from[0] + from[3] + 1.1 * (Shapes.hash(seed + 3) - 0.5) * age / LIFE);
				float y = Math.max(0.02F, (float) (from[1] + from[4] + rise * age));
				float z = (float) (from[2] + from[5] + 1.1 * (Shapes.hash(seed + 4) - 0.5) * age / LIFE);
				float u = (float) (age / own);
				camera.project(x, y, z, p);
				// Close to the camera they stay small, or they look like confetti.
				float size = Math.min(7.0F - 3.0F * u, camera.zoom * p[2] * InfernoDie.PIXEL * (front ? 1.1F : 3.1F - 1.9F * u));
				squares.add(new Square(p[0], p[1], size, FxMath.argb(u > 0.85F ? 0.7F : 1.0F, heat(0.95F * u)), front || camera.depth(x, y, z) > deep + 1.3F));
			}
			return squares;
		}
	}

	record Square(float x, float y, float size, int argb, boolean before) {
	}

	/** Draws the squares behind the die, or those before it. */
	static void squares(GuiGraphicsExtractor graphics, List<Square> squares, boolean before) {
		for (int i = squares.size() - 1; i >= 0; i--) {
			Square square = squares.get(i);
			if (square.before == before) {
				square(graphics, square.x, square.y, square.size, square.argb);
			}
		}
	}

	/**
	 * The flames a die is wrapped in, to be drawn before it: they burn upwards, and against its way when it is fast.
	 *
	 * @param much how much of it burns, 0 to 1
	 */
	static void mantle(GuiGraphicsExtractor graphics, Camera3D camera, InfernoStory.Die die, double t, int salt, float much) {
		Vector3d at = die.at(t).at();
		double step = 0.01;
		Vector3d way = new Vector3d(die.at(t + step).at()).sub(die.at(Math.max(0.0, t - step)).at());
		way.div(Math.max(1.0E-4, die.world(t + step) - die.world(Math.max(0.0, t - step))));
		double fast = Math.min(1.0, way.length() / 22.0);
		way.mul(-0.16).add(0.0, 1.0, 0.0).normalize();
		float[] a = new float[3];
		float[] b = new float[3];
		camera.project((float) at.x, (float) at.y, (float) at.z, a);
		camera.project((float) (at.x + way.x), (float) (at.y + way.y), (float) (at.z + way.z), b);
		float unit = camera.zoom * a[2];
		float upX = b[0] - a[0];
		float upY = b[1] - a[1];
		float length = (float) Math.hypot(upX, upY);
		if (length < 0.05F * unit) {
			return;
		}
		upX /= length;
		upY /= length;
		// Seen along their way they are short.
		float seen = 0.45F + 0.55F * Math.min(1.0F, length / unit);
		int[] order = {-2, 2, -1, 1, 0};
		for (int k : order) {
			float flicker = 0.99F + 0.15F * FilmRig.noise((float) t * 7.0F, 500 + k * 57 + salt * 991);
			float high = seen * much * flicker * (1.02F - 0.13F * Math.abs(k)) * (float) (1.0 + 0.9 * fast);
			float pixel = unit * InfernoDie.PIXEL * (float) (0.98 + 0.30 * fast);
			float side = k * 0.40F * unit * (float) (1.0 - 0.45 * fast);
			flame(graphics, a[0] - upY * side, a[1] + upX * side, upX, upY, pixel, high, (float) t + k * 0.31F + salt * 0.17F, 0xFFFFFFFF);
		}
	}

	/** A place on the surface of a die, seen from its middle. */
	private static Vector3d surface(int seed, Quaterniond turn) {
		double[] at = {2.0 * Shapes.hash(seed + 6) - 1.0, 2.0 * Shapes.hash(seed + 7) - 1.0, 2.0 * Shapes.hash(seed + 8) - 1.0};
		int most = Math.abs(at[0]) > Math.abs(at[1]) ? Math.abs(at[0]) > Math.abs(at[2]) ? 0 : 2 : Math.abs(at[1]) > Math.abs(at[2]) ? 1 : 2;
		at[most] = Math.signum(at[most]) * 1.04;
		return new Vector3d(at[0], at[1], at[2]).mul(InfernoStory.HALF).rotate(turn);
	}

	/**
	 * What a blow throws up from the floor: splinters of obsidian and sparks.
	 *
	 * @param from   how far from the middle of the blow it starts: where the die ends
	 * @param age    seconds of the world since the blow
	 * @param before true for what flies before the blow's place, false for what is behind it
	 */
	static void blow(GuiGraphicsExtractor graphics, Camera3D camera, float x, float z, float from, float age, float force, int salt, int count, boolean before) {
		if (age < 0.0F || age > 1.1F) {
			return;
		}
		float[] p = new float[3];
		float place = camera.depth(x, 0.0F, z);
		for (int i = 0; i < count; i++) {
			int seed = salt * 4099 + i * 9;
			float own = 0.35F + 0.75F * Shapes.hash(seed);
			if (age >= own) {
				continue;
			}
			double way = Math.PI * 2.0 * Shapes.hash(seed + 1);
			float fast = force * (1.2F + 5.0F * Shapes.hash(seed + 2));
			float up = force * (2.5F + 7.0F * Shapes.hash(seed + 3));
			float far = from + fast * age;
			float y = up * age - 14.0F * age * age;
			float px = x + (float) Math.cos(way) * far;
			float pz = z + (float) Math.sin(way) * far;
			if (y < 0.0F || camera.depth(px, 0.0F, pz) > place != before) {
				continue;
			}
			camera.project(px, y, pz, p);
			float unit = camera.zoom * p[2] * InfernoDie.PIXEL;
			boolean spark = i % 3 != 0;
			float u = age / own;
			int color = spark ? heat(0.45F * Shapes.hash(seed + 5) + u * 0.75F) : i % 2 == 0 ? 0x2A1D3E : 0x45335E;
			square(graphics, p[0], p[1], unit * (spark ? 1.5F - 0.8F * u : 1.1F + 1.0F * Shapes.hash(seed + 4)), FxMath.argb(1.0F, color));
		}
		// Dust that runs out over the floor.
		for (int i = 0; i < count / 2; i++) {
			int seed = salt * 4099 + 5000 + i * 5;
			float u = age / (0.45F + 0.45F * Shapes.hash(seed));
			if (u >= 1.0F) {
				continue;
			}
			double way = Math.PI * 2.0 * (i + Shapes.hash(seed + 1)) / (count / 2.0);
			float far = from + 0.3F + force * 2.6F * FxMath.easeOutCubic(u) * (0.7F + 0.5F * Shapes.hash(seed + 2));
			float px = x + (float) Math.cos(way) * far;
			float pz = z + (float) Math.sin(way) * far;
			if (camera.depth(px, 0.0F, pz) > place != before) {
				continue;
			}
			camera.project(px, 0.15F + 0.5F * u * Shapes.hash(seed + 3), pz, p);
			float unit = camera.zoom * p[2] * InfernoDie.PIXEL;
			square(graphics, p[0], p[1], unit * (2.0F + 3.0F * u), FxMath.argb(0.34F * (1.0F - u), 0x8E7CA8));
		}
	}

	/** Cracks in the floor where a die struck, hot at first. Each of them is a row of squares, which are laid out once. */
	static final class Scar {
		private static final float CELL = InfernoDie.PIXEL * 1.8F;

		private final float x;
		private final float z;
		/** For each square: its corner on the floor, how many steps it is away, and how hot it stays. */
		private final List<float[]> cells = new ArrayList<>();
		private final float[] xs = new float[4];
		private final float[] ys = new float[4];
		private final float[] p = new float[3];

		Scar(float x, float z, int salt) {
			this.x = x;
			this.z = z;
			Set<Integer> done = new HashSet<>();
			for (int vein = 0; vein < 9; vein++) {
				double way = Math.PI * 2.0 * (vein + 0.7 * Shapes.hash(salt + vein)) / 9.0;
				float cx = 0.0F;
				float cy = 0.0F;
				int steps = 6 + (int) (8.0F * Shapes.hash(salt + 20 + vein));
				for (int step = 0; step < steps; step++) {
					way += 1.1 * (Shapes.hash(salt + 40 + vein * 16 + step) - 0.5);
					cx += (float) Math.cos(way);
					cy += (float) Math.sin(way);
					int column = Math.round(cx);
					int row = Math.round(cy);
					if (done.add(column * 1000 + row)) {
						cells.add(new float[] {(column - 0.5F) * CELL, (row - 0.5F) * CELL, step, 0.10F * Shapes.hash(salt + 300 + vein * 16 + step)});
					}
				}
			}
		}

		void draw(GuiGraphicsExtractor graphics, Camera3D camera, float age) {
			if (age < 0.0F) {
				return;
			}
			float cold = (float) Math.exp(-age * 0.8F);
			for (float[] cell : cells) {
				if (age * 45.0F < cell[2]) {
					continue;
				}
				for (int i = 0; i < 4; i++) {
					camera.project(x + cell[0] + (i == 0 || i == 3 ? 0.0F : CELL), 0.0F, z + cell[1] + (i < 2 ? 0.0F : CELL), p);
					xs[i] = p[0];
					ys[i] = p[1];
				}
				float hot = cold * (1.0F - 0.045F * cell[2]) + cell[3];
				Paint.quad(graphics, xs[0], ys[0], xs[1], ys[1], xs[2], ys[2], xs[3], ys[3], FxMath.argb(0.95F, hot > 0.75F ? 0xFFE07A : hot > 0.5F ? 0xFF9A2A : hot > 0.28F ? 0xE2500E
						: hot > 0.14F ? 0x8E230E : 0x4A140F));
			}
		}
	}

	/** Embers that rise over the whole picture. */
	static void embers(GuiGraphicsExtractor graphics, SceneFrame frame, float t, int count, float alpha) {
		float wide = frame.seenRight - frame.seenLeft;
		for (int i = 0; i < count; i++) {
			float near = Shapes.hash(i * 5 + 5);
			float run = Shapes.hash(i * 5 + 1) + t * (0.05F + 0.13F * near);
			float u = run - (float) Math.floor(run);
			float x = frame.seenLeft + wide * Shapes.hash(i * 5 + 3 + (int) Math.floor(run) * 31) + 7.0F * (float) Math.sin(t * (0.9F + near) + i);
			float y = SceneFrame.HEIGHT * (1.04F - 1.1F * u);
			float seen = alpha * (float) Math.sin(Math.PI * u);
			if (seen <= 0.03F) {
				continue;
			}
			float size = 0.55F + 1.0F * near * near;
			int color = heat(0.12F + 0.55F * u + 0.15F * Shapes.hash(i));
			Shapes.light(graphics, x, y, size * 3.2F, FxMath.argb(0.45F * seen, color));
			square(graphics, x, y, size, FxMath.argb(Math.min(1.0F, seen * 1.3F), color));
		}
	}
}
