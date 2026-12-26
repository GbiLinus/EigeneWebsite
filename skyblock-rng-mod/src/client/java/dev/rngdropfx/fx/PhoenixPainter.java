package dev.rngdropfx.fx;

import java.util.Arrays;

import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The long Phoenix film without any shader, for the preview in the menu, for players who switched the film look off and
 * for computers that are too slow for the {@link PhoenixStudio} or show its colours wrong. The same phoenix, the same
 * camera and the same embers, but each side of a box is one plain shape, and the ones farther away are drawn first.
 */
final class PhoenixPainter {
	/** How many of the embers it draws. */
	private static final double EMBERS = 0.30;
	/** From this distance on the lens sees something. */
	private static final double NEAR = 0.06;
	/** Half the height of the stage: a height of 1 as {@link PhoenixStory.Camera#see} counts it. */
	private static final double HALF = SceneFrame.HEIGHT / 2.0;

	/** From cream to dark red, the same as in {@code phoenix_box.fsh}. */
	private static final float[][] RAMP = {{1.0F, 0.980F, 0.880F}, {1.0F, 0.925F, 0.660F}, {1.0F, 0.835F, 0.370F}, {1.0F, 0.690F, 0.200F}, {1.0F, 0.520F, 0.105F},
			{0.960F, 0.345F, 0.085F}, {0.850F, 0.205F, 0.090F}, {0.660F, 0.105F, 0.115F}, {0.430F, 0.045F, 0.110F}};
	/** The corners of the side at the upper end of each axis of a box, around it, as the signs of the three axes. */
	private static final int[][][] SIDES = {{{1, -1, -1}, {1, 1, -1}, {1, 1, 1}, {1, -1, 1}}, {{-1, 1, -1}, {1, 1, -1}, {1, 1, 1}, {-1, 1, 1}},
			{{-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}}};

	private static final int FACES = PhoenixModel.BOXES * 3;
	private static final PhoenixModel MODEL = new PhoenixModel();
	private static final PhoenixEmbers.Rows ROWS = new PhoenixEmbers.Rows();
	private static final float[] CORNERS = new float[FACES * 8];
	private static final int[] COLORS = new int[FACES * 4];
	private static final long[] ORDER = new long[FACES];

	private PhoenixPainter() {
	}

	/** The film at a moment of the story. */
	static final class Picture {
		private final SceneFrame frame;
		private final double t;
		private final PhoenixStory.Look look;
		private final PhoenixStory.Camera camera;
		private final double[] basis;
		private final double[] eye;
		private final double scale;
		private final double shadow;

		Picture(SceneFrame frame, double t) {
			this.frame = frame;
			this.t = t;
			this.look = PhoenixStory.look(t);
			this.camera = PhoenixStory.camera(t);
			this.basis = camera.basis();
			this.eye = camera.eye();
			this.scale = HALF / camera.tangent();
			this.shadow = look.hole * 2.45;
		}

		/**
		 * The set, the phoenix and its embers.
		 *
		 * @param window the rectangle of the screen the film has, in GUI units
		 * @param fine   true if there is time for the better picture of the singularity
		 */
		void draw(GuiGraphicsExtractor graphics, FilmWindow window, boolean fine) {
			if (look.hole > 0.004F || look.light > 0.002F) {
				singularity(graphics, window, fine);
			} else {
				Paint.fill(graphics, window.x0(), window.y0(), window.x1(), window.y1(), 0xFF000000);
			}
			frame.push(graphics);
			frame.clip(graphics);
			for (int i = 0; i < look.lights; i++) {
				float[] glow = look.glows[i];
				graphics.pose().pushMatrix();
				graphics.pose().translate(glow[0] * SceneFrame.WIDTH, (1.0F - glow[1]) * SceneFrame.HEIGHT);
				graphics.pose().scale(glow[2], glow[3]);
				Shapes.light(graphics, 0.0F, 0.0F, SceneFrame.HEIGHT, color(glow[4], glow[5], glow[6]));
				graphics.pose().popMatrix();
			}
			PhoenixEmbers.get().at(t, EMBERS, ROWS);
			PhoenixStory.Bird bird = PhoenixStory.bird(t);
			if (bird == null) {
				embers(graphics, 0.0, Double.MAX_VALUE);
			} else {
				double[] at = bird.at();
				double far = camera.see(at[0], at[1], at[2])[2];
				embers(graphics, far, Double.MAX_VALUE);
				phoenix(graphics, bird);
				embers(graphics, 0.0, far);
			}
			frame.unclip(graphics);
			frame.pop(graphics);
		}

