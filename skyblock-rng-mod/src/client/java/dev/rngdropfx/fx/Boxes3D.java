package dev.rngdropfx.fx;

import java.util.List;

import org.joml.Matrix3x2f;

import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Textured boxes in a {@link Camera3D} world, built the way Minecraft builds its models and blocks.
 * Every face the camera sees is drawn as a slanted picture of its part of the texture, so a box
 * looks solid from any side, and lit by the scene's light. On top of that: whole humanoid models
 * (head, body, arms, legs, armour) in any pose, and blocks with a block texture tiled over every
 * face.
 */
final class Boxes3D {
	private Boxes3D() {
	}

	/**
	 * A place and an orientation: an origin in the world and the world images of a model's own x, y
	 * and z axes, each one texture pixel long. Model space is Minecraft's: x to the model's left, y
	 * down, z to its back.
	 */
	static final class Basis {
		final float ox;
		final float oy;
		final float oz;
		/** World images of the model's x, y and z axes. */
		final float[] x;
		final float[] y;
		final float[] z;

		private Basis(float ox, float oy, float oz, float[] x, float[] y, float[] z) {
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.x = x;
			this.y = y;
			this.z = z;
		}

		/**
		 * A model whose feet stand at ({@code feetX}, {@code feetY}, {@code feetZ}), looking along
		 * {@code facing} (see {@link Camera3D#facing}) and leaning forwards by {@code tilt} around its
		 * feet. The origin is on its neck line, 24 pixels above the feet, as in Minecraft.
		 */
		static Basis model(float feetX, float feetY, float feetZ, float facing, float tilt) {
			float sinF = (float) Math.sin(facing);
			float cosF = (float) Math.cos(facing);
			float[] forward = {-sinF, 0.0F, -cosF};
			float[] up = {0.0F, 1.0F, 0.0F};
			float[] right = {cosF, 0.0F, -sinF};
			float cosT = (float) Math.cos(tilt);
			float sinT = (float) Math.sin(tilt);
			float[] u = {up[0] * cosT + forward[0] * sinT, up[1] * cosT + forward[1] * sinT, up[2] * cosT + forward[2] * sinT};
			float[] f = {forward[0] * cosT - up[0] * sinT, forward[1] * cosT - up[1] * sinT, forward[2] * cosT - up[2] * sinT};
			float px = 1.0F / 16.0F;
			return new Basis(feetX + u[0] * 1.5F, feetY + u[1] * 1.5F, feetZ + u[2] * 1.5F,
					new float[] {-right[0] * px, -right[1] * px, -right[2] * px},
					new float[] {-u[0] * px, -u[1] * px, -u[2] * px},
					new float[] {-f[0] * px, -f[1] * px, -f[2] * px});
		}

		/** The same basis, every pixel {@code factor} times as long; the origin stays. For a giant model, or a small block. */
		Basis scaled(float factor) {
			return new Basis(ox, oy, oz, new float[] {x[0] * factor, x[1] * factor, x[2] * factor},
					new float[] {y[0] * factor, y[1] * factor, y[2] * factor}, new float[] {z[0] * factor, z[1] * factor, z[2] * factor});
		}

		/**
		 * Like {@link #world}, but with x to the model's left as in {@link #model}: a model standing upright,
		 * facing world -z. {@link Boxes3D#box} needs this handedness: in {@link #world} it would show a box's
		 * inside and mirror its texture.
		 */
		static Basis upright(float ox, float oy, float oz) {
			float px = 1.0F / 16.0F;
			return new Basis(ox, oy, oz, new float[] {-px, 0.0F, 0.0F}, new float[] {0.0F, -px, 0.0F}, new float[] {0.0F, 0.0F, px});
		}

		/** A block-aligned basis at a world point, one texture pixel a sixteenth of a block: x along world x, y down, z along world z. */
		static Basis world(float ox, float oy, float oz) {
			float px = 1.0F / 16.0F;
			return new Basis(ox, oy, oz, new float[] {px, 0.0F, 0.0F}, new float[] {0.0F, -px, 0.0F}, new float[] {0.0F, 0.0F, px});
		}

