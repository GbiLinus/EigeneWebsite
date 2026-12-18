package dev.rngdropfx.mixin;

import dev.rngdropfx.clips.ClipRecorder;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the finished frame (world, HUD, menus and the drop animations) to the clip recorder, right
 * before it is shown in the window. When clips are off this does nothing.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "renderFrame", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/GpuSurface;blitFromTexture(Lcom/mojang/blaze3d/systems/CommandEncoder;Lcom/mojang/blaze3d/textures/GpuTextureView;)V"))
	private void rngdropfx$recordFrame(boolean advanceGameTime, CallbackInfo ci) {
		ClipRecorder.INSTANCE.onFrameEnd((Minecraft) (Object) this);
	}
}
