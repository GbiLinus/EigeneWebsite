package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.fx.Boxes3D.Skin;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * The set of the Voidgloom film: an island of the End, built from the game's own block textures,
 * in the spirit of the Void Sepulture where the Seraph is fought. An arena of end stone bricks
 * inside a ring of obsidian and crying obsidian on an end stone island; obsidian pillars with End
 * crystals, two of them caged, whose beams feed an orb of void over the Seraph; broken walls of end
 * stone bricks with end rods; purple chorus trees on the rim. Around it the void: floating islands,
 * a colourful nebula with a band of stars, and the Ender Dragon circling far away.
 *
 * <p>World: blocks, the island's centre at the origin, y up (see {@link Camera3D}).
 */
final class VoidSepulture {
	static final float ISLAND = 11.0F;

	private static final Skin END_STONE = block("end_stone");
	private static final Skin BRICKS = block("end_stone_bricks");
	private static final Skin OBSIDIAN = block("obsidian");
	private static final Skin CRYING = block("crying_obsidian");
	private static final Skin BEDROCK = block("bedrock");
	private static final Skin IRON_BARS = block("iron_bars");
	private static final Skin GLASS = block("magenta_stained_glass");
	private static final Skin CHORUS = block("chorus_plant");
	private static final Skin CHORUS_FLOWER = block("chorus_flower");

	private static final int VOID = 0xAA00AA;
	private static final int VOID_LIGHT = 0xE070FF;
	private static final int PINK = 0xFF4FD8;
	private static final int TEAL = 0x2BD4C4;
	private static final int HAZE = 0x2A0F4A;

	/** Obsidian pillars: angle (degrees), height, caged. */
	private static final float[][] PILLARS = {{20.0F, 6.5F, 0.0F}, {80.0F, 9.0F, 1.0F}, {140.0F, 5.5F, 0.0F}, {200.0F, 8.0F, 0.0F},
			{260.0F, 7.0F, 1.0F}, {320.0F, 9.5F, 0.0F}};
	private static final float PILLAR_RADIUS = 9.4F;
	private static final float PILLAR_HALF = 0.75F;
	/** Floating islands far out in the void: angle (degrees), distance, height, size. */
	private static final float[][] FLOATING = {{35.0F, 30.0F, 3.0F, 4.0F}, {95.0F, 42.0F, 9.0F, 6.5F}, {160.0F, 26.0F, -2.0F, 3.0F},
			{215.0F, 38.0F, 6.0F, 5.0F}, {280.0F, 28.0F, 1.0F, 3.5F}, {330.0F, 46.0F, 12.0F, 7.0F}, {250.0F, 55.0F, -6.0F, 8.0F}};
	/** Nebula clouds in the sky: azimuth (radians), elevation, radius, colour, alpha. */
	private static final float[][] NEBULA = {{0.4F, 0.32F, 120.0F, 0xB43CFF, 0.11F}, {1.2F, 0.12F, 95.0F, PINK, 0.09F},
			{2.1F, 0.48F, 135.0F, TEAL, 0.07F}, {3.0F, 0.22F, 110.0F, 0x5A3CFF, 0.1F}, {3.9F, 0.42F, 125.0F, PINK, 0.07F},
			{4.8F, 0.16F, 100.0F, TEAL, 0.08F}, {5.6F, 0.55F, 150.0F, 0xB43CFF, 0.08F}};

	/** One block of a ruin or a chorus tree. */
	private record Block(float x0, float y0, float z0, float x1, float y1, float z1, Skin side, Skin top, int tint) {
	}

	/** The end rods on the ruins: where they stand. */
	private record Rod(float x, float y, float z) {
	}

	/**
	 * The void's beams: from every crystal to a point over the Seraph.
	 *
	 * @param strength 0 for no beams, 1 for full ones; they flicker in between
	 */
	record Beams(float x, float y, float z, float strength) {
		static final Beams NONE = new Beams(0.0F, 0.0F, 0.0F, 0.0F);
	}

