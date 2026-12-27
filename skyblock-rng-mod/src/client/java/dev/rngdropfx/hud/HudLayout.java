package dev.rngdropfx.hud;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.RngConfig.HudPlacement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Where every HUD part is drawn: its default place, or the place and size the player gave it in the
 * HUD editor. A moved part is pinned at the edge or centre of the screen third it is in (see
 * {@link HudPlacement}), so it keeps its place when the window changes size, and it never leaves the
 * screen.
 */
public final class HudLayout {
	public static final float MIN_SCALE = 0.5F;
	public static final float MAX_SCALE = 2.0F;
	/** The hotbar group: the 182 pixel wide hotbar and the bars above it, up to the armour row. */
	public static final int HOTBAR_WIDTH = 182;
	public static final int HOTBAR_HEIGHT = 49;
	/** A typical drop banner; the real one grows with its text around the same centre. */
	public static final int BANNER_WIDTH = 220;
	public static final int BANNER_HEIGHT = 100;
	private static final int MARGIN = 4;
	/** The game's own HUD parts that belong to the hotbar group. */
	private static final List<Identifier> HOTBAR_GROUP = List.of(
			VanillaHudElements.HOTBAR,
			VanillaHudElements.ARMOR_BAR,
			VanillaHudElements.HEALTH_BAR,
			VanillaHudElements.FOOD_BAR,
			VanillaHudElements.AIR_BAR,
			VanillaHudElements.MOUNT_HEALTH,
			VanillaHudElements.INFO_BAR,
			VanillaHudElements.EXPERIENCE_LEVEL,
			VanillaHudElements.HELD_ITEM_TOOLTIP);

	/** A part on the screen: top left corner, size after scaling, and the scale. */
	public record Box(float x, float y, float width, float height, float scale) {
		public boolean contains(double px, double py) {
			return px >= x && px < x + width && py >= y && py < y + height;
		}

		public float right() {
			return x + width;
		}

		public float bottom() {
			return y + height;
		}

		public float centerX() {
			return x + width / 2.0F;
		}

		public float centerY() {
			return y + height / 2.0F;
		}
	}

	private HudLayout() {
	}

	/**
	 * Moves the game's hotbar, hearts, food, armour and experience bar together with the hotbar group.
	 * Call once at start-up, after the other wrappers of these parts, so this one is outermost.
	 */
	public static void install() {
		for (Identifier id : HOTBAR_GROUP) {
			HudElementRegistry.replaceElement(id, original -> (graphics, deltaTracker) -> {
				boolean moved = pushHotbarGroup(graphics);
				try {
					original.extractRenderState(graphics, deltaTracker);
				} finally {
					if (moved) {
						graphics.pose().popMatrix();
					}
				}
			});
		}
	}