		/**
		 * A model part: the pivot ({@code px}, {@code py}, {@code pz}) in this basis' pixels, turned
		 * like a Minecraft model part, first around z, then y, then x.
		 */
		Basis part(float px, float py, float pz, float xRot, float yRot, float zRot) {
			float cx = (float) Math.cos(xRot);
			float sx = (float) Math.sin(xRot);
			float cy = (float) Math.cos(yRot);
			float sy = (float) Math.sin(yRot);
			float cz = (float) Math.cos(zRot);
			float sz = (float) Math.sin(zRot);
			// R = Rz · Ry · Rx, as rows.
			float r00 = cz * cy;
			float r01 = cz * sy * sx - sz * cx;
			float r02 = cz * sy * cx + sz * sx;
			float r10 = sz * cy;
			float r11 = sz * sy * sx + cz * cx;
			float r12 = sz * sy * cx - cz * sx;
			float r20 = -sy;
			float r21 = cy * sx;
			float r22 = cy * cx;
			float[] nx = combine(r00, r10, r20);
			float[] ny = combine(r01, r11, r21);
			float[] nz = combine(r02, r12, r22);
			return new Basis(ox + x[0] * px + y[0] * py + z[0] * pz, oy + x[1] * px + y[1] * py + z[1] * pz, oz + x[2] * px + y[2] * py + z[2] * pz,
					nx, ny, nz);
		}

		/** The same orientation, turned around a world axis (a unit vector) by {@code angle}; the origin stays. */
		Basis turned(float ax, float ay, float az, float angle) {
			return new Basis(ox, oy, oz, rotate(x, ax, ay, az, angle), rotate(y, ax, ay, az, angle), rotate(z, ax, ay, az, angle));
		}

		/** The same orientation with the point ({@code px}, {@code py}, {@code pz}) of this basis moved to a world point. */
		Basis placed(float px, float py, float pz, float worldX, float worldY, float worldZ) {
			float[] p = new float[3];
			point(px, py, pz, p);
			return new Basis(ox + worldX - p[0], oy + worldY - p[1], oz + worldZ - p[2], x, y, z);
		}

		/** World point of a point in this basis' pixels. */
		void point(float px, float py, float pz, float[] out) {
			out[0] = ox + x[0] * px + y[0] * py + z[0] * pz;
			out[1] = oy + x[1] * px + y[1] * py + z[1] * pz;
			out[2] = oz + x[2] * px + y[2] * py + z[2] * pz;
		}

		private float[] combine(float a, float b, float c) {
			return new float[] {x[0] * a + y[0] * b + z[0] * c, x[1] * a + y[1] * b + z[1] * c, x[2] * a + y[2] * b + z[2] * c};
		}

		private static float[] rotate(float[] v, float ax, float ay, float az, float angle) {
			// Rodrigues: v cos + (a × v) sin + a (a · v)(1 - cos).
			float c = (float) Math.cos(angle);
			float s = (float) Math.sin(angle);
			float dot = ax * v[0] + ay * v[1] + az * v[2];
			float cx = ay * v[2] - az * v[1];
			float cy = az * v[0] - ax * v[2];
			float cz = ax * v[1] - ay * v[0];
			return new float[] {v[0] * c + cx * s + ax * dot * (1.0F - c), v[1] * c + cy * s + ay * dot * (1.0F - c),
					v[2] * c + cz * s + az * dot * (1.0F - c)};
		}
	}

	/** A texture with its size in texels. */
	record Skin(Identifier texture, int width, int height) {
	}

	/** Something drawn on a face after its texture, in the face's own texel coordinates (e.g. glowing eyes). */
	interface Decal {
		void draw(GuiGraphicsExtractor graphics);
	}

