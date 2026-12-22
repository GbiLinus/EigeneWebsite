package dev.rngdropfx.gametest.mixin;

import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.gametest.FrameCost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Times the mod's own drawing of the animations. */
@Mixin(AnimationManager.class)
abstract class AnimationManagerMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void rngdropfxtest$before(CallbackInfo info) {
		FrameCost.beginOurs();
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void rngdropfxtest$after(CallbackInfo info) {
		FrameCost.endOurs();
	}
}