	/** Puts the transform of a moved hotbar group on the pose stack; false (nothing pushed) at its default place. */
	public static boolean pushHotbarGroup(GuiGraphicsExtractor graphics) {
		// With the own HUD off the game's hotbar stays at its own place.
		if (!RngConfig.get().customHud || !RngConfig.get().hudLayout.containsKey(HudPart.HOTBAR.id())) {
			return false;
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		Box box = box(HudPart.HOTBAR, Minecraft.getInstance(), width, height);
		float[] home = hotbarHome(width, height);
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		graphics.pose().translate(-home[0], -home[1]);
		return true;
	}

	/** Where a part is drawn on a screen of this size (in GUI pixels). */
	public static Box box(HudPart part, Minecraft minecraft, int screenWidth, int screenHeight) {
		RngConfig config = RngConfig.get();
		float scale = scale(part, config);
		float width = baseWidth(part, minecraft) * scale;
		float height = baseHeight(part) * scale;
		HudPlacement placement = config.hudLayout.get(part.id());
		float[] position = placement == null
				? defaultPosition(part, config, screenWidth, screenHeight, width, height)
				: place(placement, screenWidth, screenHeight, width, height);
		return new Box(position[0], position[1], width, height, scale);
	}

	/** Puts a part with its top left corner at ({@code x}, {@code y}), keeping its size. */
	public static void move(HudPart part, Minecraft minecraft, float x, float y, int screenWidth, int screenHeight) {
		RngConfig config = RngConfig.get();
		float scale = scale(part, config);
		float width = baseWidth(part, minecraft) * scale;
		float height = baseHeight(part) * scale;
		config.hudLayout.put(part.id(), store(x, y, width, height, screenWidth, screenHeight, part == HudPart.BANNER ? 1.0F : scale));
	}

	/** Gives a part a new size around its centre. The banner's size is the banner size setting. */
	public static void resize(HudPart part, Minecraft minecraft, float newScale, int screenWidth, int screenHeight) {
		RngConfig config = RngConfig.get();
		float scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Math.round(newScale * 100.0F) / 100.0F));
		Box before = box(part, minecraft, screenWidth, screenHeight);
		float width = baseWidth(part, minecraft) * scale;
		float height = baseHeight(part) * scale;
		float x = before.centerX() - width / 2.0F;
		float y = before.centerY() - height / 2.0F;
		if (part == HudPart.BANNER) {
			config.hudScale = scale;
			config.hudLayout.put(part.id(), store(x, y, width, height, screenWidth, screenHeight, 1.0F));
		} else {
			config.hudLayout.put(part.id(), store(x, y, width, height, screenWidth, screenHeight, scale));
		}
	}

	/** Back to the default place and size. */
	public static void reset(HudPart part) {
		RngConfig config = RngConfig.get();
		config.hudLayout.remove(part.id());
		if (part == HudPart.BANNER) {
			config.hudScale = 1.0F;
		}
	}

	public static void resetAll() {
		for (HudPart part : HudPart.values()) {
			reset(part);
		}
	}

	public static boolean isMoved(HudPart part) {
		return RngConfig.get().hudLayout.containsKey(part.id());
	}

	// ----- Pure maths, unit tested -----

	/** Top left corner of a part with this placement on a screen of this size; always on the screen. */
	static float[] place(HudPlacement placement, int screenWidth, int screenHeight, float width, float height) {
		float x = placement.x * screenWidth - placement.anchorX * width;
		float y = placement.y * screenHeight - placement.anchorY * height;
		return new float[] {Math.round(clamp(x, 0.0F, screenWidth - width)), Math.round(clamp(y, 0.0F, screenHeight - height))};
	}

	/** The placement for a part at ({@code x}, {@code y}): pinned at the edge or centre of its screen third. */
	static HudPlacement store(float x, float y, float width, float height, int screenWidth, int screenHeight, float scale) {
		x = clamp(x, 0.0F, screenWidth - width);
		y = clamp(y, 0.0F, screenHeight - height);
		float anchorX = anchor(x + width / 2.0F, screenWidth);
		float anchorY = anchor(y + height / 2.0F, screenHeight);
		return new HudPlacement((x + anchorX * width) / Math.max(1, screenWidth), (y + anchorY * height) / Math.max(1, screenHeight), anchorX, anchorY,
				scale);
	}

	/** 0 in the first third (pinned at the left or top edge), 0.5 in the middle, 1 in the last third. */
	static float anchor(float center, int size) {
		if (center < size / 3.0F) {
			return 0.0F;
		}
		return center > size * 2.0F / 3.0F ? 1.0F : 0.5F;
	}

	/** How close (GUI pixels) a part must come to a line to snap to it. */
	static final float SNAP = 5.0F;

	/**
	 * Snaps a part on one axis: its start, centre or end to the screen's edges (or 4 pixels in from them),
	 * the screen's centre line, and the edges and centres of the other parts ({@code others}: start and
	 * end of each).
	 *
	 * @return the new start, and the line it snapped to (NaN if none) for a guide
	 */
	static float[] snap(float start, float size, int screen, List<float[]> others) {
		List<float[]> lines = new ArrayList<>();
		// Each entry: the line, and which point of the part goes onto it (0 start, 0.5 centre, 1 end).
		lines.add(new float[] {0.0F, 0.0F});
		lines.add(new float[] {MARGIN, 0.0F});
		lines.add(new float[] {screen, 1.0F});
		lines.add(new float[] {screen - MARGIN, 1.0F});
		lines.add(new float[] {screen / 2.0F, 0.5F});
		for (float[] other : others) {
			lines.add(new float[] {other[0], 0.0F});
			lines.add(new float[] {other[1], 0.0F});
			lines.add(new float[] {other[0], 1.0F});
			lines.add(new float[] {other[1], 1.0F});
			lines.add(new float[] {(other[0] + other[1]) / 2.0F, 0.5F});
		}
		float best = start;
		float bestDistance = SNAP;
		float guide = Float.NaN;
		for (float[] line : lines) {
			float candidate = line[0] - line[1] * size;
			float distance = Math.abs(candidate - start);
			if (distance <= bestDistance) {
				bestDistance = distance;
				best = candidate;
				guide = line[0];
			}
		}
		return new float[] {best, guide};
	}

	/** Default top left corner of a part of this size. */
	static float[] defaultPosition(HudPart part, RngConfig config, int screenWidth, int screenHeight, float width, float height) {
		return switch (part) {
			case HOTBAR -> hotbarHome(screenWidth, screenHeight);
			case STATS -> new float[] {MARGIN, MARGIN};
			case PLAN -> new float[] {MARGIN, Math.round(clamp(screenHeight * 0.62F, 0.0F, screenHeight - height - MARGIN))};
			case PROFIT -> new float[] {MARGIN, Math.round(clamp(screenHeight * 0.22F, 0.0F, screenHeight - height))};
			case PICKAXE -> pickaxeHome(place(HudPart.PROFIT, config, screenWidth, screenHeight), screenWidth, screenHeight, width, height);
			case DON_TIMER -> new float[] {screenWidth - width - 6, 6};
			case FORGE -> new float[] {screenWidth - width - 6, 24};
			case FORGE_PLAN -> new float[] {MARGIN + PlanHud.WIDTH + 6, MARGIN + 18};
			case SIDEBAR -> sidebarHome(config, screenWidth, screenHeight, width, height);
			case BANNER -> new float[] {Math.round(screenWidth / 2.0F - width / 2.0F),
					Math.round(clamp(screenHeight * 0.27F + config.hudYOffset - height / 2.0F, 0.0F, screenHeight - height))};
			case INVENTORY -> {
				float x = screenWidth - width - MARGIN;
				float y = screenHeight - height - MARGIN;
				// On a narrow screen the bottom right corner would cover the hotbar or the hearts: above them.
				float center = screenWidth / 2.0F;
				if (x < center + HOTBAR_WIDTH / 2.0F + 30 && x + width > center - HOTBAR_WIDTH / 2.0F - 30) {
					y = screenHeight - height - 52;
				}
				yield new float[] {Math.round(x), Math.round(Math.max(0.0F, y))};
			}
		};
	}

	/**
	 * Where the game puts its sidebar: at the right edge, the middle a little below the screen's centre. If the
	 * inventory is shown there, the sidebar moves up above it (as far as the screen allows).
	 */
	static float[] sidebarHome(RngConfig config, int screenWidth, int screenHeight, float width, float height) {
		float x = screenWidth - width - 3;
		float y = screenHeight / 2.0F - height / 3.0F;
		if (config.showInventoryHud()) {
			float scale = scale(HudPart.INVENTORY, config);
			float inventoryWidth = InventoryHud.WIDTH * scale;
			float inventoryHeight = InventoryHud.HEIGHT * scale;
			HudPlacement placement = config.hudLayout.get(HudPart.INVENTORY.id());
			float[] inventory = placement == null
					? defaultPosition(HudPart.INVENTORY, config, screenWidth, screenHeight, inventoryWidth, inventoryHeight)
					: place(placement, screenWidth, screenHeight, inventoryWidth, inventoryHeight);
			boolean sameColumn = x < inventory[0] + inventoryWidth && x + width > inventory[0];
			if (sameColumn && y + height > inventory[1] - 3 && y < inventory[1] + inventoryHeight) {
				y = inventory[1] - height - 3;
			}
		}
		return new float[] {Math.round(x), Math.round(clamp(y, 0.0F, screenHeight - height))};
	}

	/** Where the profit tracker is: left, top, width and height. */
	private static float[] place(HudPart part, RngConfig config, int screenWidth, int screenHeight) {
		float scale = scale(part, config);
		float width = ProfitHud.WIDTH * scale;
		float height = baseHeight(part) * scale;
		HudPlacement placement = config.hudLayout.get(part.id());
		float[] at = placement == null ? defaultPosition(part, config, screenWidth, screenHeight, width, height)
				: place(placement, screenWidth, screenHeight, width, height);
		return new float[] {at[0], at[1], width, height};
	}

	/**
	 * On top of the profit tracker, whose lower edge moves with its list. In the lower third of the screen it is the upper
	 * edge that moves, so there it goes below, if there is room.
	 */
	static float[] pickaxeHome(float[] profit, int screenWidth, int screenHeight, float width, float height) {
		float above = profit[1] - height - 3;
		float below = profit[1] + profit[3] + 3;
		boolean low = anchor(profit[1] + profit[3] / 2.0F, screenHeight) == 1.0F;
		float y = above < 0.0F || low && below + height <= screenHeight ? below : above;
		return new float[] {Math.round(clamp(profit[0], 0.0F, screenWidth - width)), Math.round(clamp(y, 0.0F, screenHeight - height))};
	}

	/** Where the hotbar group is at its default place: the game draws it there. */
	static float[] hotbarHome(int screenWidth, int screenHeight) {
		return new float[] {screenWidth / 2 - HOTBAR_WIDTH / 2, screenHeight - HOTBAR_HEIGHT};
	}

	private static float scale(HudPart part, RngConfig config) {
		if (part == HudPart.BANNER) {
			return config.hudScaleValue();
		}
		HudPlacement placement = config.hudLayout.get(part.id());
		if (placement == null && part == HudPart.PICKAXE) {
			// One piece with the profit tracker.
			return scale(HudPart.PROFIT, config);
		}
		return placement == null ? 1.0F : Math.max(MIN_SCALE, Math.min(MAX_SCALE, placement.scale));
	}

	static int baseWidth(HudPart part, Minecraft minecraft) {
		return switch (part) {
			case HOTBAR -> HOTBAR_WIDTH;
			case INVENTORY -> InventoryHud.WIDTH;
			case STATS -> StatsHud.width(minecraft);
			case DON_TIMER -> dev.rngdropfx.tools.DonExpresso.countdownWidth(minecraft.font);
			case BANNER -> BANNER_WIDTH;
			case SIDEBAR -> SidebarHud.width(minecraft);
			case PROFIT -> ProfitHud.WIDTH;
			case PICKAXE -> PickaxeHud.WIDTH;
			case PLAN -> PlanHud.WIDTH;
			case FORGE -> ForgeHud.WIDTH;
			case FORGE_PLAN -> ForgePlanHud.WIDTH;
		};
	}

	static int baseHeight(HudPart part) {
		return switch (part) {
			case HOTBAR -> HOTBAR_HEIGHT;
			case INVENTORY -> InventoryHud.HEIGHT;
			case STATS -> StatsHud.HEIGHT;
			case DON_TIMER -> 14;
			case BANNER -> BANNER_HEIGHT;
			case SIDEBAR -> SidebarHud.height(Minecraft.getInstance());
			case PROFIT -> ProfitHud.height();
			case PICKAXE -> PickaxeHud.HEIGHT;
			case PLAN -> PlanHud.height();
			case FORGE -> ForgeHud.height();
			case FORGE_PLAN -> ForgePlanHud.height();
		};
	}

	private static float clamp(float value, float min, float max) {
		return Math.max(min, Math.min(Math.max(min, max), value));
	}
}