	/**
	 * A model box: from ({@code x0}, {@code y0}, {@code z0}) in the basis' pixels, {@code w} × {@code h}
	 * × {@code d} pixels, grown by {@code inflate} on every side, with Minecraft's texture layout at
	 * ({@code u}, {@code v}).
	 *
	 * @param tint  colour the texture is multiplied with (0xFFFFFF keeps it), before the light
	 * @param decal drawn on the front face after its texture, or null
	 */
	static void box(GuiGraphicsExtractor graphics, Camera3D camera, Basis basis, float x0, float y0, float z0, int w, int h, int d, float inflate,
			Skin skin, int u, int v, boolean mirror, int tint, float alpha, Decal decal) {
		if (alpha <= 0.01F) {
			return;
		}
		float a0 = x0 - inflate;
		float a1 = x0 + w + inflate;
		if (mirror) {
			float swap = a0;
			a0 = a1;
			a1 = swap;
		}
		float b0 = y0 - inflate;
		float b1 = y0 + h + inflate;
		float c0 = z0 - inflate;
		float c1 = z0 + d + inflate;
		// Front, back, the model's right and left, top, bottom.
		face(graphics, camera, basis, a0, b0, c0, a1, b0, c0, a0, b1, c0, skin, u + d, v + d, w, h, mirror, tint, alpha, decal);
		face(graphics, camera, basis, a1, b0, c1, a0, b0, c1, a1, b1, c1, skin, u + 2 * d + w, v + d, w, h, mirror, tint, alpha, null);
		face(graphics, camera, basis, a0, b0, c1, a0, b0, c0, a0, b1, c1, skin, u, v + d, d, h, mirror, tint, alpha, null);
		face(graphics, camera, basis, a1, b0, c0, a1, b0, c1, a1, b1, c0, skin, u + d + w, v + d, d, h, mirror, tint, alpha, null);
		face(graphics, camera, basis, a0, b0, c1, a1, b0, c1, a0, b0, c0, skin, u + d, v, w, d, mirror, tint, alpha, null);
		face(graphics, camera, basis, a0, b1, c0, a1, b1, c0, a0, b1, c1, skin, u + d + w, v, w, d, mirror, tint, alpha, null);
	}

	/**
	 * One face: the texture region ({@code u}, {@code v}, {@code w} × {@code h}) laid so its top left
	 * corner lands on point A, its top right on B and its bottom left on C (points in basis pixels).
	 * Seen from outside, B is right of A and C below it; a face that turns away is skipped.
	 */
	private static void face(GuiGraphicsExtractor graphics, Camera3D camera, Basis basis, float ax, float ay, float az, float bx, float by, float bz,
			float cx, float cy, float cz, Skin skin, int u, int v, int w, int h, boolean mirror, int tint, float alpha, Decal decal) {
		float[] a = new float[3];
		float[] b = new float[3];
		float[] c = new float[3];
		basis.point(ax, ay, az, a);
		basis.point(bx, by, bz, b);
		basis.point(cx, cy, cz, c);
		quad(graphics, camera, a, b, c, skin, u, v, w, h, mirror, tint, alpha, decal);
	}

