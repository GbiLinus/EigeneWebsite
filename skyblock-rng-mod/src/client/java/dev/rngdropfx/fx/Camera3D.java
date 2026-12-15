package dev.rngdropfx.fx;

import org.joml.Quaternionf;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A film camera for a 3D scene drawn on a stage: it looks at a target point in the world (in blocks)
 * from a direction (yaw around the upright axis, pitch down onto the scene, roll for a tilted frame)
 * and with a zoom. It projects world points onto the stage with a gentle perspective, fills the
 * faces of blocks and shapes, and gives the rotation that turns a 3D model to match its view.
 *
 * <p>World: x and z on the ground, y up. Yaw 0 looks along -z, so x runs to the right; a growing yaw
 * moves the camera around the scene. View: x right, y up, z towards the camera.
 */
final class Camera3D {
	/** Default distance of the eye from the target, in blocks: sets how strongly near things grow. */
	static final float DISTANCE = 14.0F;
	/** Half-pixel rows, like {@link Sprites}, so slanted edges stay smooth. */
	private static final float SUB = 2.0F;
	/** Light from the upper left front, for the faces of blocks. */
	private static final float LIGHT_X = -0.42F;
	private static final float LIGHT_Y = 0.78F;
	private static final float LIGHT_Z = 0.46F;

	final float targetX;
	final float targetY;
	final float targetZ;
	final float yaw;
	final float pitch;
	final float roll;
	/** Stage units per block at the target's depth. */
	final float zoom;
	/** Where the target lands on the stage. */
	final float centerX;
	final float centerY;
	/**
	 * Distance of the eye from the target, in blocks: the lens. Short is a wide angle (near things
	 * grow fast, strong perspective), long is a telephoto lens (flat, compressed depth).
	 */
	final float distance;
	private final float cosYaw;
	private final float sinYaw;
	private final float cosPitch;
	private final float sinPitch;
	private final float cosRoll;
	private final float sinRoll;

	Camera3D(float targetX, float targetY, float targetZ, float yaw, float pitch, float roll, float zoom, float centerX, float centerY) {
		this(targetX, targetY, targetZ, yaw, pitch, roll, zoom, centerX, centerY, DISTANCE);
	}

	Camera3D(float targetX, float targetY, float targetZ, float yaw, float pitch, float roll, float zoom, float centerX, float centerY,
			float distance) {
		this.distance = distance;
		this.targetX = targetX;
		this.targetY = targetY;
		this.targetZ = targetZ;
		this.yaw = yaw;
		this.pitch = pitch;
		this.roll = roll;
		this.zoom = zoom;
		this.centerX = centerX;
		this.centerY = centerY;
		this.cosYaw = (float) Math.cos(yaw);
		this.sinYaw = (float) Math.sin(yaw);
		this.cosPitch = (float) Math.cos(pitch);
		this.sinPitch = (float) Math.sin(pitch);
		this.cosRoll = (float) Math.cos(roll);
		this.sinRoll = (float) Math.sin(roll);
	}

	/** The same camera, moved on the stage (for a shake). */
	Camera3D shaken(float dx, float dy) {
		return new Camera3D(targetX, targetY, targetZ, yaw, pitch, roll, zoom, centerX + dx, centerY + dy, distance);
	}

	/** View coordinates of a world point into {@code out}: x right, y up, z towards the camera. */
	void view(float x, float y, float z, float[] out) {
		float dx = x - targetX;
		float dy = y - targetY;
		float dz = z - targetZ;
		float x1 = dx * cosYaw - dz * sinYaw;
		float z1 = dx * sinYaw + dz * cosYaw;
		float y2 = dy * cosPitch - z1 * sinPitch;
		float z2 = dy * sinPitch + z1 * cosPitch;
		out[0] = x1 * cosRoll - y2 * sinRoll;
		out[1] = x1 * sinRoll + y2 * cosRoll;
		out[2] = z2;
	}

