package dev.rngdropfx.mixin;

import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.fx.FilmStage;
import dev.rngdropfx.perf.ModProfiler;
import dev.rngdropfx.perf.WarmUp;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the finished frame (world, HUD, menus and the drop animations) to the clip recorder and to the
 * check of the films' colours, right before it is shown in the window, and marks the end of the frame for
 * the Performance tab. Pictures and shaders for the next animations are handed to the graphics card here,
 * a little in every frame. When clips are off the recorder does nothing, and without a film there is nothing
 * to check.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "renderFrame", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/GpuSurface;blitFromTexture(Lcom/mojang/blaze3d/systems/CommandEncoder;Lcom/mojang/blaze3d/textures/GpuTextureView;)V"))
	private void rngdropfx$recordFrame(boolean advanceGameTime, CallbackInfo ci) {
		WarmUp.frame();
		FilmStage.onFrameEnd(((Minecraft) (Object) this).gameRenderer.mainRenderTarget());
		long start = ModProfiler.start();
		ClipRecorder.INSTANCE.onFrameEnd((Minecraft) (Object) this);
		ModProfiler.end(ModProfiler.Part.CLIPS, start);
		// The end of every frame, for the frame time on the Performance tab.
		ModProfiler.frame();
	}
}