	/**
	 * A textured parallelogram through three world points: A gets the region's top left corner, B its
	 * top right, C its bottom left. Drawn only if it faces the camera (or always, if {@code twoSided}).
	 */
	static void quad(GuiGraphicsExtractor graphics, Camera3D camera, float[] worldA, float[] worldB, float[] worldC, Skin skin, int u, int v, int w,
			int h, boolean mirror, int tint, float alpha, Decal decal) {
		if (w <= 0 || h <= 0) {
			return;
		}
		// Outward normal in the world: (C - A) × (B - A), flipped for a mirrored box.
		float ex = worldB[0] - worldA[0];
		float ey = worldB[1] - worldA[1];
		float ez = worldB[2] - worldA[2];
		float fx = worldC[0] - worldA[0];
		float fy = worldC[1] - worldA[1];
		float fz = worldC[2] - worldA[2];
		float nx = fy * ez - fz * ey;
		float ny = fz * ex - fx * ez;
		float nz = fx * ey - fy * ex;
		if (mirror) {
			nx = -nx;
			ny = -ny;
			nz = -nz;
		}
		float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (length < 1.0E-6F) {
			return;
		}
		float[] pa = new float[3];
		float[] pb = new float[3];
		float[] pc = new float[3];
		camera.project(worldA[0], worldA[1], worldA[2], pa);
		camera.project(worldB[0], worldB[1], worldB[2], pb);
		camera.project(worldC[0], worldC[1], worldC[2], pc);
		float cross = (pb[0] - pa[0]) * (pc[1] - pa[1]) - (pb[1] - pa[1]) * (pc[0] - pa[0]);
		if (mirror ? cross > -0.02F : cross < 0.02F) {
			return;
		}
		if (camera.lamps != null) {
			nx /= length;
			ny /= length;
			nz /= length;
			lit(graphics, camera, pa, pb, pc, worldA, worldB, worldC, nx, ny, nz, skin, u, v, w, h, tint, alpha, decal);
			return;
		}
		float light = Camera3D.light(nx / length, ny / length, nz / length);
		texture(graphics, pa[0], pa[1], pb[0], pb[1], pc[0], pc[1], skin, u, v, w, h, Camera3D.shaded(camera.inDaylight(tint), light, alpha), decal);
	}

	/** A face in the light of the scene's lamps: brighter towards them. */
	private static void lit(GuiGraphicsExtractor graphics, Camera3D camera, float[] pa, float[] pb, float[] pc, float[] a, float[] b, float[] c,
			float nx, float ny, float nz, Skin skin, int u, int v, int w, int h, int tint, float alpha, Decal decal) {
		int topLeft = camera.lit(tint, a[0], a[1], a[2], nx, ny, nz, alpha);
		int topRight = camera.lit(tint, b[0], b[1], b[2], nx, ny, nz, alpha);
		int bottomLeft = camera.lit(tint, c[0], c[1], c[2], nx, ny, nz, alpha);
		int bottomRight = camera.lit(tint, b[0] + c[0] - a[0], b[1] + c[1] - a[1], b[2] + c[2] - a[2], nx, ny, nz, alpha);
		graphics.pose().pushMatrix();
		graphics.pose().mul(new Matrix3x2f((pb[0] - pa[0]) / w, (pb[1] - pa[1]) / w, (pc[0] - pa[0]) / h, (pc[1] - pa[1]) / h, pa[0], pa[1]));
		Paint.texture(graphics, skin.texture(), skin.width(), skin.height(), u, v, w, h, 0.0F, 0.0F, topLeft, topRight, bottomRight, bottomLeft);
		if (decal != null) {
			decal.draw(graphics);
		}
		graphics.pose().popMatrix();
	}

	/** Draws a texture region onto a parallelogram on the stage: (0, 0) at A, (w, 0) at B, (0, h) at C. */
	static void texture(GuiGraphicsExtractor graphics, float ax, float ay, float bx, float by, float cx, float cy, Skin skin, int u, int v, int w,
			int h, int argb, Decal decal) {
		if ((argb >>> 24) == 0) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().mul(new Matrix3x2f((bx - ax) / w, (by - ay) / w, (cx - ax) / h, (cy - ay) / h, ax, ay));
		Sprites.part(graphics, skin.texture(), skin.width(), skin.height(), u, v, w, h, 0.0F, 0.0F, argb);
		if (decal != null) {
			decal.draw(graphics);
		}
		graphics.pose().popMatrix();
	}

	// ----- Blocks -----

