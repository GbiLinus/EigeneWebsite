package dev.rngdropfx.gametest.mixin;

import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.GreenVeil;
import dev.rngdropfx.gametest.FrameCost;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Times the mod's own drawing of the animations, and lets the test lay something over them. */
@Mixin(AnimationManager.class)
abstract class AnimationManagerMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void rngdropfxtest$before(CallbackInfo info) {
		FrameCost.beginOurs();
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void rngdropfxtest$after(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo info) {
		FrameCost.endOurs();
		GreenVeil.afterAnimations(graphics);
	}
}
