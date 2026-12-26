package dev.rngdropfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No Fire: the flames in front of the camera while the player burns. Off, they are not drawn; low, they
 * sit lower on the screen so they cover less. The player still burns; only the view changes.
 */
@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
	@Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
	private static void rngdropfx$fire(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		switch (RngConfig.get().fireOverlayValue()) {
			case OFF -> ci.cancel();
			case LOW -> poseStack.translate(0.0F, -0.3F, 0.0F);
			default -> {
			}
		}
	}
}