	/**
	 * A cube of {@code size} pixels of the basis around its origin, the whole 16 × 16 texture on each
	 * face: a flying chunk of a block, turned however the basis is turned.
	 */
	static void cube(GuiGraphicsExtractor graphics, Camera3D camera, Basis basis, float size, Skin skin, int tint, float alpha) {
		if (alpha <= 0.01F) {
			return;
		}
		float h = size / 2.0F;
		float[] a = new float[3];
		float[] b = new float[3];
		float[] c = new float[3];
		// Corners A, B, C of each face as seen from outside (B right of A, C below A), in basis pixels.
		float[][][] faces = {
				{{-h, -h, -h}, {h, -h, -h}, {-h, h, -h}},
				{{h, -h, h}, {-h, -h, h}, {h, h, h}},
				{{-h, -h, h}, {-h, -h, -h}, {-h, h, h}},
				{{h, -h, -h}, {h, -h, h}, {h, h, -h}},
				{{-h, -h, h}, {h, -h, h}, {-h, -h, -h}},
				{{-h, h, -h}, {h, h, -h}, {-h, h, h}}};
		for (float[][] face : faces) {
			basis.point(face[0][0], face[0][1], face[0][2], a);
			basis.point(face[1][0], face[1][1], face[1][2], b);
			basis.point(face[2][0], face[2][1], face[2][2], c);
			// Which way the corners turn depends on the basis' handedness: mirror the face if its normal points inwards.
			float ex = b[0] - a[0];
			float ey = b[1] - a[1];
			float ez = b[2] - a[2];
			float fx = c[0] - a[0];
			float fy = c[1] - a[1];
			float fz = c[2] - a[2];
			float outX = (b[0] + c[0]) / 2.0F - basis.ox;
			float outY = (b[1] + c[1]) / 2.0F - basis.oy;
			float outZ = (b[2] + c[2]) / 2.0F - basis.oz;
			float dot = (fy * ez - fz * ey) * outX + (fz * ex - fx * ez) * outY + (fx * ey - fy * ex) * outZ;
			quad(graphics, camera, a, b, c, skin, 0, 0, skin.width(), skin.height(), dot < 0.0F, tint, alpha, null);
		}
	}

	/**
	 * A block-shaped box from ({@code x0}, {@code y0}, {@code z0}) to ({@code x1}, {@code y1}, {@code z1})
	 * in the world, with a 16 × 16 block texture on its sides and one on its top, one texture for every
	 * block of the face (cut at the edges).
	 */
	static void block(GuiGraphicsExtractor graphics, Camera3D camera, float x0, float y0, float z0, float x1, float y1, float z1, Skin side, Skin top,
			int tint, float alpha) {
		if (alpha <= 0.01F) {
			return;
		}
		if (camera.facesCamera(0.0F, 1.0F, 0.0F)) {
			tiled(graphics, camera, x0, y1, z0, x1 - x0, 0.0F, 0.0F, 0.0F, 0.0F, z1 - z0, top, tint, alpha, 0.0F, 1.0F, 0.0F);
		} else {
			tiled(graphics, camera, x0, y0, z1, x1 - x0, 0.0F, 0.0F, 0.0F, 0.0F, z0 - z1, top, tint, alpha, 0.0F, -1.0F, 0.0F);
		}
		if (camera.facesCamera(0.0F, 0.0F, 1.0F)) {
			tiled(graphics, camera, x0, y1, z1, x1 - x0, 0.0F, 0.0F, 0.0F, y0 - y1, 0.0F, side, tint, alpha, 0.0F, 0.0F, 1.0F);
		}
		if (camera.facesCamera(0.0F, 0.0F, -1.0F)) {
			tiled(graphics, camera, x1, y1, z0, x0 - x1, 0.0F, 0.0F, 0.0F, y0 - y1, 0.0F, side, tint, alpha, 0.0F, 0.0F, -1.0F);
		}
		if (camera.facesCamera(1.0F, 0.0F, 0.0F)) {
			tiled(graphics, camera, x1, y1, z1, 0.0F, 0.0F, z0 - z1, 0.0F, y0 - y1, 0.0F, side, tint, alpha, 1.0F, 0.0F, 0.0F);
		}
		if (camera.facesCamera(-1.0F, 0.0F, 0.0F)) {
			tiled(graphics, camera, x0, y1, z0, 0.0F, 0.0F, z1 - z0, 0.0F, y0 - y1, 0.0F, side, tint, alpha, -1.0F, 0.0F, 0.0F);
		}
	}

