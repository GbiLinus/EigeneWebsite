package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The 27 slots of the main inventory (the three rows above the hotbar), always on screen in a corner,
 * with how many slots are still free. Hidden while the HUD is hidden (F1), while the inventory itself
 * is open, during MovieMode films and while a drop scene plays.
 */
public final class InventoryHud {
	public static final int COLUMNS = 9;
	public static final int ROWS = 3;
	private static final int SLOT = 18;
	private static final int PAD = 4;
	private static final int HEADER = 11;
	private static final int MARGIN = 4;
	/** Height of the hotbar with the hearts, food and armour above it. */
	private static final int HOTBAR_ZONE = 52;
	/** Panel size before scaling. */
	public static final int WIDTH = PAD * 2 + COLUMNS * SLOT;
	public static final int HEIGHT = PAD * 2 + HEADER + ROWS * SLOT;

	private InventoryHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		RngConfig config = RngConfig.get();
		Minecraft minecraft = Minecraft.getInstance();
		Player player = minecraft.player;
		if (!config.inventoryHud || player == null || MovieHud.isHidden() || dev.rngdropfx.fx.AnimationManager.INSTANCE.playsScene() || minecraft.gui.hud.isHidden()
				|| minecraft.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) {
			return;
		}
		float scale = config.inventoryHudScaleValue();
		int width = Math.round(WIDTH * scale);
		int height = Math.round(HEIGHT * scale);
		HudCorner corner = config.inventoryHudCornerValue();
		int x = corner.x(graphics.guiWidth(), width, MARGIN);
		int y = corner.y(graphics.guiHeight(), height, MARGIN);
		y = clearOfHotbar(corner, x, y, width, height, graphics.guiWidth(), graphics.guiHeight());
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		draw(graphics, minecraft.font, player.getInventory());
		graphics.pose().popMatrix();
	}

	/**
	 * In a bottom corner of a narrow screen the panel would cover the hotbar, its offhand slot or the
	 * hearts above it: then it moves up above them.
	 */
	static int clearOfHotbar(HudCorner corner, int x, int y, int width, int height, int screenWidth, int screenHeight) {
		if (!corner.bottom()) {
			return y;
		}
		int center = screenWidth / 2;
		int left = center - 91 - 30;
		int right = center + 91 + 30;
		if (x < right && x + width > left) {
			return Math.min(y, screenHeight - height - HOTBAR_ZONE);
		}
		return y;
	}

	private static void draw(GuiGraphicsExtractor graphics, Font font, Inventory inventory) {
		int accent = Theme.hudThemed() ? Theme.accent() : Theme.LINE_STRONG;
		UiDraw.roundRect(graphics, 0, 0, WIDTH, HEIGHT, 6, Theme.argb(0.72F, Theme.PANEL));
		UiDraw.roundBorder(graphics, 0, 0, WIDTH, HEIGHT, 6, Theme.argb(0.55F, Theme.mix(Theme.LINE_STRONG, accent, 0.45F)));
		int free = 0;
		for (int i = 0; i < COLUMNS * ROWS; i++) {
			if (inventory.getItem(Inventory.getSelectionSize() + i).isEmpty()) {
				free++;
			}
		}
		UiDraw.label(graphics, font, I18n.get("rngdropfx.hud.inventory"), PAD + 1, PAD, Theme.argb(1.0F, Theme.TEXT_MUTED));
		String freeText = I18n.get("rngdropfx.hud.inventory_free", free);
		int freeColor = free == 0 ? Theme.DANGER : free <= 3 ? Theme.WARNING : Theme.TEXT_SUB;
		UiDraw.text(graphics, font, freeText, WIDTH - PAD - 1 - font.width(freeText), PAD, Theme.argb(1.0F, freeColor));
		int top = PAD + HEADER;
		for (int row = 0; row < ROWS; row++) {
			for (int column = 0; column < COLUMNS; column++) {
				int sx = PAD + column * SLOT;
				int sy = top + row * SLOT;
				UiDraw.roundRect(graphics, sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 3, Theme.argb(0.55F, Theme.TILE));
				ItemStack stack = inventory.getItem(Inventory.getSelectionSize() + row * COLUMNS + column);
				if (!stack.isEmpty()) {
					graphics.item(stack, sx + 1, sy + 1);
					graphics.itemDecorations(font, stack, sx + 1, sy + 1);
				}
			}
		}
	}
}