	/**
	 * Where a world point lands on the stage: {@code out} gets x, y and its scale (1 at the target's
	 * depth, larger nearer).
	 */
	void project(float x, float y, float z, float[] out) {
		view(x, y, z, out);
		float depth = out[2];
		float scale = distance / (distance - Math.min(depth, distance - 1.5F));
		float vx = out[0];
		float vy = out[1];
		out[0] = centerX + vx * zoom * scale;
		out[1] = centerY - vy * zoom * scale;
		out[2] = scale;
	}

	/** Depth of a world point: larger is nearer the camera. For drawing far things first. */
	float depth(float x, float y, float z) {
		float dx = x - targetX;
		float dy = y - targetY;
		float dz = z - targetZ;
		float z1 = dx * sinYaw + dz * cosYaw;
		return dy * sinPitch + z1 * cosPitch;
	}

	/** True if a face with this outward normal turns towards the camera. */
	boolean facesCamera(float nx, float ny, float nz) {
		float z1 = nx * sinYaw + nz * cosYaw;
		return ny * sinPitch + z1 * cosPitch > 0.0F;
	}

	/**
	 * True if a face through the world point ({@code x}, {@code y}, {@code z}) with this outward normal
	 * turns towards the camera, seen in perspective from where the camera stands.
	 */
	boolean sees(float x, float y, float z, float nx, float ny, float nz) {
		float cx = targetX + distance * sinYaw * cosPitch;
		float cy = targetY + distance * sinPitch;
		float cz = targetZ + distance * cosYaw * cosPitch;
		return (cx - x) * nx + (cy - y) * ny + (cz - z) * nz > 0.0F;
	}

	/**
	 * The rotation for {@link Models3D#draw} that shows a model standing in this world as the camera
	 * sees it.
	 *
	 * @param facing the model's direction in the world, see {@link #facing}
	 * @param tilt   leans the model forwards (positive) or back, around its own left-right axis
	 */
	Quaternionf modelRotation(float facing, float tilt) {
		return new Quaternionf().rotateX((float) Math.PI).rotateZ(roll).rotateX(pitch).rotateY(facing - yaw).rotateX(-tilt);
	}

	/** The facing of a model at ({@code fromX}, {@code fromZ}) that looks towards ({@code toX}, {@code toZ}). */
	static float facing(float fromX, float fromZ, float toX, float toZ) {
		return (float) Math.atan2(-(toX - fromX), -(toZ - fromZ));
	}

	// ----- Drawing -----

	/** A straight line between two world points. */
	void line(GuiGraphicsExtractor graphics, float x1, float y1, float z1, float x2, float y2, float z2, float width, int argb) {
		float[] a = new float[3];
		float[] b = new float[3];
		project(x1, y1, z1, a);
		project(x2, y2, z2, b);
		Sprites.bar(graphics, a[0], a[1], b[0], b[1], width * (a[2] + b[2]) / 2.0F, argb);
	}

	/** A flat circle on the ground (or at any height), e.g. a shadow. */
	void disc(GuiGraphicsExtractor graphics, float x, float y, float z, float radius, int segments, int argb) {
		float[] xs = new float[segments];
		float[] ys = new float[segments];
		float[] p = new float[3];
		for (int i = 0; i < segments; i++) {
			double angle = Math.PI * 2.0 * i / segments;
			project(x + (float) Math.cos(angle) * radius, y, z + (float) Math.sin(angle) * radius, p);
			xs[i] = p[0];
			ys[i] = p[1];
		}
		fillPolygon(graphics, xs, ys, segments, argb);
	}

	/** A face given by its world corners, in order around it. */
	void face(GuiGraphicsExtractor graphics, float[][] corners, int argb) {
		float[] xs = new float[corners.length];
		float[] ys = new float[corners.length];
		float[] p = new float[3];
		for (int i = 0; i < corners.length; i++) {
			project(corners[i][0], corners[i][1], corners[i][2], p);
			xs[i] = p[0];
			ys[i] = p[1];
		}
		fillPolygon(graphics, xs, ys, corners.length, argb);
	}