	/**
	 * A flat face from the world point (ox, oy, oz) along the edges (ux, uy, uz) to the right and
	 * (vx, vy, vz) downwards, covered by the texture once per block, lit by its normal.
	 */
	static void tiled(GuiGraphicsExtractor graphics, Camera3D camera, float ox, float oy, float oz, float ux, float uy, float uz, float vx, float vy,
			float vz, Skin skin, int tint, float alpha, float nx, float ny, float nz) {
		float lengthU = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
		float lengthV = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (lengthU < 1.0E-4F || lengthV < 1.0E-4F) {
			return;
		}
		int argb = Camera3D.shaded(camera.inDaylight(tint), Camera3D.light(nx, ny, nz), alpha);
		int tilesU = (int) Math.ceil(lengthU - 1.0E-3F);
		int tilesV = (int) Math.ceil(lengthV - 1.0E-3F);
		float[] a = new float[3];
		float[] b = new float[3];
		float[] c = new float[3];
		for (int i = 0; i < tilesU; i++) {
			float s0 = i / lengthU;
			float s1 = Math.min(i + 1.0F, lengthU) / lengthU;
			for (int j = 0; j < tilesV; j++) {
				float t0 = j / lengthV;
				float t1 = Math.min(j + 1.0F, lengthV) / lengthV;
				camera.project(ox + ux * s0 + vx * t0, oy + uy * s0 + vy * t0, oz + uz * s0 + vz * t0, a);
				camera.project(ox + ux * s1 + vx * t0, oy + uy * s1 + vy * t0, oz + uz * s1 + vz * t0, b);
				camera.project(ox + ux * s0 + vx * t1, oy + uy * s0 + vy * t1, oz + uz * s0 + vz * t1, c);
				// The fourth corner is B + C - A; skip tiles wholly off the stage.
				float dx = b[0] + c[0] - a[0];
				float dy = b[1] + c[1] - a[1];
				float minX = Math.min(Math.min(a[0], b[0]), Math.min(c[0], dx));
				float maxX = Math.max(Math.max(a[0], b[0]), Math.max(c[0], dx));
				float minY = Math.min(Math.min(a[1], b[1]), Math.min(c[1], dy));
				float maxY = Math.max(Math.max(a[1], b[1]), Math.max(c[1], dy));
				if (maxX < -4.0F || minX > SceneFrame.WIDTH + 4.0F || maxY < -4.0F || minY > SceneFrame.HEIGHT + 4.0F) {
					continue;
				}
				int w = Math.max(1, Math.round(16.0F * (s1 - s0) * lengthU));
				int h = Math.max(1, Math.round(16.0F * (t1 - t0) * lengthV));
				texture(graphics, a[0], a[1], b[0], b[1], c[0], c[1], skin, 0, 0, w, h, argb, null);
			}
		}
	}

	// ----- Humanoids -----

	/** The turn of each part of a humanoid, Minecraft's x, y and z rotations in radians. */
	static final class Limbs {
		final float[] head = new float[3];
		final float[] body = new float[3];
		final float[] rightArm = new float[3];
		final float[] leftArm = new float[3];
		final float[] rightLeg = new float[3];
		final float[] leftLeg = new float[3];
	}

	/** Diamond armour (chestplate, leggings, boots) and what else a humanoid wears. */
	record Armor(Skin outer, Skin inner) {
	}

