package dev.rngdropfx.fx;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * A drop as one solid body that can be turned all the way round. A head or a block is a cube with rounded edges,
 * the hat layer of a head stands out from it as thick as Minecraft makes it, closed at its sides; a flat picture is
 * a plate as thick as one of its pixels. Every corner is where the camera sees it, so no gap opens between two
 * sides, and light falls on every corner by itself: it runs over the edges instead of ending at them.
 *
 * <p>The body is worked out once per texture and kept; drawing it turns, lights and sorts its faces.
 */
final class SolidItem {
	/** How far the hat stands out from a head of 8 pixels, and how round the edges are, in pixels. */
	private static final float HAT = 0.5F;
	private static final float ROUND = 0.42F;
	/** Steps of a rounded edge; even, so each side gives its colour to one half. */
	private static final int STEPS = 4;
	private static final int CELLS = 8;
	/** Below this alpha a pixel of a hat or a flat picture is a hole. */
	private static final int HOLE = 26;
	/** Where the lamp stands, as the camera sees it, in half widths of the body: up to the left, in front. */
	private static final float[] LAMP = {-2.2F, 2.9F, 3.4F};

	private static final int KEPT = 24;
	private static final Map<Identifier, SolidItem> BODIES = new LinkedHashMap<>(32, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Identifier, SolidItem> eldest) {
			return size() > KEPT;
		}
	};

	/** The sides of a cube: outward, and the ways its picture runs to the right and down, seen from outside. */
	private record Side(int[] out, int[] right, int[] down, int u, int v) {
	}

	/** World: y up, the front looks to +z; the places are those of a head in a skin, in pixels. */
	private static final Side[] SIDES = {
			new Side(new int[] {0, 0, 1}, new int[] {1, 0, 0}, new int[] {0, -1, 0}, 8, 8),
			new Side(new int[] {0, 0, -1}, new int[] {-1, 0, 0}, new int[] {0, -1, 0}, 24, 8),
			new Side(new int[] {-1, 0, 0}, new int[] {0, 0, 1}, new int[] {0, -1, 0}, 0, 8),
			new Side(new int[] {1, 0, 0}, new int[] {0, 0, -1}, new int[] {0, -1, 0}, 16, 8),
			new Side(new int[] {0, 1, 0}, new int[] {1, 0, 0}, new int[] {0, 0, 1}, 8, 0),
			new Side(new int[] {0, -1, 0}, new int[] {1, 0, 0}, new int[] {0, 0, -1}, 16, 0)};

	private final Identifier texture;
	private final int width;
	private final int height;
	/** The picture the body was made from: another one under the same name makes a new body. */
	private final Object source;
	/** Of every face: four corners, four normals, the piece of the picture. */
	private float[] corners = new float[1024 * 12];
	private float[] normals = new float[1024 * 12];
	private float[] pieces = new float[1024 * 4];
	private int count;
	/** Faces from here on stand out from the body and are drawn by their depth; from {@code last} on after all others. */
	private int outer;
	private int last = Integer.MAX_VALUE;
	/** Faces of the body that something lies on: they do not shine. */
	private boolean[] covered = new boolean[1024];
	/** Of a cube: which side and cell a face belongs to, as {@code side * 64 + row * 8 + column}. */
	private short[] cells = new short[1024];
	private boolean cube;
	private short cell;

	private float[] seen = new float[0];
	private int[] tints = new int[0];
	private int[] shine = new int[0];
	private long[] order = new long[0];

	private SolidItem(Identifier texture, int width, int height, Object source) {
		this.texture = texture;
		this.width = width;
		this.height = height;
		this.source = source;
	}

	// ----- Making a body -----

	/** The body of a head or a full block. */
	static SolidItem of(ItemImages.Cube cube) {
		AbstractTexture found = cube.head() ? Minecraft.getInstance().getTextureManager().getTexture(cube.texture()) : null;
		SolidItem known = BODIES.get(cube.texture());
		if (known != null && known.source == found) {
			return known;
		}
		SolidItem body = new SolidItem(cube.texture(), cube.width(), cube.height(), found);
		body.cube = true;
		if (cube.head()) {
			NativeImage skin = found instanceof DynamicTexture dynamic ? dynamic.getPixels() : null;
			boolean[][] hat = new boolean[SIDES.length][CELLS * CELLS];
			boolean[][] full = new boolean[SIDES.length][CELLS * CELLS];
			for (int s = 0; s < SIDES.length && skin != null; s++) {
				for (int i = 0; i < CELLS * CELLS; i++) {
					int alpha = skin.getPixel(32 + SIDES[s].u + i % CELLS, SIDES[s].v + i / CELLS) >>> 24;
					hat[s][i] = alpha >= HOLE;
					full[s][i] = alpha > 250;
				}
			}
			boolean[][] filled = new boolean[SIDES.length][];
			for (int s = 0; s < SIDES.length; s++) {
				boolean[] before = hat[s].clone();
				closeCorners(hat[s]);
				filled[s] = new boolean[before.length];
				for (int i = 0; i < before.length; i++) {
					filled[s][i] = hat[s][i] && !before[i];
				}
			}
			body.cube(4.0F, 1.0F, null, 0, 1.0F, null, full);
			body.outer = body.count;
			body.cube(4.0F + HAT, 1.0F, hat, 32, 1.0F, filled, null);
			body.scale(1.0F / 8.0F);
		} else {
			body.cube(4.0F, 0.0F, null, 0, cube.width() / 8.0F, null, null);
			body.outer = body.count;
			body.scale(1.0F / 8.0F);
		}
		body.trim();
		BODIES.put(cube.texture(), body);
		return body;
	}

	/** For tests: a plain cube, or a head whose hat covers these cells of every side. */
	static SolidItem forTest(boolean[] hat) {
		SolidItem body = new SolidItem(null, 16, 16, null);
		body.cube = true;
		if (hat == null) {
			body.cube(4.0F, 0.0F, null, 0, 2.0F, null, null);
			body.outer = body.count;
		} else {
			boolean[][] cells = new boolean[SIDES.length][];
			Arrays.fill(cells, hat);
			body.cube(4.0F + HAT, 1.0F, cells, 32, 1.0F, null, null);
		}
		body.trim();
		return body;
	}

	/** For tests: the corners of a face, four times x, y and z. */
	float[] face(int face) {
		return Arrays.copyOfRange(corners, face * 12, face * 12 + 12);
	}

	/** For tests: how a corner of a face looks out of the body. */
	float[] normal(int face, int corner) {
		return Arrays.copyOfRange(normals, face * 12 + corner * 3, face * 12 + corner * 3 + 3);
	}

	int faces() {
		return count;
	}

	/**
	 * Many hats leave out the pixels at the corners of the cube to look round. This one is round already, so there they
	 * would only be nicks: where both pixels beside a corner are there, the corner is filled up with the colour beside it.
	 */
	private static void closeCorners(boolean[] cells) {
		for (int j = 0; j < CELLS; j += CELLS - 1) {
			for (int i = 0; i < CELLS; i += CELLS - 1) {
				int beside = j * CELLS + (i == 0 ? 1 : CELLS - 2);
				int along = (j == 0 ? 1 : CELLS - 2) * CELLS + i;
				cells[j * CELLS + i] |= cells[beside] && (cells[along] || cells[j * CELLS + (i == 0 ? 2 : CELLS - 3)]);
			}
		}
	}

	/** The body of a flat picture, or null while its pixels are not there. */
	static SolidItem plate(Identifier texture, int width, int height) {
		if (!(Minecraft.getInstance().getTextureManager().getTexture(texture) instanceof DynamicTexture dynamic)) {
			return null;
		}
		SolidItem known = BODIES.get(texture);
		if (known != null && known.source == dynamic) {
			return known;
		}
		NativeImage picture = dynamic.getPixels();
		if (picture == null) {
			return null;
		}
		SolidItem body = new SolidItem(texture, width, height, dynamic);
		body.plate(picture);
		body.trim();
		BODIES.put(texture, body);
		return body;
	}

	/**
	 * The faces of a cube with rounded edges.
	 *
	 * @param half   half its width
	 * @param head   1 if the pieces of the picture lie where a skin has them, 0 if every side shows the whole picture
	 * @param there  which cells there are, or null for all of them; at a hole the cube is open and the faces around get sides
	 * @param shift  how far to the right in the skin the pieces lie
	 * @param texels how many texels wide a cell is
	 * @param filled cells that are there though the picture has a hole: they take the colour beside them; or null
	 * @param under  cells of this cube that nothing shows of, because a full cell of the hat lies on them; or null
	 */
	private void cube(float half, float head, boolean[][] there, int shift, float texels, boolean[][] filled, boolean[][] under) {
		float flat = half - ROUND;
		float cell = 2.0F * half / CELLS;
		float inside = 4.0F;
		for (int s = 0; s < SIDES.length; s++) {
			Side side = SIDES[s];
			float u = head > 0.0F ? side.u + shift : 0.0F;
			float v = head > 0.0F ? side.v : 0.0F;
			for (int j = 0; j < CELLS; j++) {
				for (int i = 0; i < CELLS; i++) {
					if (there != null && !there[s][j * CELLS + i]) {
						continue;
					}
					this.cell = (short) (s * 64 + j * CELLS + i);
					boolean hidden = under != null && surrounded(under[s], i, j);
					float a0 = i == 0 ? -flat : -half + cell * i;
					float a1 = i == CELLS - 1 ? flat : -half + cell * (i + 1);
					float b0 = j == 0 ? -flat : -half + cell * j;
					float b1 = j == CELLS - 1 ? flat : -half + cell * (j + 1);
					float u0 = u + (filled != null && filled[s][j * CELLS + i] ? i == 0 ? 1 : CELLS - 2 : i) * texels;
					float v0 = v + j * texels;
					covered(hidden);
					face(side, half, a0, b0, a1, b1, u0, v0, u0 + texels, v0 + texels);
					// The half of each rounded edge that belongs to this side.
					if (i == 0) {
						edge(side, -1, 0, half, b0, b1, u0, v0, texels);
					}
					if (i == CELLS - 1) {
						edge(side, 1, 0, half, b0, b1, u0, v0, texels);
					}
					if (j == 0) {
						edge(side, 0, -1, half, a0, a1, u0, v0, texels);
					}
					if (j == CELLS - 1) {
						edge(side, 0, 1, half, a0, a1, u0, v0, texels);
					}
					if ((i == 0 || i == CELLS - 1) && (j == 0 || j == CELLS - 1)) {
						corner(side, i == 0 ? -1 : 1, j == 0 ? -1 : 1, half, u0, v0, texels);
					}
					if (there != null) {
						walls(side, s, there, i, j, half, inside, a0, b0, a1, b1, u0, v0, texels);
					}
				}
			}
		}
	}

	private static boolean surrounded(boolean[] cells, int i, int j) {
		for (int y = Math.max(0, j - 1); y <= Math.min(CELLS - 1, j + 1); y++) {
			for (int x = Math.max(0, i - 1); x <= Math.min(CELLS - 1, i + 1); x++) {
				if (!cells[y * CELLS + x]) {
					return false;
				}
			}
		}
		return true;
	}

	/** A place on the cube: {@code out} from its middle, {@code a} to the right and {@code b} down on a side. */
	private static void place(Side side, float out, float a, float b, float[] to, int at) {
		for (int k = 0; k < 3; k++) {
			to[at + k] = side.out[k] * out + side.right[k] * a + side.down[k] * b;
		}
	}

	private void face(Side side, float out, float a0, float b0, float a1, float b1, float u0, float v0, float u1, float v1) {
		int q = next(u0, v0, u1, v1);
		place(side, out, a0, b0, corners, q * 12);
		place(side, out, a1, b0, corners, q * 12 + 3);
		place(side, out, a1, b1, corners, q * 12 + 6);
		place(side, out, a0, b1, corners, q * 12 + 9);
		for (int c = 0; c < 4; c++) {
			place(side, 1.0F, 0.0F, 0.0F, normals, q * 12 + c * 3);
		}
	}

	/** The rounded edge towards {@code (da, db)}: from the side itself to half way round. */
	private void edge(Side side, int da, int db, float half, float from, float to, float u, float v, float texels) {
		float flat = half - ROUND;
		for (int k = 0; k < STEPS / 2; k++) {
			double t0 = Math.PI / 2.0 * k / STEPS;
			double t1 = Math.PI / 2.0 * (k + 1) / STEPS;
			float n0 = (float) Math.cos(t0);
			float e0 = (float) Math.sin(t0);
			float n1 = (float) Math.cos(t1);
			float e1 = (float) Math.sin(t1);
			int q = next(u, v, u + texels, v + texels);
			float[][] at = {{n0, e0, from}, {n0, e0, to}, {n1, e1, to}, {n1, e1, from}};
			for (int c = 0; c < 4; c++) {
				float reach = flat + ROUND * at[c][1];
				float a = da != 0 ? da * reach : at[c][2];
				float b = db != 0 ? db * reach : at[c][2];
				place(side, flat + ROUND * at[c][0], a, b, corners, q * 12 + c * 3);
				place(side, at[c][0], da * at[c][1], db * at[c][1], normals, q * 12 + c * 3);
			}
			outward(q);
		}
	}

	/** The third of a rounded corner that belongs to this side. */
	private void corner(Side side, int da, int db, float half, float u, float v, float texels) {
		float flat = half - ROUND;
		// From the corner of the side along both of its edges to the middle of the ball.
		int n = STEPS / 2;
		float[][][] ball = new float[n + 1][n + 1][3];
		for (int i = 0; i <= n; i++) {
			for (int j = 0; j <= n; j++) {
				float x = (float) Math.tan(Math.PI / 4.0 * i / n);
				float y = (float) Math.tan(Math.PI / 4.0 * j / n);
				float length = (float) Math.sqrt(1.0F + x * x + y * y);
				ball[i][j] = new float[] {1.0F / length, da * x / length, db * y / length};
			}
		}
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				int q = next(u, v, u + texels, v + texels);
				float[][] at = {ball[i][j], ball[i + 1][j], ball[i + 1][j + 1], ball[i][j + 1]};
				for (int c = 0; c < 4; c++) {
					place(side, flat + ROUND * at[c][0], da * flat + ROUND * at[c][1], db * flat + ROUND * at[c][2], corners, q * 12 + c * 3);
					place(side, at[c][0], at[c][1], at[c][2], normals, q * 12 + c * 3);
				}
				outward(q);
			}
		}
	}

	/** The sides of a cell of the hat towards its holes, down to the head. */
	private void walls(Side side, int s, boolean[][] there, int i, int j, float half, float inside, float a0, float b0, float a1, float b1, float u,
			float v, float texels) {
		int[][] ways = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
		for (int[] way : ways) {
			int x = i + way[0];
			int y = j + way[1];
			boolean beyond = x < 0 || y < 0 || x >= CELLS || y >= CELLS;
			if (beyond ? across(there, s, i, j, way) : there[s][y * CELLS + x]) {
				continue;
			}
			float deep = beyond ? inside - ROUND : inside - 0.02F;
			float da = way[0];
			float db = way[1];
			float top = half;
			float reachTop;
			if (beyond) {
				// Half way round the edge, then straight in.
				float flat = half - ROUND;
				float half45 = (float) Math.sqrt(0.5);
				top = flat + ROUND * half45;
				reachTop = top;
			} else {
				reachTop = way[0] < 0 || way[1] < 0 ? way[0] != 0 ? -a0 : -b0 : way[0] != 0 ? a1 : b1;
			}
			float reachDeep = beyond ? deep : reachTop;
			int q = next(u, v, u + texels, v + texels);
			float from = way[0] != 0 ? b0 : a0;
			float to = way[0] != 0 ? b1 : a1;
			float[][] at = {{top, reachTop, from}, {top, reachTop, to}, {deep, reachDeep, to}, {deep, reachDeep, from}};
			for (int c = 0; c < 4; c++) {
				float a = way[0] != 0 ? da * at[c][1] : at[c][2];
				float b = way[1] != 0 ? db * at[c][1] : at[c][2];
				place(side, at[c][0], a, b, corners, q * 12 + c * 3);
				place(side, beyond ? -0.7F : 0.0F, beyond ? da * 0.7F : da, beyond ? db * 0.7F : db, normals, q * 12 + c * 3);
			}
			outward(q);
		}
	}

	/** Whether the cell on the neighbouring side that meets this one at the edge is there. */
	private static boolean across(boolean[][] there, int s, int i, int j, int[] way) {
		float[] at = new float[3];
		// A point right on the other side of the edge.
		float a = way[0] != 0 ? way[0] : (i + 0.5F) / CELLS * 2.0F - 1.0F;
		float b = way[1] != 0 ? way[1] : (j + 0.5F) / CELLS * 2.0F - 1.0F;
		place(SIDES[s], 1.0F - 1.0F / CELLS, a, b, at, 0);
		for (int o = 0; o < SIDES.length; o++) {
			Side other = SIDES[o];
			if (o == s || dot(other.out, at) < 0.99F) {
				continue;
			}
			int x = (int) ((dot(other.right, at) + 1.0F) / 2.0F * CELLS);
			int y = (int) ((dot(other.down, at) + 1.0F) / 2.0F * CELLS);
			return there[o][Math.max(0, Math.min(CELLS - 1, y)) * CELLS + Math.max(0, Math.min(CELLS - 1, x))];
		}
		return false;
	}

	private static float dot(int[] a, float[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	/** A plate cut out along the pixels of a picture, its longer side 1 wide. */
	private void plate(NativeImage picture) {
		int w = picture.getWidth();
		int h = picture.getHeight();
		float unit = 1.0F / Math.max(w, h);
		// As thick as a pixel of a picture of 16.
		float thick = 1.0F / 32.0F;
		boolean[] solid = new boolean[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				solid[y * w + x] = picture.getPixel(x, y) >>> 24 >= 110;
			}
		}
		float left = -w * unit / 2.0F;
		float top = h * unit / 2.0F;
		// The rim, in runs of the same border so a big picture does not become thousands of faces.
		for (int way = -1; way <= 1; way += 2) {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					if (!solid[y * w + x] || y + way >= 0 && y + way < h && solid[(y + way) * w + x]) {
						continue;
					}
					int end = x + 1;
					while (end < w && solid[y * w + end] && !(y + way >= 0 && y + way < h && solid[(y + way) * w + end])) {
						end++;
					}
					float edge = top - (way < 0 ? y : y + 1) * unit;
					rim(left + x * unit, edge, left + end * unit, edge, thick, 0.0F, -way, x, y, end, y + 1);
					x = end - 1;
				}
			}
			for (int x = 0; x < w; x++) {
				for (int y = 0; y < h; y++) {
					if (!solid[y * w + x] || x + way >= 0 && x + way < w && solid[y * w + x + way]) {
						continue;
					}
					int end = y + 1;
					while (end < h && solid[end * w + x] && !(x + way >= 0 && x + way < w && solid[end * w + x + way])) {
						end++;
					}
					float edge = left + (way < 0 ? x : x + 1) * unit;
					rim(edge, top - y * unit, edge, top - end * unit, thick, way, 0.0F, x, y, x + 1, end);
					y = end - 1;
				}
			}
		}
		outer = 0;
		last = count;
		for (int side = -1; side <= 1; side += 2) {
			// In pieces, so the light can run over it and its perspective is right.
			int n = 6;
			for (int j = 0; j < n; j++) {
				for (int i = 0; i < n; i++) {
					int q = next(w * i / (float) n, h * j / (float) n, w * (i + 1) / (float) n, h * (j + 1) / (float) n);
					float[][] at = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
					for (int c = 0; c < 4; c++) {
						set(corners, q, c, left + at[c][0] / n * w * unit, top - at[c][1] / n * h * unit, side * thick);
						set(normals, q, c, 0.0F, 0.0F, side);
					}
					covered[q] = true;
					turned(q);
				}
			}
		}
	}

	private void rim(float x0, float y0, float x1, float y1, float thick, float nx, float ny, int u0, int v0, int u1, int v1) {
		boolean across = v1 - v0 == 1 && ny != 0.0F;
		int q = next(u0, v0, u1, v1);
		// The corners run around the face, the picture's first corner first: along the rim, then to the back.
		set(corners, q, 0, x0, y0, thick);
		if (across) {
			set(corners, q, 1, x1, y1, thick);
			set(corners, q, 2, x1, y1, -thick);
			set(corners, q, 3, x0, y0, -thick);
		} else {
			set(corners, q, 1, x0, y0, -thick);
			set(corners, q, 2, x1, y1, -thick);
			set(corners, q, 3, x1, y1, thick);
		}
		for (int c = 0; c < 4; c++) {
			set(normals, q, c, nx, ny, 0.0F);
		}
		covered[q] = true;
		turned(q);
	}

	private static void set(float[] to, int q, int corner, float x, float y, float z) {
		to[q * 12 + corner * 3] = x;
		to[q * 12 + corner * 3 + 1] = y;
		to[q * 12 + corner * 3 + 2] = z;
	}

	private int next(float u0, float v0, float u1, float v1) {
		int q = count++;
		if (q >= covered.length) {
			corners = Arrays.copyOf(corners, corners.length * 2);
			normals = Arrays.copyOf(normals, normals.length * 2);
			pieces = Arrays.copyOf(pieces, pieces.length * 2);
			boolean last = covered[q - 1];
			cells = Arrays.copyOf(cells, cells.length * 2);
			covered = Arrays.copyOf(covered, covered.length * 2);
			Arrays.fill(covered, q, covered.length, last);
		}
		cells[q] = cell;
		// A hair inside, so a neighbouring pixel never shows at the seam.
		float in = 0.02F;
		pieces[q * 4] = u0 + in;
		pieces[q * 4 + 1] = v0 + in;
		pieces[q * 4 + 2] = u1 - in;
		pieces[q * 4 + 3] = v1 - in;
		return q;
	}

	/** Whether the faces that follow are hidden from the light. */
	private void covered(boolean hidden) {
		Arrays.fill(covered, count, covered.length, hidden);
	}

	/** Turns a face around if its corners do not run clockwise as seen from outside; its piece of the picture is one pixel. */
	private void outward(int q) {
		if (inward(q)) {
			swap(q, 1, 3);
		}
	}

	/** The same for a face with a bigger piece of the picture, which stays where it is. */
	private void turned(int q) {
		if (inward(q)) {
			swap(q, 0, 1);
			swap(q, 2, 3);
			float u = pieces[q * 4];
			pieces[q * 4] = pieces[q * 4 + 2];
			pieces[q * 4 + 2] = u;
		}
	}

	private void swap(int q, int one, int other) {
		int a = q * 12 + one * 3;
		int b = q * 12 + other * 3;
		for (int k = 0; k < 3; k++) {
			float c = corners[a + k];
			corners[a + k] = corners[b + k];
			corners[b + k] = c;
			float n = normals[a + k];
			normals[a + k] = normals[b + k];
			normals[b + k] = n;
		}
	}

	private boolean inward(int q) {
		int o = q * 12;
		float ex = corners[o + 6] - corners[o];
		float ey = corners[o + 7] - corners[o + 1];
		float ez = corners[o + 8] - corners[o + 2];
		float fx = corners[o + 9] - corners[o + 3];
		float fy = corners[o + 10] - corners[o + 4];
		float fz = corners[o + 11] - corners[o + 5];
		float x = ey * fz - ez * fy;
		float y = ez * fx - ex * fz;
		float z = ex * fy - ey * fx;
		return x * normals[o] + y * normals[o + 1] + z * normals[o + 2] > 0.0F;
	}

	private void scale(float by) {
		for (int i = 0; i < count * 12; i++) {
			corners[i] *= by;
		}
	}

	private void trim() {
		corners = Arrays.copyOf(corners, count * 12);
		normals = Arrays.copyOf(normals, count * 12);
		pieces = Arrays.copyOf(pieces, count * 4);
		covered = Arrays.copyOf(covered, count);
		cells = Arrays.copyOf(cells, count);
		seen = new float[count * 8];
		tints = new int[count * 4];
		shine = new int[count * 4];
		order = new long[count];
	}

	// ----- Drawing it -----

	/**
	 * Draws the body around ({@code cx}, {@code cy}).
	 *
	 * @param unit   stage units per width of the body
	 * @param spin   how far it is turned around its upright axis, in radians; 0 shows its front
	 * @param pitch  how far the camera looks down onto it (negative: up from below)
	 * @param tilt   how far the picture is turned
	 * @param bounce the colour of the light that comes back from below, 0 for none
	 * @param tint   the colour the picture is multiplied with, 0xFFFFFF to keep it
	 */
	void draw(GuiGraphicsExtractor graphics, float cx, float cy, float unit, float spin, float pitch, float tilt, float alpha, int bounce, int tint) {
		int opacity = Math.round(255.0F * FxMath.clamp01(alpha));
		if (opacity <= 2 || unit < 0.5F) {
			return;
		}
		float cs = (float) Math.cos(spin);
		float ss = (float) Math.sin(spin);
		float cp = (float) Math.cos(pitch);
		float sp = (float) Math.sin(pitch);
		float ct = (float) Math.cos(tilt);
		float st = (float) Math.sin(tilt);
		int shown = 0;
		if (cube) {
			rank(-EYE * cp * ss, EYE * sp, EYE * cp * cs);
		}
		float tr = (tint >> 16 & 255) / 255.0F;
		float tg = (tint >> 8 & 255) / 255.0F;
		float tb = (tint & 255) / 255.0F;
		float br = (bounce >> 16 & 255) / 255.0F;
		float bg = (bounce >> 8 & 255) / 255.0F;
		float bb = (bounce & 255) / 255.0F;
		for (int q = 0; q < count; q++) {
			float depth = 0.0F;
			int s = q * 8;
			for (int c = 0; c < 4; c++) {
				int o = q * 12 + c * 3;
				float x = corners[o];
				float y = corners[o + 1];
				float z = corners[o + 2];
				float x1 = x * cs + z * ss;
				float z1 = -x * ss + z * cs;
				float y2 = y * cp - z1 * sp;
				float z2 = y * sp + z1 * cp;
				float near = EYE / (EYE - z2);
				float px = x1 * near;
				float py = -y2 * near;
				seen[s + c * 2] = cx + (px * ct - py * st) * unit;
				seen[s + c * 2 + 1] = cy + (px * st + py * ct) * unit;
				depth += z2;
			}
			float area = (seen[s + 4] - seen[s]) * (seen[s + 7] - seen[s + 3]) - (seen[s + 5] - seen[s + 1]) * (seen[s + 6] - seen[s + 2]);
			if (area <= 0.0F) {
				continue;
			}
			for (int c = 0; c < 4; c++) {
				int o = q * 12 + c * 3;
				float nx = normals[o] * cs + normals[o + 2] * ss;
				float n1 = -normals[o] * ss + normals[o + 2] * cs;
				float ny = normals[o + 1] * cp - n1 * sp;
				float nz = normals[o + 1] * sp + n1 * cp;
				float x = corners[o] * cs + corners[o + 2] * ss;
				float z1 = -corners[o] * ss + corners[o + 2] * cs;
				float y = corners[o + 1] * cp - z1 * sp;
				float z = corners[o + 1] * sp + z1 * cp;
				float lx = LAMP[0] * 0.5F - x;
				float ly = LAMP[1] * 0.5F - y;
				float lz = LAMP[2] * 0.5F - z;
				float ll = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
				float lit = Math.max(0.0F, (nx * lx + ny * ly + nz * lz) / ll);
				float near = Math.min(1.25F, 2.3F / ll);
				// A little light also comes from the eye, so that no side turns black.
				float light = 0.54F + 0.60F * lit * near + 0.16F * Math.max(0.0F, nz);
				// From below comes the light of what it floats over.
				float back = 0.34F * Math.max(0.0F, -ny * 0.8F + 0.25F - 0.25F * nz);
				tints[q * 4 + c] = opacity << 24 | tone((light + back * br) * tr) << 16 | tone((light + back * bg) * tg) << 8
						| tone((light + back * bb) * tb);
				// Half way between the lamp and the eye: there it shines.
				float ex = -x;
				float ey = -y;
				float ez = EYE - z;
				float el = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
				float hx = lx / ll + ex / el;
				float hy = ly / ll + ey / el;
				float hz = lz / ll + ez / el;
				float gloss = Math.max(0.0F, (nx * hx + ny * hy + nz * hz) / (float) Math.sqrt(hx * hx + hy * hy + hz * hz));
				gloss *= gloss;
				gloss *= gloss;
				gloss *= gloss;
				gloss *= gloss;
				// And where it turns away from the eye the light behind it catches it.
				float rim = 1.0F - Math.max(0.0F, (nx * ex + ny * ey + nz * ez) / el);
				rim *= rim * rim;
				shine[q * 4 + c] = Math.round(opacity * Math.min(0.6F, 0.34F * gloss * gloss + 0.30F * rim));
			}
			order[shown++] = (cube ? place(q) : (long) Float.floatToIntBits(depth + (q >= last ? 128.0F : 64.0F))) << 32 | q;
		}
		Arrays.sort(order, 0, shown);
		// The far half of the hat, the head with its shine, then the near half of the hat with its own.
		int glow = bounce == 0 ? 0xFFFFFF : FxMath.mix(bounce, 0xFFFFFF, 0.6F);
		int from = 0;
		for (int layer = 0; layer < 3 && from < shown; layer++) {
			int to = shown;
			if (cube && layer < 2) {
				to = from;
				while (to < shown && order[to] >>> 32 < (layer + 1L) << LAYER) {
					to++;
				}
			}
			for (int k = from; k < to; k++) {
				int q = (int) order[k];
				int s = q * 8;
				int p = q * 4;
				Paint.texture(graphics, texture, width, height, pieces[p], pieces[p + 1], pieces[p + 2], pieces[p + 3], seen[s], seen[s + 1], seen[s + 2],
						seen[s + 3], seen[s + 4], seen[s + 5], seen[s + 6], seen[s + 7], tints[p], tints[p + 1], tints[p + 2], tints[p + 3]);
			}
			for (int k = from; k < to && (layer > 0 || !cube); k++) {
				int q = (int) order[k];
				int p = q * 4;
				if (covered[q] || (shine[p] | shine[p + 1] | shine[p + 2] | shine[p + 3]) < 4) {
					continue;
				}
				int s = q * 8;
				Paint.quad(graphics, seen[s], seen[s + 1], seen[s + 2], seen[s + 3], seen[s + 4], seen[s + 5], seen[s + 6], seen[s + 7],
						shine[p] << 24 | glow, shine[p + 1] << 24 | glow, shine[p + 2] << 24 | glow, shine[p + 3] << 24 | glow);
			}
			from = to;
		}
	}

	/** Bits below the layer in a face's place in the order: the side's rank and how near its cell is. */
	private static final int LAYER = 24;
	/** How far the eye is from the middle, in widths of the body. */
	private static final float EYE = 5.0F;

	private final float[] facing = new float[SIDES.length];
	private final int[] ranks = new int[SIDES.length];
	private final float[] eyeRight = new float[SIDES.length];
	private final float[] eyeDown = new float[SIDES.length];

	/** Which sides of the cube lie in front of the others for an eye at this place, and where on them it looks from. */
	private void rank(float x, float y, float z) {
		float[] eye = {x, y, z};
		for (int s = 0; s < SIDES.length; s++) {
			facing[s] = dot(SIDES[s].out, eye);
			eyeRight[s] = (dot(SIDES[s].right, eye) + 0.5F) * CELLS - 0.5F;
			eyeDown[s] = (dot(SIDES[s].down, eye) + 0.5F) * CELLS - 0.5F;
		}
		for (int s = 0; s < SIDES.length; s++) {
			ranks[s] = 0;
			for (int o = 0; o < SIDES.length; o++) {
				if (facing[o] < facing[s] || facing[o] == facing[s] && o < s) {
					ranks[s]++;
				}
			}
		}
	}

	/**
	 * When a face of a cube is drawn. The head is convex, so its faces never lie over each other. The hat is a shell
	 * of boxes: those on far sides come before the head, those on near sides after it, the side the eye looks at
	 * most last, and on one side the boxes further from the eye first. That order is right from every direction.
	 */
	private long place(int q) {
		if (q < outer) {
			return 1L << LAYER;
		}
		int s = cells[q] >> 6;
		float away = Math.abs((cells[q] & 7) - clampCell(eyeRight[s])) + Math.abs((cells[q] >> 3 & 7) - clampCell(eyeDown[s]));
		return (facing[s] > 0.5F ? 2L : 0L) << LAYER | (long) ranks[s] << 16 | Math.round((16.0F - away) * 1000.0F);
	}

	private static float clampCell(float at) {
		return Math.max(-0.5F, Math.min(CELLS - 0.5F, at));
	}

	private static int tone(float light) {
		return Math.min(255, Math.round(255.0F * light));
	}
}
