package dev.rngdropfx.mixin;

import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.tools.BazaarGuard;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the Bazaar guard stop a click on "Sell Sacks Now" or "Sell Inventory Now" until it is confirmed:
 * a stopped click is simply never sent to the server. The other clicks go through untouched; the profit
 * trackers look whether one opens a reward chest.
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void rngdropfx$confirmSale(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		if (BazaarGuard.blocks((Screen) (Object) this, slot)) {
			ci.cancel();
			return;
		}
		if (slot != null) {
			ProfitTrackers.onMenuClick((AbstractContainerScreen<?>) (Object) this, slot);
		}
	}
}