	/**
	 * Adds the parts of a humanoid (Minecraft's player and zombie layout) to {@code pieces}, each to
	 * be drawn in depth order with the rest of the scene.
	 *
	 * @param withHead false once the head is off
	 * @param eyes     drawn on the face, or null
	 */
	static void humanoid(List<Piece> pieces, GuiGraphicsExtractor graphics, Camera3D camera, Basis root, Limbs limbs, Skin skin, Armor armor,
			boolean withHead, int tint, float alpha, Decal eyes) {
		if (withHead) {
			Basis head = root.part(0.0F, 0.0F, 0.0F, limbs.head[0], limbs.head[1], limbs.head[2]);
			pieces.add(piece(camera, head, 0.0F, -4.0F, 0.0F, () -> box(graphics, camera, head, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F, skin, 0, 0, false,
					tint, alpha, eyes)));
		}
		Basis body = root.part(0.0F, 0.0F, 0.0F, limbs.body[0], limbs.body[1], limbs.body[2]);
		pieces.add(piece(camera, body, 0.0F, 6.0F, 0.0F, () -> {
			box(graphics, camera, body, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F, skin, 16, 16, false, tint, alpha, null);
			if (armor != null) {
				box(graphics, camera, body, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.5F, armor.inner(), 16, 16, false, tint, alpha, null);
				box(graphics, camera, body, -4.0F, 0.0F, -2.0F, 8, 12, 4, 1.0F, armor.outer(), 16, 16, false, tint, alpha, null);
			}
		}));
		limb(pieces, graphics, camera, root.part(-5.0F, 2.0F, 0.0F, limbs.rightArm[0], limbs.rightArm[1], limbs.rightArm[2]), -3.0F, 40, false, skin,
				armor == null ? null : armor.outer(), tint, alpha);
		limb(pieces, graphics, camera, root.part(5.0F, 2.0F, 0.0F, limbs.leftArm[0], limbs.leftArm[1], limbs.leftArm[2]), -1.0F, 40, true, skin,
				armor == null ? null : armor.outer(), tint, alpha);
		Basis rightLeg = root.part(-1.9F, 12.0F, 0.0F, limbs.rightLeg[0], limbs.rightLeg[1], limbs.rightLeg[2]);
		Basis leftLeg = root.part(1.9F, 12.0F, 0.0F, limbs.leftLeg[0], limbs.leftLeg[1], limbs.leftLeg[2]);
		for (int side = 0; side < 2; side++) {
			Basis leg = side == 0 ? rightLeg : leftLeg;
			boolean mirror = side == 1;
			pieces.add(piece(camera, leg, 0.0F, 6.0F, 0.0F, () -> {
				box(graphics, camera, leg, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F, skin, 0, 16, mirror, tint, alpha, null);
				if (armor != null) {
					box(graphics, camera, leg, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.5F, armor.inner(), 0, 16, mirror, tint, alpha, null);
					box(graphics, camera, leg, -2.0F, 0.0F, -2.0F, 4, 12, 4, 1.0F, armor.outer(), 0, 16, mirror, tint, alpha, null);
				}
			}));
		}
	}

	private static void limb(List<Piece> pieces, GuiGraphicsExtractor graphics, Camera3D camera, Basis arm, float x0, int u, boolean mirror, Skin skin,
			Skin armor, int tint, float alpha) {
		pieces.add(piece(camera, arm, x0 + 2.0F, 4.0F, 0.0F, () -> {
			box(graphics, camera, arm, x0, -2.0F, -2.0F, 4, 12, 4, 0.0F, skin, u, 16, mirror, tint, alpha, null);
			if (armor != null) {
				box(graphics, camera, arm, x0, -2.0F, -2.0F, 4, 12, 4, 1.0F, armor, u, 16, mirror, tint, alpha, null);
			}
		}));
	}

	private static Piece piece(Camera3D camera, Basis basis, float cx, float cy, float cz, Runnable draw) {
		float[] p = new float[3];
		basis.point(cx, cy, cz, p);
		return new Piece(camera.depth(p[0], p[1], p[2]), draw);
	}

	/** Something drawn in depth order with the rest of a scene: the far things first. */
	record Piece(float depth, Runnable draw) {
	}
}
