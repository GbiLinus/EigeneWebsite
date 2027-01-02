package dev.rngdropfx.fx;

import java.util.Arrays;

import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * A die of the Inferno film, built like a block of the game: every side is a square of {@value #SIZE} by {@value #SIZE}
 * big pixels, each in one colour and in the light that falls on it. It is no flat picture, though: the golden frame stands
 * out, the body lies a pixel deeper, and the numbers are holes with lava in them.
 *
 * <p>What lies deeper is drawn on the plane of the side itself, where the eye sees it through that plane. Seen from
 * there, a deeper grid is only a smaller one, moved a little, so everything stays within its side and nothing has to be
 * sorted.
 */
final class InfernoDie {
	/** Pixels along an edge: an odd number, so a number can have a middle. */
	static final int SIZE = 17;
	static final float HALF = (float) InfernoStory.HALF;
	static final float PIXEL = 2.0F * HALF / SIZE;
	/** How deep the body lies behind the frame, and the lava behind the body, in pixels. */
	private static final float SUNK = 0.9F;
	private static final float HOLE = 0.8F;
	/** Where a die breaks: between these pixels. */
	private static final int[] BREAKS = {0, 4, 8, 13, SIZE};
	private static final int PARTS = BREAKS.length - 1;

	/** What a die is made of: the tones of its body from dark to light. */
	enum Body {
		CRIMSON(0x4E0812, 0x720D1A, 0x8F1322, 0xAA1C2A, 0xC42E34),
		OBSIDIAN(0x0E0818, 0x180F28, 0x231739, 0x33234F, 0x4C3870),
		BONE(0x38221F, 0x4E322B, 0x64443A, 0x7A564A, 0x946E60);

		private final int[] tones;

		Body(int... tones) {
			this.tones = tones;
		}
	}

	private static final int[] GOLD = {0x7A3E0C, 0xB4680F, 0xE39A24, 0xFFC648, 0xFFE58C};
	private static final int LAVA_DEEP = 0xC23208;
	private static final int LAVA = 0xFF7A16;
	private static final int LAVA_HOT = 0xFFC23C;
	private static final int LAVA_WHITE = 0xFFF2B8;

	/** Colour of every pixel of each side; what the lava in the holes throws on it; when a crack reaches it. */
	private final int[][] skin = new int[8][SIZE * SIZE];
	private final float[][] spill = new float[8][SIZE * SIZE];
	private final float[][] crack = new float[8][SIZE * SIZE];
	private final int salt;

	/** How a die is seen at a moment. */
	static final class Look {
		/** How bright its numbers glow, 1 as usual; those of its upper side on top of that. */
		float heat = 1.0F;
		float top;
		/** The devil's die: where its six was, there is a seven. */
		boolean seven;
		/** How far it has cracked, 0 to 1. */
		float cracked;
		float alpha = 1.0F;
		float time;
		/** Its reflection in the floor. */
		boolean mirrored;
	}

	// Filled for each side that is drawn.
	private final float[] eye = new float[3];
	private final float[] p = new float[3];
	private final float[] light = new float[3];
	private final float[] gridX = new float[(SIZE + 1) * (SIZE + 1)];
	private final float[] gridY = new float[(SIZE + 1) * (SIZE + 1)];
	private final float[] deepX = new float[SIZE + 1];
	private final float[] deepY = new float[SIZE + 1];
	private final Vector3f n = new Vector3f();
	private final Vector3f a = new Vector3f();
	private final Vector3f b = new Vector3f();
	private final Vector3f middle = new Vector3f();
	private Camera3D camera;
	private boolean mirrored;

	InfernoDie(Body body, int salt) {
		this.salt = salt;
		for (int number = 1; number <= InfernoThrow.DEVIL; number++) {
			paint(body, number);
		}
	}

	// ----- Its sides -----

	/** Whether this place of a three by three grid has a hole for this number. */
	static boolean hole(int number, int column, int row) {
		return switch (number) {
			case 1 -> column == 1 && row == 1;
			case 2 -> column == row && column != 1;
			case 3 -> column == row;
			case 4 -> column != 1 && row != 1;
			case 5 -> column != 1 && row != 1 || column == 1 && row == 1;
			case 6 -> column != 1;
			default -> column != 1 || row == 1;
		};
	}

	private static int at(int place) {
		return 2 + place * 5;
	}

	private static boolean frame(int x, int y) {
		int dx = Math.min(x, SIZE - 1 - x);
		int dy = Math.min(y, SIZE - 1 - y);
		return dx == 0 || dy == 0 || dx == 1 && dy == 1;
	}

	private void paint(Body body, int number) {
		int seed = salt * 1000 + number * 400;
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				int i = y * SIZE + x;
				float grain = Shapes.hash(seed + i);
				if (frame(x, y)) {
					int dx = Math.min(x, SIZE - 1 - x);
					int dy = Math.min(y, SIZE - 1 - y);
					// Studs in the corners, worn in between.
					int tone = dx <= 1 && dy <= 1 ? dx + dy == 0 ? 4 : 3 : grain < 0.16F ? 1 : grain > 0.84F ? 3 : 2;
					skin[number][i] = GOLD[tone];
				} else {
					// Clouds of a few pixels, like the stone of the game.
					float cloud = 0.55F * Shapes.hash(seed + 300 + y / 2 * 9 + x / 2) + 0.45F * grain;
					int tone = cloud < 0.26F ? 0 : cloud < 0.48F ? 1 : cloud < 0.72F ? 2 : cloud < 0.90F ? 3 : 4;
					boolean edge = x == 1 || y == 1 || x == SIZE - 2 || y == SIZE - 2;
					skin[number][i] = body.tones[edge ? Math.max(0, tone - 1) : tone];
				}
				float near = 0.0F;
				for (int row = 0; row < 3; row++) {
					for (int column = 0; column < 3; column++) {
						if (hole(number, column, row)) {
							int far = Math.max(Math.max(at(column) - x, x - at(column) - 2), Math.max(at(row) - y, y - at(row) - 2));
							int side = Math.max(0, Math.max(at(column) - x, x - at(column) - 2)) + Math.max(0, Math.max(at(row) - y, y - at(row) - 2));
							near = Math.max(near, far <= 0 ? 1.0F : side == 1 ? 0.55F : side == 2 ? 0.22F : 0.0F);
						}
					}
				}
				spill[number][i] = near;
			}
		}
		// Cracks run from near the middle to the edges, each pixel a little later than the one before.
		Arrays.fill(crack[number], 2.0F);
		for (int vein = 0; vein < 7; vein++) {
			float x = 8.5F + 4.0F * (Shapes.hash(seed + 901 + vein * 3) - 0.5F);
			float y = 8.5F + 4.0F * (Shapes.hash(seed + 902 + vein * 3) - 0.5F);
			double way = Math.PI * 2.0 * (vein + 0.8 * Shapes.hash(seed + 903 + vein * 3)) / 7.0;
			for (int step = 0; step < 16; step++) {
				int cx = (int) x;
				int cy = (int) y;
				if (cx < 0 || cy < 0 || cx >= SIZE || cy >= SIZE) {
					break;
				}
				int i = cy * SIZE + cx;
				crack[number][i] = Math.min(crack[number][i], 0.05F + 0.055F * step + 0.12F * Shapes.hash(seed + 950 + vein));
				way += 1.3 * (Shapes.hash(seed + 960 + vein * 17 + step) - 0.5);
				x += (float) Math.cos(way);
				y += (float) Math.sin(way);
			}
		}
	}

	// ----- Drawing it -----

	void draw(GuiGraphicsExtractor graphics, Camera3D camera, InfernoStory.Pose pose, Look look) {
		if (look.alpha <= 0.01F) {
			return;
		}
		start(camera, look.mirrored);
		Quaternionf turn = new Quaternionf(pose.turn());
		for (int number = 1; number <= 6; number++) {
			if (!side(number, turn, (float) pose.at().x, (float) pose.at().y, (float) pose.at().z, HALF)) {
				continue;
			}
			float heat = look.heat + look.top * FxMath.clamp01((n.y - 0.8F) * 5.0F);
			face(graphics, look.seven && number == InfernoThrow.SIX ? InfernoThrow.DEVIL : number, heat, look);
		}
	}

	private void start(Camera3D camera, boolean mirrored) {
		this.camera = camera;
		this.mirrored = mirrored;
		camera.eye(eye);
		if (mirrored) {
			eye[1] = -eye[1];
		}
	}

	/** Puts the plane of a side into {@link #n}, {@link #a}, {@link #b} and {@link #middle}; false if it is turned away. */
	private boolean side(int number, Quaternionf turn, float x, float y, float z, float half) {
		Vector3d out = InfernoStory.side(number);
		n.set(out);
		a.set(out.x != 0.0 ? 0.0F : 1.0F, 0.0F, out.x != 0.0 ? 1.0F : 0.0F);
		n.cross(a, b);
		turn.transform(n);
		turn.transform(a);
		turn.transform(b);
		middle.set(x, y, z).fma(half, n);
		return (eye[0] - middle.x) * n.x + (eye[1] - middle.y) * n.y + (eye[2] - middle.z) * n.z > 0.02F;
	}

	/** A place on the plane of the side, in pixels from its corner, on the stage. */
	private void stage(float x, float y) {
		float u = (x / SIZE * 2.0F - 1.0F) * HALF;
		float v = (y / SIZE * 2.0F - 1.0F) * HALF;
		float wy = middle.y + a.y * u + b.y * v;
		camera.project(middle.x + a.x * u + b.x * v, mirrored ? -wy : wy, middle.z + a.z * u + b.z * v, p);
	}

	private void quad(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
		stage(x0, y0);
		float ax = p[0];
		float ay = p[1];
		stage(x1, y1);
		float bx = p[0];
		float by = p[1];
		stage(x2, y2);
		float cx = p[0];
		float cy = p[1];
		stage(x3, y3);
		Paint.quad(graphics, ax, ay, bx, by, cx, cy, p[0], p[1], argb);
	}

	private void rect(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, int argb) {
		if (x1 - x0 > 1.0E-3F && y1 - y0 > 1.0E-3F) {
			quad(graphics, x0, y0, x1, y0, x1, y1, x0, y1, argb);
		}
	}

	private void face(GuiGraphicsExtractor graphics, int number, float heat, Look look) {
		float ex = eye[0] - middle.x;
		float ey = eye[1] - middle.y;
		float ez = eye[2] - middle.z;
		// Where the eye is over this side, in its pixels.
		float over = (ex * n.x + ey * n.y + ez * n.z) / PIXEL;
		float eyeX = ((ex * a.x + ey * a.y + ez * a.z) / HALF + 1.0F) / 2.0F * SIZE;
		float eyeY = ((ex * b.x + ey * b.y + ez * b.z) / HALF + 1.0F) / 2.0F * SIZE;
		float seen = over / (over + SUNK);
		float deeper = over / (over + SUNK + HOLE);
		for (int i = 0; i <= SIZE; i++) {
			deepX[i] = inside(eyeX + (i - eyeX) * seen);
			deepY[i] = inside(eyeY + (i - eyeY) * seen);
		}
		for (int y = 1; y < SIZE; y++) {
			for (int x = 1; x < SIZE; x++) {
				stage(deepX[x], deepY[y]);
				gridX[y * (SIZE + 1) + x] = p[0];
				gridY[y * (SIZE + 1) + x] = p[1];
			}
		}
		for (int y = 1; y < SIZE - 1; y++) {
			for (int x = 1; x < SIZE - 1; x++) {
				int i = y * SIZE + x;
				if (spill[number][i] >= 1.0F || deepX[x + 1] - deepX[x] < 1.0E-3F || deepY[y + 1] - deepY[y] < 1.0E-3F) {
					continue;
				}
				int k = y * (SIZE + 1) + x;
				int k2 = k + SIZE + 1;
				Paint.quad(graphics, gridX[k], gridY[k], gridX[k + 1], gridY[k + 1], gridX[k2 + 1], gridY[k2 + 1], gridX[k2], gridY[k2],
						color(number, x, y, heat, look));
			}
		}
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				if (hole(number, column, row)) {
					lava(graphics, at(column), at(row), eyeX, eyeY, deeper, heat, look, number * 9 + row * 3 + column);
				}
			}
		}
		rim(graphics, look);
		for (int i = 0; i < SIZE; i++) {
			pixel(graphics, number, i, 0, heat, look);
			pixel(graphics, number, i, SIZE - 1, heat, look);
			if (i > 0 && i < SIZE - 1) {
				pixel(graphics, number, 0, i, heat, look);
				pixel(graphics, number, SIZE - 1, i, heat, look);
			}
		}
		for (int corner = 0; corner < 4; corner++) {
			pixel(graphics, number, (corner & 1) == 0 ? 1 : SIZE - 2, corner < 2 ? 1 : SIZE - 2, heat, look);
		}
	}

	private static float inside(float x) {
		return Math.max(1.0F, Math.min(SIZE - 1.0F, x));
	}

	private void pixel(GuiGraphicsExtractor graphics, int number, int x, int y, float heat, Look look) {
		rect(graphics, x, y, x + 1, y + 1, color(number, x, y, heat, look));
	}

	/** The inner side of the frame, where the eye looks over the body onto it. */
	private void rim(GuiGraphicsExtractor graphics, Look look) {
		float far = SIZE - 1.0F;
		for (int side = 0; side < 4; side++) {
			boolean across = side < 2;
			boolean low = side % 2 == 0;
			float[] deep = across ? deepX : deepY;
			float from = low ? 1.0F : deep[SIZE - 1];
			float to = low ? deep[1] : far;
			if (to - from < 1.0E-3F) {
				continue;
			}
			float facing = low ? 1.0F : -1.0F;
			Vector3f way = across ? a : b;
			light(middle.x, middle.y, middle.z, way.x * facing, way.y * facing, way.z * facing, 0.0F);
			for (int i = 1; i < SIZE - 1; i++) {
				int argb = lit(GOLD[Shapes.hash(salt + side * 40 + i) < 0.35F ? 0 : 1], 0.0F, look.alpha * fade(middle.y));
				float edge = low ? 1.0F : far;
				float back = low ? to : from;
				float d0 = across ? deepY[i] : deepX[i];
				float d1 = across ? deepY[i + 1] : deepX[i + 1];
				if (across) {
					quad(graphics, edge, i, back, d0, back, d1, edge, i + 1, argb);
				} else {
					quad(graphics, i, edge, d0, back, d1, back, i + 1, edge, argb);
				}
			}
		}
	}

	/** A hole with lava in it: its walls, as far as they are seen, and the lava itself. */
	private void lava(GuiGraphicsExtractor graphics, int x, int y, float eyeX, float eyeY, float deeper, float heat, Look look, int seed) {
		float x0 = deepX[x];
		float x1 = deepX[x + 3];
		float y0 = deepY[y];
		float y1 = deepY[y + 3];
		if (x1 - x0 < 1.0E-3F || y1 - y0 < 1.0E-3F) {
			return;
		}
		float[] across = new float[4];
		float[] down = new float[4];
		for (int i = 0; i < 4; i++) {
			across[i] = Math.max(x0, Math.min(x1, eyeX + (x + i - eyeX) * deeper));
			down[i] = Math.max(y0, Math.min(y1, eyeY + (y + i - eyeY) * deeper));
		}
		float alpha = look.alpha * fade(middle.y);
		float bright = FxMath.clamp01(heat);
		int wall = FxMath.argb(alpha, FxMath.mix(0x2A0806, FxMath.mix(LAVA_DEEP, LAVA, 0.45F * heat), bright));
		int shade = FxMath.argb(alpha, FxMath.mix(0x1E0605, LAVA_DEEP, bright));
		quad(graphics, x0, y0, across[0], down[0], across[0], down[3], x0, y1, wall);
		quad(graphics, across[3], down[0], x1, y0, x1, y1, across[3], down[3], wall);
		quad(graphics, x0, y0, x1, y0, across[3], down[0], across[0], down[0], shade);
		quad(graphics, across[0], down[3], across[3], down[3], x1, y1, x0, y1, shade);
		for (int j = 0; j < 3; j++) {
			for (int i = 0; i < 3; i++) {
				// It seethes: every pixel has its own slow flicker.
				float own = 0.5F + 0.5F * FilmRig.noise(look.time * 3.0F + seed * 7.3F, 200 + seed * 9 + j * 3 + i);
				float hot = (i == 1 && j == 1 ? 0.75F : i == 1 || j == 1 ? 0.40F : 0.12F) + 0.35F * own + 0.35F * (heat - 1.0F);
				int color = hot < 0.5F ? FxMath.mix(LAVA, LAVA_HOT, hot * 2.0F) : FxMath.mix(LAVA_HOT, LAVA_WHITE, hot * 2.0F - 1.0F);
				rect(graphics, across[i], down[j], across[i + 1], down[j + 1], FxMath.argb(alpha, FxMath.mix(0x3A0C06, color, bright)));
			}
		}
	}

	/** The reflection fades with the height of what it shows. */
	private float fade(float y) {
		return mirrored ? FxMath.clamp01(1.0F - y / 3.0F) : 1.0F;
	}

	/** The colour of a pixel in the light that falls on it. */
	private int color(int number, int x, int y, float heat, Look look) {
		int i = y * SIZE + x;
		float u = ((x + 0.5F) / SIZE * 2.0F - 1.0F) * HALF;
		float v = ((y + 0.5F) / SIZE * 2.0F - 1.0F) * HALF;
		float wx = middle.x + a.x * u + b.x * v;
		float wy = middle.y + a.y * u + b.y * v;
		float wz = middle.z + a.z * u + b.z * v;
		float alpha = look.alpha * fade(wy);
		if (look.cracked > crack[number][i]) {
			float hot = FxMath.clamp01((look.cracked - crack[number][i]) * 3.0F);
			return FxMath.argb(alpha, FxMath.mix(LAVA_DEEP, LAVA_WHITE, hot * (0.55F + 0.45F * Shapes.hash(i + salt))));
		}
		boolean frame = frame(x, y);
		light(wx, wy, wz, n.x, n.y, n.z, frame ? 0.55F : 0.30F * (0.4F + Shapes.hash(i * 3 + salt)));
		return lit(skin[number][i], frame ? 0.0F : spill[number][i] * heat, alpha);
	}

	/** The light of the scene at a place that faces this way goes into {@link #light}; {@code gloss} is how much of a lamp it mirrors. */
	private void light(float x, float y, float z, float nx, float ny, float nz, float gloss) {
		float open = 0.72F + 0.28F * ny;
		float r = camera.ambient[0] * open;
		float g = camera.ambient[1] * open;
		float s = camera.ambient[2] * open;
		float vx = eye[0] - x;
		float vy = (mirrored ? -eye[1] : eye[1]) - y;
		float vz = eye[2] - z;
		float far = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
		for (Camera3D.Lamp lamp : camera.lamps) {
			float dx = lamp.far() ? lamp.x() : lamp.x() - x;
			float dy = lamp.far() ? lamp.y() : lamp.y() - y;
			float dz = lamp.far() ? lamp.z() : lamp.z() - z;
			float square = Math.max(1.0E-4F, dx * dx + dy * dy + dz * dz);
			float length = (float) Math.sqrt(square);
			float facing = (dx * nx + dy * ny + dz * nz) / length;
			facing = (facing + 0.12F) / 1.12F;
			if (facing <= 0.0F) {
				continue;
			}
			float power = lamp.power() * (lamp.far() ? 1.0F : 1.15F / (0.15F + square));
			float shine = power * facing;
			if (gloss > 0.0F) {
				float hx = dx / length + vx / far;
				float hy = dy / length + vy / far;
				float hz = dz / length + vz / far;
				float mirror = (hx * nx + hy * ny + hz * nz) / (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
				float square2 = mirror * mirror;
				float fourth = square2 * square2;
				float sixteenth = fourth * fourth * fourth * fourth;
				shine += power * gloss * 3.0F * sixteenth * fourth;
			}
			r += shine * (lamp.color() >> 16 & 255) / 255.0F;
			g += shine * (lamp.color() >> 8 & 255) / 255.0F;
			s += shine * (lamp.color() & 255) / 255.0F;
		}
		light[0] = r;
		light[1] = g;
		light[2] = s;
	}

	private int lit(int tint, float glow, float alpha) {
		float r = (tint >> 16 & 255) * light[0] + glow * 190.0F;
		float g = (tint >> 8 & 255) * light[1] + glow * 62.0F;
		float s = (tint & 255) * light[2] + glow * 10.0F;
		return FxMath.argb(alpha, shoulder(r) << 16 | shoulder(g) << 8 | shoulder(s));
	}

	/** Bright light fades into white instead of breaking off. */
	private static int shoulder(float value) {
		return Math.round(value < 180.0F ? value : 255.0F - 75.0F * (float) Math.exp((180.0F - value) / 75.0F));
	}

	// ----- Its pieces -----

	/** A piece of a burst die. */
	private final class Piece {
		private final int i;
		private final int j;
		private final int k;
		private final Vector3f at = new Vector3f();
		private final Quaternionf turned = new Quaternionf();
		private float depth;

		private Piece(int i, int j, int k) {
			this.i = i;
			this.j = j;
			this.k = k;
		}
	}

	private Piece[] pieces;

	/** Where a break is, from the middle of the die in blocks. */
	private static float cut(int i) {
		return (BREAKS[i] * 2.0F / SIZE - 1.0F) * HALF;
	}

	/**
	 * The die after it burst: it flies apart in blocks that are hot inside, fall and bounce on the floor.
	 *
	 * @param since seconds since the burst
	 * @param force how hard it burst, 1 as usual
	 * @param seven whether it is the devil's die, see {@link Look#seven}
	 */
	void burst(GuiGraphicsExtractor graphics, Camera3D camera, InfernoStory.Pose pose, float since, float force, boolean seven, float alpha) {
		if (alpha <= 0.01F) {
			return;
		}
		start(camera, false);
		if (pieces == null) {
			pieces = new Piece[PARTS * PARTS * PARTS - 8];
			int count = 0;
			for (int i = 0; i < PARTS; i++) {
				for (int j = 0; j < PARTS; j++) {
					for (int k = 0; k < PARTS; k++) {
						if (i % 3 == 0 || j % 3 == 0 || k % 3 == 0) {
							pieces[count++] = new Piece(i, j, k);
						}
					}
				}
			}
		}
		Quaternionf turn = new Quaternionf(pose.turn());
		for (Piece piece : pieces) {
			place(piece, pose, turn, since, force);
		}
		Arrays.sort(pieces, (one, other) -> Float.compare(one.depth, other.depth));
		// Far away a pixel of a piece is smaller than one of the screen.
		camera.project(0.0F, 0.0F, 0.0F, p);
		boolean fine = camera.zoom * p[2] * PIXEL > 1.2F;
		for (Piece piece : pieces) {
			piece(graphics, piece, since, fine, seven, alpha);
		}
	}

	private void place(Piece piece, InfernoStory.Pose pose, Quaternionf turn, float since, float force) {
		int seed = salt * 5000 + (piece.i * 16 + piece.j * 4 + piece.k) * 8;
		float x = (cut(piece.i) + cut(piece.i + 1)) / 2.0F;
		float y = (cut(piece.j) + cut(piece.j + 1)) / 2.0F;
		float z = (cut(piece.k) + cut(piece.k + 1)) / 2.0F;
		Vector3f out = turn.transform(new Vector3f(x, y, z));
		float speed = force * (3.0F + 5.0F * Shapes.hash(seed));
		float length = Math.max(0.2F, out.length());
		float vx = out.x / length * speed + 2.0F * (Shapes.hash(seed + 1) - 0.5F);
		float vy = out.y / length * speed * 0.7F + force * (4.0F + 6.0F * Shapes.hash(seed + 2));
		float vz = out.z / length * speed + 2.0F * (Shapes.hash(seed + 3) - 0.5F);
		float ground = 0.24F;
		float high = Math.max(ground, (float) pose.at().y + out.y);
		float slid = since;
		float g = 20.0F;
		// Up and down again, then two smaller bounces; then it lies.
		float left = since;
		float py = high;
		float up = vy;
		for (int bounce = 0; bounce < 3; bounce++) {
			float lands = (up + (float) Math.sqrt(up * up + 2.0F * g * (high - ground))) / g;
			if (left < lands) {
				py = high + up * left - g * left * left / 2.0F;
				left = -1.0F;
				break;
			}
			left -= lands;
			up = (up - g * lands) * -0.34F;
			high = ground;
			py = ground;
		}
		if (left >= 0.0F) {
			slid = since - left;
		}
		float drag = (1.0F - (float) Math.exp(-1.1F * slid)) / 1.1F;
		piece.at.set((float) pose.at().x + out.x + vx * drag, py, (float) pose.at().z + out.z + vz * drag);
		float angle = (5.0F + 10.0F * Shapes.hash(seed + 4)) * drag;
		Vector3f axis = new Vector3f(Shapes.hash(seed + 5) - 0.5F, Shapes.hash(seed + 6) - 0.5F, Shapes.hash(seed + 7) - 0.5F).normalize();
		piece.turned.setAngleAxis(angle, axis.x, axis.y, axis.z).mul(turn);
		piece.depth = camera.depth(piece.at.x, piece.at.y, piece.at.z);
	}

	private void piece(GuiGraphicsExtractor graphics, Piece piece, float since, boolean fine, boolean seven, float alpha) {
		int[] place = {piece.i, piece.j, piece.k};
		float cool = FxMath.clamp01(since / 1.5F);
		for (int number = 1; number <= 6; number++) {
			Vector3d way = InfernoStory.side(number);
			int axis = way.x != 0.0 ? 0 : way.y != 0.0 ? 1 : 2;
			boolean high = way.x + way.y + way.z > 0.0;
			float half = (cut(place[axis] + 1) - cut(place[axis])) / 2.0F;
			if (!side(number, piece.turned, piece.at.x, piece.at.y, piece.at.z, half)) {
				continue;
			}
			// The axes of the side and the part of it that this piece has.
			int across = axis == 0 ? 2 : 0;
			int down = axis == 1 ? 2 : 1;
			Vector3f n0 = new Vector3f(way);
			Vector3f a0 = new Vector3f(out(across));
			Vector3f b0 = n0.cross(a0, new Vector3f());
			boolean turned = b0.x + b0.y + b0.z < 0.0F;
			int x0 = BREAKS[place[across]];
			int x1 = BREAKS[place[across] + 1];
			int y0 = turned ? SIZE - BREAKS[place[down] + 1] : BREAKS[place[down]];
			int y1 = turned ? SIZE - BREAKS[place[down]] : BREAKS[place[down] + 1];
			boolean outer = high ? place[axis] == PARTS - 1 : place[axis] == 0;
			// The side is laid out from its own middle; the stage counts from the corner of the whole die.
			float mx = (x0 + x1) / 2.0F - SIZE / 2.0F;
			float my = (y0 + y1) / 2.0F - SIZE / 2.0F;
			middle.fma(-mx * PIXEL, a).fma(-my * PIXEL, b);
			int step = fine ? 1 : 2;
			light(piece.at.x, piece.at.y, piece.at.z, n.x, n.y, n.z, 0.0F);
			int face = seven && number == InfernoThrow.SIX ? InfernoThrow.DEVIL : number;
			for (int y = y0; y < y1; y += step) {
				for (int x = x0; x < x1; x += step) {
					int i = y * SIZE + x;
					int argb;
					if (outer) {
						argb = spill[face][i] >= 1.0F ? FxMath.argb(alpha, FxMath.mix(LAVA_HOT, LAVA_DEEP, cool)) : lit(skin[face][i], 0.3F * (1.0F - cool), alpha);
					} else {
						float hot = (1.0F - cool) * (0.55F + 0.75F * Shapes.hash(i + number * 300 + place[axis] * 31));
						argb = FxMath.argb(alpha, hot > 0.8F ? FxMath.mix(LAVA_HOT, LAVA_WHITE, (hot - 0.8F) * 2.0F) : hot > 0.4F ? FxMath.mix(LAVA_DEEP, LAVA_HOT, (hot - 0.4F) * 2.5F)
								: FxMath.mix(0x2A0C10, LAVA_DEEP, hot * 2.5F));
					}
					rect(graphics, x, y, Math.min(x1, x + step), Math.min(y1, y + step), argb);
				}
			}
		}
	}

	private static Vector3f out(int axis) {
		return new Vector3f(axis == 0 ? 1.0F : 0.0F, axis == 1 ? 1.0F : 0.0F, axis == 2 ? 1.0F : 0.0F);
	}
}