		/** The flash of the explosion, and the black at the beginning. */
		void front(GuiGraphicsExtractor graphics, FilmWindow window, boolean flash) {
			float white = FxMath.clamp01(look.white * (flash ? 0.85F : 0.2F));
			if (white > 0.01F) {
				Paint.fill(graphics, window.x0(), window.y0(), window.x1(), window.y1(), FxMath.argb(white, FxMath.mix(0xFF8A2A, 0xFFF6E0, white)));
			}
			if (look.black > 0.003F) {
				Paint.fill(graphics, window.x0(), window.y0(), window.x1(), window.y1(), FxMath.argb(FxMath.clamp01(look.black), 0x000000));
			}
		}

		private void singularity(GuiGraphicsExtractor graphics, FilmWindow window, boolean fine) {
			double far = Math.sqrt(eye[0] * eye[0] + eye[1] * eye[1] + eye[2] * eye[2]);
			float scale = (float) (Cosmos.FAR / far);
			Cosmos space = new Cosmos();
			space.size = look.hole * scale;
			space.down = (float) Math.asin(eye[2] / far);
			space.around = (float) Math.atan2(eye[0], -eye[1]);
			space.cloud = look.cloud * scale;
			space.ring = look.ring;
			space.white = look.ringWhite;
			space.beams = look.beams;
			space.light = look.light;
			space.zoom = (float) (Cosmos.VIEW / camera.tangent());
			space.tilt = (float) camera.roll();
			space.x = frame.screenX(SceneFrame.WIDTH / 2.0F);
			space.y = frame.screenY(SceneFrame.HEIGHT / 2.0F);
			space.half = SceneFrame.HEIGHT / 2.0F * frame.scale;
			space.draw(graphics, window.x0(), window.y0(), window.x1(), window.y1(), (float) t, fine ? Cosmos.GOOD : Cosmos.CHEAP);
		}

		/** Whether the hole hides a place. */
		private boolean hidden(double x, double y, double z) {
			if (shadow <= 0.0) {
				return false;
			}
			double dx = x - eye[0];
			double dy = y - eye[1];
			double dz = z - eye[2];
			double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
			double along = -(eye[0] * dx + eye[1] * dy + eye[2] * dz) / far;
			double miss = eye[0] * eye[0] + eye[1] * eye[1] + eye[2] * eye[2] - along * along;
			return miss < shadow * shadow && far > along;
		}

