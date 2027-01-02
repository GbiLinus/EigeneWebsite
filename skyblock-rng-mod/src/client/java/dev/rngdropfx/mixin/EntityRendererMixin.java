package dev.rngdropfx.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.users.ModUsers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Your own name in its look over heads and on signs in the air, the signs and looks of other players with the mod, and, if
 * you like, your own tag when you look at yourself.
 */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	private static final String EXTRACT = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V";

	@ModifyExpressionValue(method = EXTRACT, require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getNameTag(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"))
	private Component rngdropfx$name(Component name) {
		return ModUsers.name(name, RngConfig.get().nameEverywhere);
	}

	@ModifyExpressionValue(method = EXTRACT, require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z"))
	private boolean rngdropfx$own(boolean shown, Entity entity) {
		if (shown || !RngConfig.get().ownNameTag) {
			return shown;
		}
		Minecraft minecraft = Minecraft.getInstance();
		return entity == minecraft.player && !minecraft.options.getCameraType().isFirstPerson() && !minecraft.gui.hud.isHidden()
				&& minecraft.gui.screen() == null && !entity.isInvisible() && !entity.isVehicle();
	}
}