	/** Brightness of a face with this outward normal under the scene's light: 0.42 in shadow up to 1. */
	static float light(float nx, float ny, float nz) {
		return 0.42F + 0.58F * Math.max(0.0F, nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z);
	}

	/** A block-shaped box: the faces the camera sees, lit from the upper left. */
	void box(GuiGraphicsExtractor graphics, float x0, float y0, float z0, float x1, float y1, float z1, int top, int side, float alpha) {
		if (facesCamera(0.0F, 1.0F, 0.0F)) {
			face(graphics, new float[][] {{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}, shaded(top, light(0.0F, 1.0F, 0.0F), alpha));
		}
		if (facesCamera(1.0F, 0.0F, 0.0F)) {
			face(graphics, new float[][] {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}}, shaded(side, light(1.0F, 0.0F, 0.0F), alpha));
		}
		if (facesCamera(-1.0F, 0.0F, 0.0F)) {
			face(graphics, new float[][] {{x0, y0, z0}, {x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}}, shaded(side, light(-1.0F, 0.0F, 0.0F), alpha));
		}
		if (facesCamera(0.0F, 0.0F, 1.0F)) {
			face(graphics, new float[][] {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, shaded(side, light(0.0F, 0.0F, 1.0F), alpha));
		}
		if (facesCamera(0.0F, 0.0F, -1.0F)) {
			face(graphics, new float[][] {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}}, shaded(side, light(0.0F, 0.0F, -1.0F), alpha));
		}
	}

	static int shaded(int rgb, float light, float alpha) {
		int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * light));
		int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * light));
		int b = Math.min(255, Math.round((rgb & 0xFF) * light));
		return FxMath.argb(alpha, (r << 16) | (g << 8) | b);
	}

	/**
	 * Fills a convex polygon given in stage units as one even layer. Drawn by the graphics card as one
	 * shape; row by row only if that is not possible (rows far off the stage are skipped then).
	 */
	static void fillPolygon(GuiGraphicsExtractor graphics, float[] xs, float[] ys, int n, int argb) {
		if ((argb >>> 24) == 0 || n < 3 || Polygons.polygon(graphics, xs, ys, n, argb)) {
			return;
		}
		float minY = Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		for (int i = 0; i < n; i++) {
			minY = Math.min(minY, ys[i]);
			maxY = Math.max(maxY, ys[i]);
		}
		int top = Math.max(Math.round(minY * SUB), Math.round(-30.0F * SUB));
		int bottom = Math.min(Math.round(maxY * SUB), Math.round((SceneFrame.HEIGHT + 30.0F) * SUB));
		if (bottom <= top) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().scale(1.0F / SUB, 1.0F / SUB);
		for (int row = top; row < bottom; row++) {
			float y = (row + 0.5F) / SUB;
			float left = Float.MAX_VALUE;
			float right = -Float.MAX_VALUE;
			for (int i = 0; i < n; i++) {
				int j = i + 1 == n ? 0 : i + 1;
				float y1 = ys[i];
				float y2 = ys[j];
				if ((y1 <= y && y < y2) || (y2 <= y && y < y1)) {
					float x = xs[i] + (y - y1) / (y2 - y1) * (xs[j] - xs[i]);
					left = Math.min(left, x);
					right = Math.max(right, x);
				}
			}
			if (right > left) {
				int l = Math.max(Math.round(left * SUB), Math.round(-30.0F * SUB));
				int r = Math.min(Math.round(right * SUB), Math.round((SceneFrame.WIDTH + 30.0F) * SUB));
				if (r > l) {
					graphics.fill(l, row, r, row + 1, argb);
				}
			}
		}
		graphics.pose().popMatrix();
	}
}
