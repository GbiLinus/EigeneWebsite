package dev.rngdropfx.mixin;

import dev.rngdropfx.config.ModTexts;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the mod speak another language than the game; touches no text but the mod's own. */
@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
	@Inject(method = "getOrDefault(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
	private void rngdropfx$ownLanguage(String key, String fallback, CallbackInfoReturnable<String> info) {
		String own = ModTexts.find(key);
		if (own != null) {
			info.setReturnValue(own);
		}
	}
}
