package dev.rngdropfx.mixin.compat;

import dev.rngdropfx.tools.MaxEnchants;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The mod Iconographic writes the enchantment of a book where its name was. Does nothing without that mod. */
@Pseudo
@Mixin(targets = "me.owdding.iconographic.features.EnchantedBookFeature", remap = false)
abstract class IconographicBookMixin {
	@Inject(method = "enchantTitle", at = @At("RETURN"), cancellable = true, remap = false)
	private void rngdropfx$maxed(ItemStack stack, CallbackInfoReturnable<Component> info) {
		if (info.getReturnValue() != null) {
			info.setReturnValue(MaxEnchants.colorTitle(info.getReturnValue()));
		}
	}
}
