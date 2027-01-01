package dev.rngdropfx.mixin.compat;

import dev.rngdropfx.compat.IconographicEnchants;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An enchantment as the mod Iconographic shows it in a tooltip. Does nothing without that mod. */
@Pseudo
@Mixin(targets = "me.owdding.iconographic.features.ItemEnchants$EnchantLine", remap = false)
abstract class IconographicEnchantMixin {
	@Shadow(remap = false)
	public abstract boolean getUnlocked();

	@Shadow(remap = false)
	public abstract boolean getUltimate();

	@Shadow(remap = false)
	public abstract boolean isMaxed();

	@Shadow(remap = false)
	public abstract int getLevel();

	@Inject(method = "toComponent", at = @At("RETURN"), cancellable = true, remap = false)
	private void rngdropfx$look(CallbackInfoReturnable<Component> info) {
		if (getUnlocked()) {
			info.setReturnValue(IconographicEnchants.shown(info.getReturnValue(), getLevel(), isMaxed(), getUltimate()));
		}
	}
}
