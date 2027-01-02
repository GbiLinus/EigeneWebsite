package dev.rngdropfx.mixin;

import dev.rngdropfx.ui.Paint;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells {@link Paint} what is drawn between its shapes, so it knows when a shape may join the ones before.
 * It changes nothing about the GUI. If another mod keeps it from applying, shapes are drawn one by one.
 */
@Mixin(GuiRenderState.class)
abstract class GuiRenderStateMixin {
	@Inject(method = "findAppropriateNode", at = @At("HEAD"), require = 0)
	private void rngdropfx$element(ScreenArea area, CallbackInfoReturnable<Boolean> info) {
		Paint.onElement((GuiRenderState) (Object) this, area.bounds());
	}

	@Inject(method = "nextStratum", at = @At("HEAD"), require = 0)
	private void rngdropfx$stratum(CallbackInfo info) {
		Paint.onStratum((GuiRenderState) (Object) this);
	}

	@Inject(method = "reset", at = @At("HEAD"), require = 0)
	private void rngdropfx$reset(CallbackInfo info) {
		Paint.onReset((GuiRenderState) (Object) this);
	}
}
