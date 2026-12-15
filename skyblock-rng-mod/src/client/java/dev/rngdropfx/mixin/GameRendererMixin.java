package dev.rngdropfx.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.rngdropfx.fx.FilmStage;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the film stage draw a scene into its own picture: while it renders one, the GUI renderer it
 * uses asks for the main render target and gets the stage's target instead. Outside that short
 * moment nothing changes.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "mainRenderTarget", at = @At("HEAD"), cancellable = true)
	private void rngdropfx$filmTarget(CallbackInfoReturnable<RenderTarget> cir) {
		RenderTarget target = FilmStage.targetOverride();
		if (target != null) {
			cir.setReturnValue(target);
		}
	}
}