		/** All embers whose distance lies between the two. */
		private void embers(GuiGraphicsExtractor graphics, double from, double to) {
			for (int i = 0; i < ROWS.count; i++) {
				int row = i * PhoenixEmbers.ROW;
				double x = ROWS.rows[row] - eye[0];
				double y = ROWS.rows[row + 1] - eye[1];
				double z = ROWS.rows[row + 2] - eye[2];
				double far = -(basis[6] * x + basis[7] * y + basis[8] * z);
				if (far < NEAR || far <= from || far > to || hidden(ROWS.rows[row], ROWS.rows[row + 1], ROWS.rows[row + 2])) {
					continue;
				}
				double k = scale / far;
				float sx = (float) (SceneFrame.WIDTH / 2.0 + (basis[0] * x + basis[1] * y + basis[2] * z) * k);
				float sy = (float) (SceneFrame.HEIGHT / 2.0 - (basis[3] * x + basis[4] * y + basis[5] * z) * k);
				float size = (float) (ROWS.rows[row + 3] * k);
				float alpha = ROWS.rows[row + 14];
				int color = color(ROWS.rows[row + 11], ROWS.rows[row + 12], ROWS.rows[row + 13]) & 0xFFFFFF;
				double px = ROWS.rows[row + 8];
				double py = ROWS.rows[row + 9];
				double pz = ROWS.rows[row + 10];
				float wayX = (float) ((basis[0] * px + basis[1] * py + basis[2] * pz) * k);
				float wayY = (float) (-(basis[3] * px + basis[4] * py + basis[5] * pz) * k);
				float long_ = (float) Math.hypot(wayX, wayY);
				if (long_ > size) {
					// Drawn out along its way: sharp in front, thin and gone behind.
					float nx = -wayY / long_ * size;
					float ny = wayX / long_ * size;
					int head = FxMath.argb(alpha, color);
					int tail = FxMath.argb(0.25F * alpha, color);
					Paint.quad(graphics, sx - wayX - nx * 0.4F, sy - wayY - ny * 0.4F, sx - wayX + nx * 0.4F, sy - wayY + ny * 0.4F, sx + nx, sy + ny, sx - nx, sy - ny,
							tail, tail, head, head);
				} else {
					// A little square that tumbles.
					float turn = ROWS.rows[row + 7];
					float cos = size * 1.3F * (float) Math.cos(turn);
					float sin = size * 1.3F * (float) Math.sin(turn);
					Paint.quad(graphics, sx + cos, sy + sin, sx - sin, sy + cos, sx - cos, sy - sin, sx + sin, sy - cos, FxMath.argb(alpha, color));
				}
				// A faint light in yellow would look green.
				Shapes.light(graphics, sx, sy, 2.0F + size * 3.0F, FxMath.argb(0.30F * alpha, FxMath.mix(color, 0xFF5A10, 0.6F)));
			}
		}

		// ----- The phoenix -----

		private void phoenix(GuiGraphicsExtractor graphics, PhoenixStory.Bird bird) {
			MODEL.build(bird.pose());
			double[] stand = PhoenixStory.stand(bird);
			int faces = 0;
			double[] box = new double[12];
			float[] seen = new float[8];
			for (int i = 0; i < MODEL.boxes(); i++) {
				int row = i * PhoenixModel.ROW;
				float fresh = world(row, bird, stand, box);
				if (fresh < 0.0F || hidden(box[0], box[1], box[2])) {
					continue;
				}
				for (int axis = 0; axis < 3; axis++) {
					// Of two opposite sides only one can be seen.
					int a = 3 + axis * 3;
					double toEye = (eye[0] - box[0]) * box[a] + (eye[1] - box[1]) * box[a + 1] + (eye[2] - box[2]) * box[a + 2];
					double long2 = box[a] * box[a] + box[a + 1] * box[a + 1] + box[a + 2] * box[a + 2];
					if (Math.abs(toEye) <= long2 || long2 < 1.0E-12) {
						continue;
					}
					int side = toEye > 0.0 ? 1 : -1;
					double far = side(box, axis, side, seen);
					if (far < NEAR) {
						continue;
					}
					double unit = side / Math.sqrt(long2);
					double nx = box[a] * unit;
					double ny = box[a + 1] * unit;
					double nz = box[a + 2] * unit;
					float heat0 = MODEL.rows[row + PhoenixModel.HEAT];
					float heat1 = MODEL.rows[row + PhoenixModel.HEAT + 1];
					int kind = (int) MODEL.rows[row + PhoenixModel.KIND];
					// The colour runs from one end of the first axis to the other.
					int low = shade(axis == 0 && side > 0 ? heat1 : heat0, kind, nx, ny, nz, fresh);
					int high = shade(axis == 0 && side < 0 ? heat0 : heat1, kind, nx, ny, nz, fresh);
					System.arraycopy(seen, 0, CORNERS, faces * 8, 8);
					for (int c = 0; c < 4; c++) {
						COLORS[faces * 4 + c] = SIDES[axis][c][0] > 0 ? high : low;
					}
					// The farthest first.
					ORDER[faces] = (long) (Integer.MAX_VALUE - Float.floatToIntBits((float) far)) << 32 | faces;
					faces++;
				}
			}
			Arrays.sort(ORDER, 0, faces);
			for (int i = 0; i < faces; i++) {
				int face = (int) ORDER[i];
				int c = face * 8;
				int k = face * 4;
				Paint.quad(graphics, CORNERS[c], CORNERS[c + 1], CORNERS[c + 2], CORNERS[c + 3], CORNERS[c + 4], CORNERS[c + 5], CORNERS[c + 6], CORNERS[c + 7], COLORS[k],
						COLORS[k + 1], COLORS[k + 2], COLORS[k + 3]);
			}
		}