	private static final List<Block> PROPS = new ArrayList<>();
	private static final List<Rod> RODS = new ArrayList<>();

	static {
		// Broken walls of end stone bricks between the pillars, a crying obsidian block in each.
		int[][] walls = {{50, 3}, {110, 4}, {170, 3}, {230, 4}, {290, 3}, {350, 4}};
		for (int w = 0; w < walls.length; w++) {
			double angle = Math.toRadians(walls[w][0]);
			int cx = (int) Math.floor(Math.cos(angle) * 7.4);
			int cz = (int) Math.floor(Math.sin(angle) * 7.4);
			boolean alongX = Math.abs(Math.sin(angle)) > Math.abs(Math.cos(angle));
			int length = walls[w][1];
			int tallest = -1;
			float tallestHeight = 0.0F;
			for (int i = 0; i < length; i++) {
				int bx = cx + (alongX ? i - length / 2 : 0);
				int bz = cz + (alongX ? 0 : i - length / 2);
				int height = 1 + (int) (Shapes.hash(w * 31 + i * 7 + 1) * 2.6F);
				for (int y = 0; y < height; y++) {
					boolean crying = Shapes.hash(w * 31 + i * 7 + y + 50) < 0.16F;
					Skin skin = crying ? CRYING : BRICKS;
					PROPS.add(new Block(bx, y, bz, bx + 1.0F, y + 1.0F, bz + 1.0F, skin, skin, 0xFFFFFF));
				}
				if (height > tallestHeight) {
					tallestHeight = height;
					tallest = i;
				}
			}
			int rx = cx + (alongX ? tallest - length / 2 : 0);
			int rz = cz + (alongX ? 0 : tallest - length / 2);
			RODS.add(new Rod(rx + 0.5F, tallestHeight, rz + 0.5F));
		}
		// Chorus trees near the rim: a crooked stem with side branches and flowers on top.
		float[] treeAngles = {35.0F, 155.0F, 275.0F, 115.0F};
		for (int k = 0; k < treeAngles.length; k++) {
			double angle = Math.toRadians(treeAngles[k]);
			float x = (float) Math.cos(angle) * 10.0F;
			float z = (float) Math.sin(angle) * 10.0F;
			int height = 3 + k % 2;
			for (int y = 0; y < height; y++) {
				PROPS.add(new Block(x - 0.28F, y, z - 0.28F, x + 0.28F, y + 1.0F, z + 0.28F, CHORUS, CHORUS, 0xFFFFFF));
			}
			// Branches at two heights, then flowers on every tip.
			float[][] branches = {{1.0F, 0.0F}, {-1.0F, 0.0F}, {0.0F, 1.0F}};
			for (int b = 0; b < 2; b++) {
				float[] dir = branches[(k + b) % branches.length];
				float by = height - 1.6F + b * 0.9F;
				float bx = x + dir[0] * 0.75F;
				float bz = z + dir[1] * 0.75F;
				PROPS.add(new Block(bx - 0.25F, by, bz - 0.25F, bx + 0.25F, by + 0.5F, bz + 0.25F, CHORUS, CHORUS, 0xFFFFFF));
				PROPS.add(new Block(bx - 0.28F, by + 0.5F, bz - 0.28F, bx + 0.28F, by + 1.3F, bz + 0.28F, CHORUS, CHORUS, 0xFFFFFF));
				PROPS.add(new Block(bx - 0.32F, by + 1.3F, bz - 0.32F, bx + 0.32F, by + 1.9F, bz + 0.32F, CHORUS_FLOWER, CHORUS_FLOWER, 0xFFFFFF));
			}
			PROPS.add(new Block(x - 0.34F, height, z - 0.34F, x + 0.34F, height + 0.68F, z + 0.34F, CHORUS_FLOWER, CHORUS_FLOWER, 0xFFFFFF));
		}
	}

