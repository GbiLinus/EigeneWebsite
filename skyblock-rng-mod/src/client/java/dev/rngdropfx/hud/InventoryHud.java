package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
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
 * The 27 slots of the main inventory (the three rows above the hotbar), always on screen, with how many
 * slots are still free, in the menu's colours. Its place and size come from the HUD editor. Hidden while
 * the HUD is hidden (F1), while the inventory itself is open, during MovieMode films and while a drop
 * scene plays.
 */
public final class InventoryHud {
	public static final int COLUMNS = 9;
	public static final int ROWS = 3;
	private static final int SLOT = 18;
	private static final int PAD = 5;
	private static final int HEADER = 12;
	/** Panel size before scaling. */
	public static final int WIDTH = PAD * 2 + COLUMNS * SLOT;
	public static final int HEIGHT = PAD * 2 + HEADER + ROWS * SLOT;

	private InventoryHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		RngConfig config = RngConfig.get();
		Minecraft minecraft = Minecraft.getInstance();
		Player player = minecraft.player;
		if (!config.showInventoryHud() || player == null || MovieHud.isHidden() || minecraft.gui.hud.isHidden()) {
			return;
		}
		boolean editing = HudEditorScreen.isOpen();
		// Any open container (inventory, chest, ender chest, ...) shows the inventory itself: drawing it again
		// under the window would only cost time while the chest draws its own items.
		if (!editing && (AnimationManager.INSTANCE.playsScene()
				|| minecraft.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)) {
			return;
		}
		HudLayout.Box box = HudLayout.box(HudPart.INVENTORY, minecraft, graphics.guiWidth(), graphics.guiHeight());
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		draw(graphics, minecraft.font, player.getInventory());
		graphics.pose().popMatrix();
	}

	private static void draw(GuiGraphicsExtractor graphics, Font font, Inventory inventory) {
		HudStyle.panel(graphics, 0, 0, WIDTH, HEIGHT, 7);
		int free = 0;
		for (int i = 0; i < COLUMNS * ROWS; i++) {
			if (inventory.getItem(Inventory.getSelectionSize() + i).isEmpty()) {
				free++;
			}
		}
		HudStyle.label(graphics, font, I18n.get("rngdropfx.hud.inventory"), PAD + 1, PAD);
		String freeText = I18n.get("rngdropfx.hud.inventory_free", free);
		int freeColor = free == 0 ? Theme.DANGER : free <= 3 ? Theme.WARNING : Theme.palette().text();
		UiDraw.text(graphics, font, freeText, WIDTH - PAD - 1 - font.width(freeText), PAD, Theme.argb(1.0F, freeColor));
		int top = PAD + HEADER;
		for (int row = 0; row < ROWS; row++) {
			for (int column = 0; column < COLUMNS; column++) {
				int sx = PAD + column * SLOT;
				int sy = top + row * SLOT;
				HudStyle.slot(graphics, sx, sy, sx + SLOT - 1, sy + SLOT - 1);
			}
		}
		// The items after all the slots: so the slots stay one batch.
		for (int row = 0; row < ROWS; row++) {
			for (int column = 0; column < COLUMNS; column++) {
				int sx = PAD + column * SLOT;
				int sy = top + row * SLOT;
				ItemStack stack = inventory.getItem(Inventory.getSelectionSize() + row * COLUMNS + column);
				if (!stack.isEmpty()) {
					graphics.item(stack, sx + 1, sy + 1);
					graphics.itemDecorations(font, stack, sx + 1, sy + 1);
				}
			}
		}
	}
}
