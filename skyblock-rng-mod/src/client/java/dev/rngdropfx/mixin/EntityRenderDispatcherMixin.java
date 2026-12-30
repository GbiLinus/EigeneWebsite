package dev.rngdropfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rngdropfx.loot.LootBoxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Loot on the ground is drawn as a white box until its animation has shown it, and the name above it not at all. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@Inject(method = "extractEntity", at = @At("RETURN"))
	private void rngdropfx$wrap(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
		LootBoxRenderer.extract(entity, cir.getReturnValue(), partialTick);
	}

	@Inject(method = "submit", at = @At("HEAD"), cancellable = true)
	private void rngdropfx$box(EntityRenderState state, CameraRenderState camera, double x, double y, double z, PoseStack poseStack,
			SubmitNodeCollector collector, CallbackInfo ci) {
		if (LootBoxRenderer.submit(state, x, y, z, poseStack, collector)) {
			ci.cancel();
		}
	}
}