	private VoidSepulture() {
	}

	private static Skin block(String name) {
		return new Skin(Identifier.withDefaultNamespace("textures/block/" + name + ".png"), 16, 16);
	}

	private static float radians(float degrees) {
		return degrees * (float) Math.PI / 180.0F;
	}

	// ----- The sky -----

	/** Where a point of the sky (azimuth, elevation) lies on the stage for this camera, or null off it. */
	private static float[] sky(Camera3D camera, double azimuth, float elevation, float margin) {
		float horizon = SceneFrame.HEIGHT / 2.0F - camera.pitch * 210.0F;
		double delta = Math.atan2(Math.sin(azimuth - camera.yaw), -Math.cos(azimuth - camera.yaw));
		float x = 160.0F + (float) delta * 190.0F;
		float y = horizon - elevation * 210.0F;
		if (x < -margin || x > SceneFrame.WIDTH + margin || y < -margin || y > SceneFrame.HEIGHT + margin) {
			return null;
		}
		return new float[] {x, y};
	}

	/** The void: a deep gradient, nebula clouds in magenta, violet and teal, a band of stars and single stars. */
	static void drawSky(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		float horizon = SceneFrame.HEIGHT / 2.0F - camera.pitch * 210.0F;
		int split = Math.max(1, Math.min(h - 1, Math.round(horizon + 8.0F)));
		Paint.fillGradient(graphics, 0, 0, w, split, 0xFF05021A, 0xFF3A1262);
		Paint.fillGradient(graphics, 0, split, w, h, 0xFF3A1262, 0xFF10061E);
		for (float[] cloud : NEBULA) {
			float[] p = sky(camera, cloud[0], cloud[1], cloud[2]);
			if (p == null) {
				continue;
			}
			int color = (int) cloud[3];
			Shapes.halo(graphics, p[0], p[1], cloud[2], FxMath.argb(cloud[4], color));
			Shapes.halo(graphics, p[0] + cloud[2] * 0.35F, p[1] - cloud[2] * 0.12F, cloud[2] * 0.55F, FxMath.argb(cloud[4] * 0.9F, color));
		}
		// The band of stars across the sky.
		for (int i = 0; i < 26; i++) {
			double azimuth = Math.PI * 2.0 * i / 26.0;
			float elevation = 0.28F + 0.22F * (float) Math.sin(azimuth * 1.0 + 0.6);
			float[] p = sky(camera, azimuth, elevation, 60.0F);
			if (p != null) {
				Shapes.halo(graphics, p[0], p[1], 34.0F, FxMath.argb(0.05F, 0xD8C8FF));
			}
		}
		for (int i = 0; i < 240; i++) {
			double azimuth;
			float elevation;
			if (i < 110) {
				azimuth = Math.PI * 2.0 * Shapes.hash(i * 3 + 401);
				elevation = 0.28F + 0.22F * (float) Math.sin(azimuth + 0.6) + (Shapes.hash(i * 3 + 402) - 0.5F) * 0.12F;
			} else {
				azimuth = Math.PI * 2.0 * Shapes.hash(i * 3 + 1);
				elevation = -0.1F + 1.0F * Shapes.hash(i * 3 + 2);
			}
			float[] p = sky(camera, azimuth, elevation, 2.0F);
			if (p == null) {
				continue;
			}
			float twinkle = 0.4F + 0.6F * (0.5F + 0.5F * (float) Math.sin(t * (1.0F + Shapes.hash(i) * 2.5F) + i));
			int color = i % 7 == 0 ? VOID_LIGHT : i % 11 == 0 ? TEAL : 0xFFFFFF;
			int x = Math.round(p[0]);
			int y = Math.round(p[1]);
			Paint.fill(graphics, x, y, x + 1, y + 1, FxMath.argb(0.8F * twinkle, color));
			if (i % 23 == 0) {
				// A bright star with a small cross of light.
				int a = FxMath.argb(0.45F * twinkle, color);
				Paint.fill(graphics, x - 2, y, x + 3, y + 1, a);
				Paint.fill(graphics, x, y - 2, x + 1, y + 3, a);
			}
		}
	}

