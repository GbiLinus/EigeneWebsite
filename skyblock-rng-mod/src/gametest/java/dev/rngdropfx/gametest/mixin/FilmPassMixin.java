package dev.rngdropfx.gametest.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.rngdropfx.fx.GreenVeil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the test break a step of the films. */
@Mixin(targets = "dev.rngdropfx.fx.FilmPass")
abstract class FilmPassMixin {
	@Shadow
	@Final
	private String name;

	@Inject(method = "run(Lcom/mojang/blaze3d/pipeline/RenderTarget;Lcom/mojang/blaze3d/pipeline/RenderTarget;FFFF)V", at = @At("TAIL"))
	private void rngdropfxtest$veil(RenderTarget from, RenderTarget to, float x, float y, float z, float w, CallbackInfo info) {
		GreenVeil.afterStep(name, to);
	}
}