		/**
		 * Puts a box into the world: its middle and its half axes.
		 *
		 * @return how fresh it glows because it has only now come to its place; below 0 if it is not there yet
		 */
		private float world(int row, PhoenixStory.Bird bird, double[] stand, double[] box) {
			float[] rows = MODEL.rows;
			double x = rows[row];
			double y = rows[row + 1];
			double z = rows[row + 2];
			double size = 1.0;
			float fresh = 0.0F;
			if (bird.grown() < 1.5) {
				// Every box flies in and snaps into its place, as in phoenix_box.vsh, only without turning.
				double seed = rows[row + PhoenixModel.SEED];
				double late = bird.grown() - rows[row + PhoenixModel.ORDER] * 0.92;
				double p = Math.max(0.0, Math.min(1.0, late / 0.16));
				if (p <= 0.0) {
					return -1.0F;
				}
				double left = (1.0 - p) * (1.0 - p) * (1.0 - p);
				double[] d = PhoenixStory.unit(hash(seed + 1.3) - 0.499, hash(seed + 2.7) - 0.499, hash(seed + 4.1) - 0.499);
				double away = look.scatter * (0.30 + 0.70 * hash(seed + 9.0));
				x += left * ((0.05 - x) * 0.55 + d[0] * away);
				y += left * (-y * 0.55 + d[1] * away);
				z += left * (-z * 0.55 + d[2] * away);
				size = 1.0 - 0.70 * left;
				fresh = (float) Math.min(1.0, left + (p >= 1.0 ? 0.8 * Math.exp(-Math.max(0.0, late - 0.16) * 14.0) : 0.0));
			}
			for (int k = 0; k < 3; k++) {
				box[k] = bird.at()[k] + stand[k] * x + stand[3 + k] * y + stand[6 + k] * z;
				for (int a = 0; a < 3; a++) {
					int axis = row + 3 + a * 3;
					box[3 + a * 3 + k] = size * (stand[k] * rows[axis] + stand[3 + k] * rows[axis + 1] + stand[6 + k] * rows[axis + 2]);
				}
			}
			return fresh;
		}

		/** The four corners of a side on the stage; how far away its middle is, or 0 if a corner is beside the lens. */
		private double side(double[] box, int axis, int side, float[] to) {
			double far = 0.0;
			for (int c = 0; c < 4; c++) {
				int[] signs = SIDES[axis][c];
				double sx = axis == 0 ? side : signs[0];
				double sy = axis == 1 ? side : signs[1];
				double sz = axis == 2 ? side : signs[2];
				double x = box[0] + sx * box[3] + sy * box[6] + sz * box[9] - eye[0];
				double y = box[1] + sx * box[4] + sy * box[7] + sz * box[10] - eye[1];
				double z = box[2] + sx * box[5] + sy * box[8] + sz * box[11] - eye[2];
				double away = -(basis[6] * x + basis[7] * y + basis[8] * z);
				if (away < NEAR) {
					return 0.0;
				}
				double k = scale / away;
				to[c * 2] = (float) (SceneFrame.WIDTH / 2.0 + (basis[0] * x + basis[1] * y + basis[2] * z) * k);
				to[c * 2 + 1] = (float) (SceneFrame.HEIGHT / 2.0 - (basis[3] * x + basis[4] * y + basis[5] * z) * k);
				far += away / 4.0;
			}
			return far;
		}