	// ----- The world -----

	/**
	 * Everything of the set except the sky: floating islands, the dragon far away, the island with its
	 * floor, and the pillars, ruins and trees on it, the far ones first; then the beams.
	 */
	static void drawWorld(GuiGraphicsExtractor graphics, Camera3D camera, float t, Beams beams) {
		drawFloatingIslands(graphics, camera, t);
		drawDragon(graphics, camera, t);
		drawArena(graphics, camera, t, beams);
	}

	/** Only the island with its floor and everything that stands on it, for a scene with a sky of its own. */
	static void drawArena(GuiGraphicsExtractor graphics, Camera3D camera, float t, Beams beams) {
		drawIsland(graphics, camera, t, beams);
		List<Boxes3D.Piece> pieces = new ArrayList<>();
		for (float[] pillar : PILLARS) {
			float px = (float) Math.cos(radians(pillar[0])) * PILLAR_RADIUS;
			float pz = (float) Math.sin(radians(pillar[0])) * PILLAR_RADIUS;
			float clear = clearing(camera, px, pillar[1] / 2.0F, pz);
			if (clear > 0.03F) {
				pieces.add(new Boxes3D.Piece(camera.depth(px, pillar[1] / 2.0F, pz),
						() -> drawPillar(graphics, camera, px, pz, pillar[1], pillar[2] > 0.5F, t, clear)));
			}
		}
		for (Block block : PROPS) {
			float cx = (block.x0() + block.x1()) / 2.0F;
			float cy = (block.y0() + block.y1()) / 2.0F;
			float cz = (block.z0() + block.z1()) / 2.0F;
			float clear = clearing(camera, cx, cy, cz);
			if (clear > 0.03F) {
				pieces.add(new Boxes3D.Piece(camera.depth(cx, cy, cz), () -> Boxes3D.block(graphics, camera, block.x0(), block.y0(), block.z0(), block.x1(),
						block.y1(), block.z1(), block.side(), block.top(), 0xC8BCE0, clear)));
			}
		}
		for (Rod rod : RODS) {
			float clear = clearing(camera, rod.x(), rod.y(), rod.z());
			if (clear > 0.03F) {
				pieces.add(new Boxes3D.Piece(camera.depth(rod.x(), rod.y() + 0.5F, rod.z()), () -> drawRod(graphics, camera, rod, t, clear)));
			}
		}
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Boxes3D.Piece piece : pieces) {
			piece.draw().run();
		}
		drawBeams(graphics, camera, t, beams);
	}

	/** Things between the camera and the fight are moved out of the way, as a film crew would. */
	private static float clearing(Camera3D camera, float x, float y, float z) {
		return 1.0F - FxMath.clamp01((camera.depth(x, y, z) - 1.0F) / 3.0F);
	}

	/** End stone islands far out in the void, hazy with distance, a spike of obsidian on some. */
	private static void drawFloatingIslands(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		List<float[]> sorted = new ArrayList<>();
		for (float[] island : FLOATING) {
			float x = (float) Math.cos(radians(island[0])) * island[1];
			float z = (float) Math.sin(radians(island[0])) * island[1];
			sorted.add(new float[] {x, island[2] + 0.4F * (float) Math.sin(t * 0.5F + island[0]), z, island[3], island[1]});
		}
		sorted.sort((a, b) -> Float.compare(camera.depth(a[0], a[1], a[2]), camera.depth(b[0], b[1], b[2])));
		float[] p = new float[3];
		for (float[] island : sorted) {
			float x = island[0];
			float y = island[1];
			float z = island[2];
			float size = island[3];
			float fog = FxMath.clamp01((island[4] - 18.0F) / 45.0F) * 0.75F;
			int segments = 14;
			float[] xs = new float[segments];
			float[] ys = new float[segments];
			for (int i = 0; i < segments; i++) {
				double angle = Math.PI * 2.0 * i / segments;
				float r = size * (0.8F + 0.25F * Shapes.hash((int) (island[4] * 7) + i));
				camera.project(x + (float) Math.cos(angle) * r, y, z + (float) Math.sin(angle) * r, p);
				xs[i] = p[0];
				ys[i] = p[1];
			}
			// The rock underneath, narrowing to a point.
			float[] tip = new float[3];
			camera.project(x, y - size * 1.5F, z, tip);
			for (int i = 0; i < segments; i++) {
				int j = (i + 1) % segments;
				Camera3D.fillPolygon(graphics, new float[] {xs[i], xs[j], tip[0]}, new float[] {ys[i], ys[j], tip[1]}, 3,
						FxMath.argb(1.0F, FxMath.mix(0x2A2232, HAZE, fog)));
			}
			Camera3D.fillPolygon(graphics, xs, ys, segments, FxMath.argb(1.0F, FxMath.mix(0xB8B48C, 0x6A4A8E, fog)));
			if (size > 3.6F) {
				camera.line(graphics, x + size * 0.3F, y, z, x + size * 0.3F, y + size * 0.9F, z, size * 0.5F, FxMath.argb(1.0F, FxMath.mix(0x1A1028, HAZE, fog)));
				camera.project(x + size * 0.3F, y + size * 0.9F + 0.6F, z, p);
				Shapes.halo(graphics, p[0], p[1], camera.zoom * p[2] * 1.2F, FxMath.argb(0.25F, PINK));
			}
		}
	}

	/** The Ender Dragon circles far away over the void. */
	private static void drawDragon(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		// It crosses the sky behind the Seraph in the opening shot.
		float angle = -0.74F + t * 0.22F;
		float x = (float) Math.cos(angle) * 36.0F;
		float z = (float) Math.sin(angle) * 36.0F;
		float y = 8.5F + 1.5F * (float) Math.sin(t * 0.8F);
		if (camera.depth(x, y, z) > -6.0F) {
			return;
		}
		float[] p = new float[3];
		float[] q = new float[3];
		camera.project(x, y, z, p);
		camera.project((float) Math.cos(angle + 0.05F) * 36.0F, y, (float) Math.sin(angle + 0.05F) * 36.0F, q);
		if (p[0] < -40.0F || p[0] > SceneFrame.WIDTH + 40.0F || p[1] < -40.0F || p[1] > SceneFrame.HEIGHT + 40.0F) {
			return;
		}
		float scale = camera.zoom * p[2] * 0.09F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(p[0], p[1]);
		graphics.pose().scale(q[0] < p[0] ? -scale : scale, scale);
		DragonSprite.draw(graphics, t * 0.8F, 0.85F, 0.0F, 0.8F, VOID_LIGHT, 0.45F);
		graphics.pose().popMatrix();
	}

	/**
	 * The island: a rim of end stone with rock below; on top end stone, an arena of end stone bricks
	 * and around it a ring of obsidian with glowing crying obsidian. The void's light tints it.
	 */
	private static void drawIsland(GuiGraphicsExtractor graphics, Camera3D camera, float t, Beams beams) {
		int segments = 40;
		float[] p = new float[3];
		float[] tip = new float[3];
		camera.project(0.0F, -7.5F, 0.0F, tip);
		float[] a = new float[3];
		float[] b = new float[3];
		for (int i = 0; i < segments; i++) {
			double a1 = Math.PI * 2.0 * i / segments;
			double a2 = Math.PI * 2.0 * (i + 1) / segments;
			float x1 = (float) Math.cos(a1) * ISLAND;
			float z1 = (float) Math.sin(a1) * ISLAND;
			float x2 = (float) Math.cos(a2) * ISLAND;
			float z2 = (float) Math.sin(a2) * ISLAND;
			double middle = (a1 + a2) / 2.0;
			float nx = (float) Math.cos(middle);
			float nz = (float) Math.sin(middle);
			if (!camera.facesCamera(nx, 0.0F, nz)) {
				continue;
			}
			camera.project(x1 * 0.9F, -1.6F, z1 * 0.9F, a);
			camera.project(x2 * 0.9F, -1.6F, z2 * 0.9F, b);
			Camera3D.fillPolygon(graphics, new float[] {a[0], b[0], tip[0]}, new float[] {a[1], b[1], tip[1]}, 3,
					Camera3D.shaded(camera.inDaylight(0x241A30), 0.6F + 0.3F * Math.max(0.0F, -nx * 0.4F + nz * 0.5F), 1.0F));
			Boxes3D.tiled(graphics, camera, x1, 0.0F, z1, x2 - x1, 0.0F, z2 - z1, x1 * 0.9F - x1, -1.6F, z1 * 0.9F - z1, END_STONE, 0x9C8CB8, 1.0F, nx,
					0.0F, nz);
		}
		// The top, block by block.
		int range = (int) Math.ceil(ISLAND);
		for (int i = -range; i < range; i++) {
			for (int j = -range; j < range; j++) {
				float cx = i + 0.5F;
				float cz = j + 0.5F;
				float r = (float) Math.sqrt(cx * cx + cz * cz);
				if (r > ISLAND - 0.35F) {
					continue;
				}
				Skin skin = END_STONE;
				if (r < 3.7F) {
					skin = BRICKS;
				} else if (r >= 4.3F && r < 5.5F) {
					skin = Shapes.hash(i * 53 + j * 7 + 900) < 0.22F ? CRYING : OBSIDIAN;
				}
				int tint = FxMath.mix(0xE6DEF2, 0xFFFFFF, 0.5F * Shapes.hash(i * 31 + j * 17 + 5));
				// Purple light from the orb over the Seraph, and the far floor sinking into the dark.
				if (beams.strength() > 0.0F) {
					float dx = cx - beams.x();
					float dz = cz - beams.z();
					float glow = beams.strength() * FxMath.clamp01(1.0F - (float) Math.sqrt(dx * dx + dz * dz) / 6.5F);
					tint = FxMath.mix(tint, 0xFF9CF0, 0.45F * glow);
				}
				if (skin == CRYING) {
					tint = 0xFFFFFF;
				}
				tint = FxMath.mix(tint, 0x50407A, 0.55F * FxMath.clamp01((r - 5.5F) / 5.5F));
				Boxes3D.tiled(graphics, camera, i, 0.0F, j, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, skin, tint, 1.0F, 0.0F, 1.0F, 0.0F);
			}
		}
		// The crying obsidian glows.
		for (int i = -range; i < range; i++) {
			for (int j = -range; j < range; j++) {
				float cx = i + 0.5F;
				float cz = j + 0.5F;
				float r = (float) Math.sqrt(cx * cx + cz * cz);
				if (r >= 4.3F && r < 5.5F && Shapes.hash(i * 53 + j * 7 + 900) < 0.22F) {
					camera.project(cx, 0.05F, cz, p);
					float pulse = 0.7F + 0.3F * (float) Math.sin(t * 2.0F + i + j);
					Shapes.halo(graphics, p[0], p[1], camera.zoom * p[2] * 0.7F, FxMath.argb(0.18F * pulse, 0x9A3CFF));
				}
			}
		}
	}

	/** An obsidian pillar with a bedrock stand and an End crystal turning on top, some in an iron cage. */
	private static void drawPillar(GuiGraphicsExtractor graphics, Camera3D camera, float x, float z, float height, boolean caged, float t,
			float alpha) {
		// Obsidian, lit by the void: lighter than in the game, so its purple flecks show on film.
		Boxes3D.block(graphics, camera, x - PILLAR_HALF, -0.5F, z - PILLAR_HALF, x + PILLAR_HALF, height, z + PILLAR_HALF, OBSIDIAN, OBSIDIAN, 0xFFFFFF,
				alpha);
		Boxes3D.block(graphics, camera, x - 0.5F, height, z - 0.5F, x + 0.5F, height + 0.4F, z + 0.5F, BEDROCK, BEDROCK, 0xD0C8E0, alpha);
		float bob = 0.18F * (float) Math.sin(t * 2.0F + x);
		float cy = height + 1.35F + bob;
		float[] p = new float[3];
		camera.project(x, cy, z, p);
		Shapes.halo(graphics, p[0], p[1], camera.zoom * p[2] * 0.95F, FxMath.argb(0.2F * alpha, PINK));
		// The crystal: a glass cube turning one way around a glowing core turning the other.
		Boxes3D.Basis outer = Boxes3D.Basis.world(x, cy, z).turned(0.0F, 1.0F, 0.0F, t * 1.4F + x).turned(0.7071F, 0.0F, 0.7071F, 0.6F);
		Boxes3D.Basis core = Boxes3D.Basis.world(x, cy, z).turned(0.0F, 1.0F, 0.0F, -t * 2.1F).turned(0.0F, 0.0F, 1.0F, 0.785F);
		Boxes3D.cube(graphics, camera, core, 7.0F, CRYING, 0xFFFFFF, alpha);
		Boxes3D.cube(graphics, camera, outer, 13.0F, GLASS, 0xFFFFFF, 0.75F * alpha);
		if (caged) {
			float c = 0.95F;
			float top = height + 2.6F;
			int tint = 0xD8D0E8;
			Boxes3D.tiled(graphics, camera, x - c, top, z + c, 2.0F * c, 0.0F, 0.0F, 0.0F, height + 0.4F - top, 0.0F, IRON_BARS, tint, alpha, 0.0F, 0.0F, 1.0F);
			Boxes3D.tiled(graphics, camera, x + c, top, z - c, -2.0F * c, 0.0F, 0.0F, 0.0F, height + 0.4F - top, 0.0F, IRON_BARS, tint, alpha, 0.0F, 0.0F,
					-1.0F);
			Boxes3D.tiled(graphics, camera, x + c, top, z + c, 0.0F, 0.0F, -2.0F * c, 0.0F, height + 0.4F - top, 0.0F, IRON_BARS, tint, alpha, 1.0F, 0.0F,
					0.0F);
			Boxes3D.tiled(graphics, camera, x - c, top, z - c, 0.0F, 0.0F, 2.0F * c, 0.0F, height + 0.4F - top, 0.0F, IRON_BARS, tint, alpha, -1.0F, 0.0F,
					0.0F);
		}
	}

	/** An end rod: a white stick of light on a ruin. */
	private static void drawRod(GuiGraphicsExtractor graphics, Camera3D camera, Rod rod, float t, float alpha) {
		camera.line(graphics, rod.x(), rod.y(), rod.z(), rod.x(), rod.y() + 0.12F, rod.z(), 3.2F, FxMath.argb(alpha, 0xE8E0F0));
		camera.line(graphics, rod.x(), rod.y() + 0.1F, rod.z(), rod.x(), rod.y() + 1.0F, rod.z(), 1.2F, FxMath.argb(alpha, 0xFFFFFF));
		float[] p = new float[3];
		camera.project(rod.x(), rod.y() + 0.6F, rod.z(), p);
		float flicker = 0.85F + 0.15F * (float) Math.sin(t * 9.0F + rod.x() * 3.0F);
		Shapes.halo(graphics, p[0], p[1], camera.zoom * p[2] * 1.1F, FxMath.argb(0.22F * alpha * flicker, 0xFFF4E0));
	}

	/** The beams of the crystals, pulsing into an orb of void over the Seraph. */
	private static void drawBeams(GuiGraphicsExtractor graphics, Camera3D camera, float t, Beams beams) {
		if (beams.strength() <= 0.01F) {
			return;
		}
		float[] a = new float[3];
		float[] b = new float[3];
		float[] q = new float[3];
		camera.project(beams.x(), beams.y(), beams.z(), b);
		for (int i = 0; i < PILLARS.length; i++) {
			float[] pillar = PILLARS[i];
			float px = (float) Math.cos(radians(pillar[0])) * PILLAR_RADIUS;
			float pz = (float) Math.sin(radians(pillar[0])) * PILLAR_RADIUS;
			float clear = clearing(camera, px, pillar[1], pz);
			float flicker = beams.strength() * (0.75F + 0.25F * (float) Math.sin(t * 13.0F + i * 2.1F)) * Math.max(0.35F, clear);
			camera.project(px, pillar[1] + 1.35F, pz, a);
			Sprites.bar(graphics, a[0], a[1], b[0], b[1], 5.0F, FxMath.argb(0.2F * flicker, PINK));
			Sprites.bar(graphics, a[0], a[1], b[0], b[1], 1.6F, FxMath.argb(0.95F * flicker, 0xFFD2F6));
			// Bright pulses running along each beam to the orb.
			for (int k = 0; k < 3; k++) {
				float u = (t * 0.9F + k / 3.0F + i * 0.17F) % 1.0F;
				float x = a[0] + (b[0] - a[0]) * u;
				float y = a[1] + (b[1] - a[1]) * u;
				Shapes.disc(graphics, x, y, 1.6F, FxMath.argb(0.9F * flicker, 0xFFFFFF));
			}
		}
		camera.project(beams.x(), beams.y(), beams.z(), q);
		float unit = camera.zoom * q[2];
		float pulse = 0.85F + 0.15F * (float) Math.sin(t * 6.0F);
		Shapes.halo(graphics, q[0], q[1], unit * 0.85F * pulse, FxMath.argb(0.22F * beams.strength(), VOID));
		Shapes.halo(graphics, q[0], q[1], unit * 0.42F * pulse, FxMath.argb(0.5F * beams.strength(), VOID_LIGHT));
		Shapes.disc(graphics, q[0], q[1], unit * 0.22F, FxMath.argb(beams.strength(), 0xFFFFFF));
		Shapes.ring(graphics, q[0], q[1], unit * (0.5F + 0.15F * (float) Math.sin(t * 4.0F)), 0.8F, FxMath.argb(0.6F * beams.strength(), PINK));
	}

	/** Motes of the void drifting up around the arena, in front of everything else of the set. */
	static void drawMotes(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		float[] p = new float[3];
		for (int i = 0; i < 70; i++) {
			double angle = Math.PI * 2.0 * Shapes.hash(i * 5 + 1100);
			float r = 1.5F + 8.0F * Shapes.hash(i * 5 + 1101);
			float rise = (Shapes.hash(i * 5 + 1102) * 5.0F + t * (0.3F + 0.4F * Shapes.hash(i * 5 + 1103))) % 5.0F;
			float x = (float) Math.cos(angle + t * 0.05F) * r;
			float z = (float) Math.sin(angle + t * 0.05F) * r;
			if (camera.depth(x, rise, z) > 2.0F) {
				continue;
			}
			camera.project(x, rise, z, p);
			float fade = (float) Math.sin(Math.PI * rise / 5.0F);
			float size = 0.7F * p[2];
			int color = i % 3 == 0 ? PINK : i % 3 == 1 ? VOID_LIGHT : TEAL;
			Paint.fill(graphics, Math.round(p[0] - size), Math.round(p[1] - size), Math.round(p[0] + size + 0.5F), Math.round(p[1] + size + 0.5F),
					FxMath.argb(0.75F * fade, color));
		}
	}
}
