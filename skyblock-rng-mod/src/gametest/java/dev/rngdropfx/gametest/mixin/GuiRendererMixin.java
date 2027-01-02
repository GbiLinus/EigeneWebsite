package dev.rngdropfx.gametest.mixin;

import dev.rngdropfx.gametest.FrameCost;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts and times what the GUI renderer has to prepare. */
@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
	@Shadow
	@Final
	private GuiRenderState renderState;

	@Inject(method = "prepare", at = @At("HEAD"))
	private void rngdropfxtest$before(CallbackInfo info) {
		int[] count = new int[1];
		renderState.forEachElement(element -> count[0]++, GuiRenderState.TraverseRange.ALL);
		renderState.forEachItem(item -> count[0]++);
		renderState.forEachText(text -> count[0]++);
		FrameCost.beginPrepare(count[0]);
	}

	@Inject(method = "prepare", at = @At("RETURN"))
	private void rngdropfxtest$after(CallbackInfo info) {
		FrameCost.endPrepare();
	}
}