		/** The colour of a side in the light of the film: {@code phoenix_box.fsh} without its pixels. */
		private int shade(float heat, int kind, double nx, double ny, double nz, float fresh) {
			float r;
			float g;
			float b;
			if (kind == PhoenixModel.GLINT) {
				return 0xFFFFFAE6;
			} else if (kind == PhoenixModel.EYE) {
				r = 0.25F;
				g = 0.035F;
				b = 0.018F;
				heat = 1.0F;
			} else if (kind == PhoenixModel.BEAK) {
				r = 1.0F - 0.14F * heat;
				g = 0.86F - 0.36F * heat;
				b = 0.42F - 0.32F * heat;
			} else {
				float x = FxMath.clamp01(heat) * (RAMP.length - 1);
				int i = Math.min(RAMP.length - 2, (int) x);
				r = RAMP[i][0] + (RAMP[i + 1][0] - RAMP[i][0]) * (x - i);
				g = RAMP[i][1] + (RAMP[i + 1][1] - RAMP[i][1]) * (x - i);
				b = RAMP[i][2] + (RAMP[i + 1][2] - RAMP[i][2]) * (x - i);
			}
			double key = Math.max(0.0, towards(nx, ny, nz, look.keyWay));
			double rim = Math.max(0.0, towards(nx, ny, nz, look.rimWay));
			double hot = 1.0 - FxMath.clamp01(heat);
			double ground = 0.34 + 0.12 * nz + 0.06 * Math.abs(ny);
			double below = Math.max(0.0, -nz);
			double lampR = ground * 0.95 + key * look.key[0] + below * look.low[0];
			double lampG = ground * 0.92 + key * look.key[1] + below * look.low[1];
			double lampB = ground * 0.95 + key * look.key[2] + below * look.low[2];
			double much = 0.35 * lampR + 0.40 * lampG + 0.25 * lampB;
			much += (1.0 - much) * look.glow * (0.12 + 0.36 * hot * hot);
			much = Math.max(0.02, Math.min(1.0, much));
			double mean = Math.max(0.02, (lampR + lampG + lampB) / 3.0);
			double litR = lit(r, Math.sqrt(much), lampR / mean, rim * look.rim[0], fresh, 1.0, 0.16, 1.0);
			double litG = lit(g, Math.pow(much, 1.22), lampG / mean, rim * look.rim[1], fresh, 0.94, 0.08, 0.80);
			double litB = lit(b, Math.pow(much, 2.5), lampB / mean, rim * look.rim[2], fresh, 0.74, 0.02, 0.42);
			return color((float) litR, (float) litG, (float) litB);
		}

		private double lit(double color, double tone, double lamp, double rim, float fresh, double new_, double glare, double white) {
			double lit = color * tone * (0.65 + 0.35 * lamp) + rim * (0.25 + 0.75 * color);
			lit += (new_ - lit) * fresh * 0.85;
			lit += ((lit + (white - lit) * 0.35) * 1.5 + glare - lit) * look.heat;
			return lit / (1.0 + 0.10 * lit);
		}
	}

	private static double towards(double x, double y, double z, float[] way) {
		return (x * way[0] + y * way[1] + z * way[2]) / Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]);
	}

	private static double hash(double n) {
		double x = Math.sin(n * 127.1 + 311.7) * 43758.5453;
		return x - Math.floor(x);
	}

	private static int color(float r, float g, float b) {
		return 0xFF000000 | Math.round(255.0F * FxMath.clamp01(r)) << 16 | Math.round(255.0F * FxMath.clamp01(g)) << 8 | Math.round(255.0F * FxMath.clamp01(b));
	}
}
