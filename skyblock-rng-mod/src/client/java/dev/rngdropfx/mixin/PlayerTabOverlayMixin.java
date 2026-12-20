package dev.rngdropfx.mixin;

import dev.rngdropfx.chat.NameStyle;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Your own name in its colours in the tab list too (only you see it). */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
	@Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
	private void rngdropfx$styleOwnName(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
		Component styled = NameStyle.style(cir.getReturnValue());
		if (styled != cir.getReturnValue()) {
			cir.setReturnValue(styled);
		}
	}
}
