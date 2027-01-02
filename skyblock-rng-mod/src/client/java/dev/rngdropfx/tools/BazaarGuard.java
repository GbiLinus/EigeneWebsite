package dev.rngdropfx.tools;

import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;

/**
 * Guards the Bazaar's "Sell Sacks Now" and "Sell Inventory Now" buttons: the first click only arms them,
 * the sale goes through with a second click on the same button within three seconds. A red frame and a
 * line above the chest say so.
 */
public final class BazaarGuard {
	static final long ARMED_MILLIS = 3000L;

	/** What a button sells. */
	enum Kind {
		SACKS, INVENTORY
	}

	private static Slot armedSlot;
	private static Kind armedKind;
	private static long armedUntil;

	private BazaarGuard() {
	}

	/** Which guarded button this is, from the window title and the item's name; null for any other. */
	static Kind kind(String title, String itemName, boolean sacks, boolean inventory) {
		if (title == null || itemName == null || !title.toLowerCase(Locale.ROOT).contains("bazaar")) {
			return null;
		}
		String name = itemName.replaceAll("§.", "").trim().toLowerCase(Locale.ROOT);
		if (sacks && name.equals("sell sacks now")) {
			return Kind.SACKS;
		}
		if (inventory && name.equals("sell inventory now")) {
			return Kind.INVENTORY;
		}
		return null;
	}

	/**
	 * Called before a click on a slot of a chest screen.
	 *
	 * @return true if the click must not reach the server
	 */
	public static boolean blocks(Screen screen, Slot slot) {
		if (slot == null || !slot.hasItem()) {
			return false;
		}
		RngConfig config = RngConfig.get();
		Kind kind = kind(screen.getTitle().getString(), slot.getItem().getHoverName().getString(), config.bazaarConfirmSacks,
				config.bazaarConfirmInventory);
		if (kind == null) {
			return false;
		}
		long now = System.currentTimeMillis();
		if (armedSlot == slot && now < armedUntil) {
			armedSlot = null;
			armedUntil = 0L;
			return false;
		}
		armedSlot = slot;
		armedKind = kind;
		armedUntil = now + ARMED_MILLIS;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F, 0.8F));
		return true;
	}

	/** Whether a button waits for its second click; used by the automated client test. */
	public static boolean armed() {
		return armedSlot != null && System.currentTimeMillis() < armedUntil;
	}

	/** Draws the frame around the armed button and the line above the chest. */
	public static void render(Screen screen, GuiGraphicsExtractor graphics, int leftPos, int topPos) {
		long now = System.currentTimeMillis();
		if (armedSlot == null || now >= armedUntil) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		float left = (armedUntil - now) / 1000.0F;
		float pulse = 0.6F + 0.4F * (float) Math.sin(now / 90.0);
		int x = leftPos + armedSlot.x;
		int y = topPos + armedSlot.y;
		int red = 0xFF4040;
		Paint.fill(graphics, x - 1, y - 1, x + 17, y + 17, Theme.argb(0.35F * pulse, red));
		UiDraw.roundBorder(graphics, x - 2, y - 2, x + 18, y + 18, 2, Theme.argb(1.0F, red));
		String key = armedKind == Kind.SACKS ? "rngdropfx.bazaar.confirm_sacks" : "rngdropfx.bazaar.confirm_inventory";
		String text = Component.translatable(key, String.format(Locale.ROOT, "%.0f", Math.ceil(left))).getString();
		int width = font.width(text) + 16;
		int boxLeft = (screen.width - width) / 2;
		int boxTop = Math.max(4, topPos - 22);
		UiDraw.roundRect(graphics, boxLeft, boxTop, boxLeft + width, boxTop + 16, 8, Theme.argb(0.92F, 0x3A0D10));
		UiDraw.roundBorder(graphics, boxLeft, boxTop, boxLeft + width, boxTop + 16, 8, Theme.argb(0.9F, red));
		UiDraw.text(graphics, font, text, boxLeft + 8, boxTop + 4, Theme.argb(1.0F, 0xFFD6D6));
	}
}
